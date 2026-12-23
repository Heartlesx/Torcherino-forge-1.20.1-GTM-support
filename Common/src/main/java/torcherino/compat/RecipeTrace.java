package torcherino.compat;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/** Exclusive stage times within one GT search or recipe completion. */
public final class RecipeTrace {
    public enum Stage {
        LOOKUP("配方库"), INPUT("输入整理"), MATCH("材料匹配"),
        MODIFY("配方修改"), CONDITION("条件检查"), SETUP("开工");

        final String label;

        Stage(String label) {
            this.label = label;
        }
    }

    static final class Breakdown {
        private final Map<Stage, long[]> values = new EnumMap<>(Stage.class);

        void record(Stage stage, long nanos) {
            long[] value = values.computeIfAbsent(stage, key -> new long[2]);
            value[0]++;
            value[1] += nanos;
        }

        @Override
        public String toString() {
            StringBuilder line = new StringBuilder();
            values.forEach((stage, value) -> line.append(String.format(Locale.ROOT,
                    " %s=%d次/%.3fms", stage.label, value[0], value[1] / 1e6)));
            return line.toString();
        }
    }

    private static final class Frame {
        final Stage stage;
        final long start = System.nanoTime();
        long children;

        Frame(Stage stage) {
            this.stage = stage;
        }
    }

    private final Object logic;
    private final TorchProfile.Target target;
    private final boolean search;
    private final long start = System.nanoTime();
    private final ArrayDeque<Frame> stack = new ArrayDeque<>();
    private record Input(String name, Object tag) {}

    // Each search has its own maps. Never share results across machines or searches.
    private final Map<Input, Integer> inputs = new HashMap<>();
    private final Map<Object, Integer> candidates = new HashMap<>();
    private final Map<Object, Matches> matches = new IdentityHashMap<>();
    private boolean idle;
    private boolean opened;
    private boolean previous = true;
    private boolean checked;
    private String rejection;

    private RecipeTrace(Object logic, TorchProfile.Target target, boolean search) {
        this.logic = logic;
        this.target = target;
        this.search = search;
        if (search) {
            try {
                if (Boolean.TRUE.equals(logic.getClass().getMethod("isIdle").invoke(logic))) {
                    idle = true;
                    target.idleSearches++;
                }
            } catch (ReflectiveOperationException ignored) {
                target.unknownStatus++;
            }
        }
    }

    public static void begin(Object logic, boolean search) {
        TorchProfile.Target target = TorchProfile.lookup(logic);
        if (target != null) TorchProfile.session.traces.push(new RecipeTrace(logic, target, search));
    }

    private static RecipeTrace current() {
        return TorchProfile.active() ? TorchProfile.session.traces.peek() : null;
    }

    private boolean in(Stage stage) {
        return search && !stack.isEmpty() && stack.peek().stage == stage;
    }

    public static boolean collectingInputs() {
        RecipeTrace trace = current();
        return trace != null && trace.in(Stage.INPUT);
    }

    public static void unknownInput() {
        RecipeTrace trace = current();
        if (trace != null && trace.in(Stage.INPUT)) trace.target.unknownInputs++;
    }

    public static void input(String name, Object tag) {
        RecipeTrace trace = current();
        if (trace == null || !trace.in(Stage.INPUT)) return;
        int count = trace.inputs.merge(new Input(name, tag), 1, Integer::sum);
        trace.target.inputs.record(count, name);
    }

    public static void candidate(Object recipe) {
        RecipeTrace trace = current();
        // Exclude matchRecipe inside checkRecipe, which validates the modified recipe.
        if (trace == null || !trace.in(Stage.LOOKUP) || recipe == null) return;
        // GTRecipe.equals/hashCode use the recipe ID in GTM 7.4.1.
        int count = trace.candidates.merge(recipe, 1, Integer::sum);
        trace.target.candidates.record(count, recipe);
    }

    public static void enter(Stage stage) {
        RecipeTrace trace = current();
        if (trace == null) return;
        if (stage == Stage.LOOKUP) trace.previous = false;
        if (stage == Stage.CONDITION && trace.previous) trace.checked = true;
        trace.stack.push(new Frame(stage));
    }

    public static void exit(Stage stage) {
        RecipeTrace trace = current();
        if (trace == null || trace.stack.isEmpty() || trace.stack.peek().stage != stage) return;
        trace.closeFrame();
    }

    private long closeFrame() {
        Frame frame = stack.pop();
        long elapsed = System.nanoTime() - frame.start;
        if (!stack.isEmpty()) stack.peek().children += elapsed;
        long exclusive = elapsed - frame.children;
        Breakdown totals = search ? target.searchParts : target.finishParts;
        totals.record(frame.stage, exclusive);
        TorchProfile.session.tickParts.record(frame.stage, exclusive);
        return exclusive;
    }

    // Only inspect GT's actual return value. Even a late success disqualifies the entire group.
    private static final class Matches {
        Boolean last;
        boolean alwaysFailed = true;
        int calls;
        long repeatNanos;
    }

    public static void matched(Object logic, Object recipe, Object result) {
        RecipeTrace trace = current();
        if (trace == null || trace.stack.isEmpty() || trace.stack.peek().stage != Stage.MATCH) return;
        long nanos = trace.closeFrame();
        if (trace.logic != logic || !trace.in(Stage.LOOKUP) || recipe == null) return;
        Matches group = trace.matches.computeIfAbsent(recipe, key -> new Matches());
        TorchProfile.Shadow stats = trace.target.shadow;
        stats.calls++;
        if (group.calls++ > 0) {
            group.repeatNanos += nanos;
            stats.repeats++;
            stats.repeatNanos += nanos;
        }
        Boolean success = null;
        if (result != null) {
            try {
                success = (Boolean) result.getClass().getMethod("isSuccess").invoke(result);
            } catch (ReflectiveOperationException | ClassCastException ignored) {
                // Unknown GT versions must not count as a failed match.
            }
        }
        if (success == null) {
            stats.unknown++;
        } else if (group.last != null && !success.equals(group.last)) {
            if (success) stats.toSuccess++;
            else stats.toFailure++;
            if (stats.example == null) stats.example = recipe.toString();
        }
        group.alwaysFailed &= Boolean.FALSE.equals(success);
        group.last = success;
    }

    public static void reject(String reason) {
        RecipeTrace trace = current();
        if (trace != null && trace.previous && trace.rejection == null) trace.rejection = reason;
    }

    public static void checkResult(Object result) {
        RecipeTrace trace = current();
        if (trace == null || !trace.previous || trace.rejection != null || result == null) return;
        // GTM is optional. Read the returned result without re-running any recipe checks.
        try {
            Class<?> type = result.getClass();
            if (Boolean.TRUE.equals(type.getMethod("isSuccess").invoke(result))) return;
            Object io = type.getMethod("io").invoke(result);
            Object capability = type.getMethod("capability").invoke(result);
            reject(capability == null ? "条件或匹配未通过" : io + "/" + capability.getClass().getSimpleName());
        } catch (ReflectiveOperationException ignored) {
            reject("结果无法读取");
        }
    }

    public static void opened() {
        RecipeTrace trace = current();
        if (trace == null) return;
        trace.opened = true;
        if (trace.previous) {
            trace.target.reuse();
            trace.checked = false;
        }
    }

    public static void end(Object logic) {
        RecipeTrace trace = current();
        if (trace == null || trace.logic != logic) return;
        while (!trace.stack.isEmpty()) trace.closeFrame();
        TorchProfile.session.traces.pop();
        if (trace.rejection != null || trace.checked) {
            String reason = trace.rejection == null ? "已检查但未续作" : trace.rejection;
            trace.target.rejections.merge(reason, 1, Integer::sum);
        }
        if (trace.idle && !trace.opened) trace.target.idleMisses++;
        if (trace.search) {
            trace.target.search(trace.start);
            for (Matches group : trace.matches.values()) {
                if (group.alwaysFailed && group.calls > 1) {
                    trace.target.shadow.recordFailures(group.calls - 1, group.repeatNanos);
                    TorchProfile.session.window.shadow.recordFailures(group.calls - 1, group.repeatNanos);
                }
            }
        }
    }
}
