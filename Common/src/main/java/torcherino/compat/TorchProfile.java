package torcherino.compat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** One short, server-thread-only sample. References are released when the sample ends. */
public final class TorchProfile {
    static volatile TorchProfile session;
    final ArrayDeque<RecipeTrace> traces = new ArrayDeque<>();
    RecipeTrace.Breakdown tickParts = new RecipeTrace.Breakdown();
    private final List<SlowTick> slowTicks = new ArrayList<>();
    private long tickStarted;
    private long tickCrafting;
    private long tickTorch;
    private long tickSearch;
    private long longest;
    private String slowest;
    private record SlowTick(long nanos, String description) {}
    private final Thread owner = Thread.currentThread();
    private final long started = System.nanoTime();
    private final StringBuilder timeline = new StringBuilder();
    private long windowStart = started;
    Window window = new Window();
    private final Map<Object, Target> targets = new IdentityHashMap<>();
    private final Map<Object, Target> recipes = new IdentityHashMap<>();
    private long craftingNanos;
    private long craftingCalls;
    private int tick;

    public static boolean active() {
        TorchProfile data = session;
        return data != null && data.owner == Thread.currentThread();
    }

    public static void start() {
        session = new TorchProfile();
    }

    public static void clear() {
        session = null;
    }

    public static void beginTick() {
        session.tickCrafting = 0;
        session.tickTorch = 0;
        session.tickSearch = 0;
        session.longest = 0;
        session.slowest = "-";
        session.tickParts = new RecipeTrace.Breakdown();
        session.traces.clear();
        session.tickStarted = System.nanoTime();
    }

    private void recordTick() {
        long elapsed = System.nanoTime() - tickStarted;
        if (slowTicks.size() == 5 && elapsed <= slowTicks.get(4).nanos()) return;
        String line = String.format(Locale.ROOT,
                "慢刻 #%d 用时=%.2fms AE2=%.2fms 火把=%.2fms 找配方=%.2fms 最慢查找=%s %.2fms 分段合计%s",
                tick, elapsed / 1e6, tickCrafting / 1e6, tickTorch / 1e6, tickSearch / 1e6,
                slowest, longest / 1e6, tickParts);
        slowTicks.add(new SlowTick(elapsed, line));
        slowTicks.sort(Comparator.comparingLong(SlowTick::nanos).reversed());
        if (slowTicks.size() > 5) slowTicks.remove(5);
    }

    static final class Window {
        int ticks;
        int searches;
        int reused;
        long searchNanos;
        long craftingNanos;
        long torchNanos;
        long peak;
        final Shadow shadow = new Shadow();
    }

    // Assign whole ticks to their ending window, including a tick that crosses a boundary.
    private void flushWindow(long now) {
        timeline.append(String.format(Locale.ROOT,
                "%n时段 %.2f-%.2fs 刻数=%d 最慢=%.2fms AE2=%.2fms 火把=%.2fms 找配方=%d次/%.2fms 复用=%d 稳定重复失败=%d次/%.2fms",
                (windowStart - started) / 1e9, (now - started) / 1e9, window.ticks, window.peak / 1e6,
                window.craftingNanos / 1e6, window.torchNanos / 1e6, window.searches, window.searchNanos / 1e6,
                window.reused, window.shadow.failures, window.shadow.failureNanos / 1e6));
        windowStart = now;
        window = new Window();
    }

    public static boolean nextTick() {
        return nextTick(System.nanoTime());
    }

    static boolean nextTick(long now) {
        session.tick++;
        session.window.ticks++;
        if (session.tickStarted != 0) {
            session.window.peak = Math.max(session.window.peak, now - session.tickStarted);
            session.recordTick();
        }
        session.tickStarted = 0;
        boolean finished = now - session.started >= 60_000_000_000L;
        if (finished || (now - session.started) / 5_000_000_000L >
                (session.windowStart - session.started) / 5_000_000_000L) session.flushWindow(now);
        return finished;
    }

    public static Target beginTarget(Object entity, String name, int speed) {
        Target target = session.targets.computeIfAbsent(entity, key -> new Target(name));
        target.requested += speed;
        target.lastTick = session.tick;
        target.started = System.nanoTime();
        return target;
    }

    // A machine can tick before its torch. Include the immediately preceding server tick.
    public static Target lookup(Object logic) {
        if (!active()) return null;
        Target target = session.recipes.get(logic);
        if (target == null || session.tick - target.lastTick > 1) return null;
        return target;
    }

    public static void crafting(long start) {
        if (active() && start >= session.started) {
            session.craftingCalls++;
            long elapsed = System.nanoTime() - start;
            session.craftingNanos += elapsed;
            session.tickCrafting += elapsed;
            session.window.craftingNanos += elapsed;
        }
    }

    static final class Counts {
        private long total;
        private long unique;
        private int peak;
        private String example;

        void record(int count, Object key) {
            total++;
            if (count == 1) unique++;
            if (count > 1 && count > peak) {
                peak = count;
                example = key.toString();
            }
        }

        @Override
        public String toString() {
            String summary = total + " 去重后=" + unique + " 重复=" + (total - unique);
            return peak == 0 ? summary : summary + " 单次最高=" + example + "×" + peak;
        }
    }

    static final class Shadow {
        long calls;
        long repeats;
        long repeatNanos;
        long failures;
        long failureNanos;
        long toSuccess;
        long toFailure;
        long unknown;
        String example;

        void recordFailures(long count, long nanos) {
            failures += count;
            failureNanos += nanos;
        }

        void add(Shadow other) {
            calls += other.calls;
            repeats += other.repeats;
            repeatNanos += other.repeatNanos;
            recordFailures(other.failures, other.failureNanos);
            toSuccess += other.toSuccess;
            toFailure += other.toFailure;
            unknown += other.unknown;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT,
                    "匹配=%d 同对象重复=%d次/%.3fms 稳定重复失败=%d次/%.3fms 失败转成功=%d 成功转失败=%d 未知=%d",
                    calls, repeats, repeatNanos / 1e6, failures, failureNanos / 1e6, toSuccess, toFailure, unknown)
                    + (example == null ? "" : " 翻转示例=" + example);
        }
    }

    public static final class Target {
        final Shadow shadow = new Shadow();
        final Counts inputs = new Counts();
        final Counts candidates = new Counts();
        int unknownInputs;
        int idleSearches;
        int idleMisses;
        int unknownStatus;
        final String name;
        public String location;
        final RecipeTrace.Breakdown searchParts = new RecipeTrace.Breakdown();
        final RecipeTrace.Breakdown finishParts = new RecipeTrace.Breakdown();
        final Map<String, Integer> rejections = new TreeMap<>();
        private long peak;
        int lastTick;
        long started;
        long requested;
        public long fallbacks;
        public long optimizedSearches;
        public long skippedMatches;
        long torchNanos;
        long searchNanos;
        long searches;
        long reused;
        long failed;
        long repeated;
        private int failureTick = -1;
        private final Map<Object, Boolean> failures = new IdentityHashMap<>();

        Target(String name) {
            this.name = name;
        }

        public void track(Object logic) {
            session.recipes.put(logic, this);
        }

        public void end() {
            long elapsed = System.nanoTime() - started;
            torchNanos += elapsed;
            session.tickTorch += elapsed;
            session.window.torchNanos += elapsed;
        }

        public void search(long start) {
            searches++;
            long elapsed = System.nanoTime() - start;
            searchNanos += elapsed;
            peak = Math.max(peak, elapsed);
            session.tickSearch += elapsed;
            session.window.searches++;
            session.window.searchNanos += elapsed;
            if (elapsed > session.longest) {
                session.longest = elapsed;
                session.slowest = name + " " + location;
            }
        }

        public void reuse() {
            reused++;
            session.window.reused++;
        }

        public void failure(Object recipe) {
            failed++;
            if (failureTick != session.tick) {
                failureTick = session.tick;
                failures.clear();
            }
            if (failures.put(recipe, Boolean.TRUE) != null) repeated++;
        }

        void add(Target other) {
            shadow.add(other.shadow);
            requested += other.requested;
            fallbacks += other.fallbacks;
            optimizedSearches += other.optimizedSearches;
            skippedMatches += other.skippedMatches;
            torchNanos += other.torchNanos;
            searches += other.searches;
            searchNanos += other.searchNanos;
            reused += other.reused;
            failed += other.failed;
            repeated += other.repeated;
        }

        String line() {
            return String.format(Locale.ROOT,
                    "%s 额外次数=%d 整机回退=%d 火把处理=%.2fms 找配方=%d次/%.2fms 复用开工=%d 候选失败=%d 同刻重复失败=%d",
                    name, requested, fallbacks, torchNanos / 1e6, searches, searchNanos / 1e6, reused, failed, repeated)
                    + " 优化查找=" + optimizedSearches + " 跳过重复匹配=" + skippedMatches;
        }
    }

    public static String finish() {
        TorchProfile data = session;
        long now = System.nanoTime();
        if (data.window.ticks > 0 || data.tickStarted != 0 || data.tick == 0) data.flushWindow(now);
        clear();
        Map<String, Target> groups = new TreeMap<>();
        Target total = new Target("合计");
        for (Target target : data.targets.values()) {
            total.add(target);
            groups.computeIfAbsent(target.name, Target::new).add(target);
        }
        StringBuilder report = new StringBuilder(String.format(Locale.ROOT,
                "[Torcherino] %.1fs / %d ticks GT目标=%d AE2全服发配=%d次/%.2fms%n%s",
                (now - data.started) / 1e9, data.tick, data.targets.size(),
                data.craftingCalls, data.craftingNanos / 1e6, total.line()));
        groups.values().stream().sorted(Comparator.comparingLong((Target t) -> t.searchNanos).reversed())
                .limit(10).forEach(t -> report.append("\n").append(t.line()));
        report.append("\n影子验证合计 ").append(total.shadow).append(data.timeline);
        report.append("\n重点机器及有查找或候选失败的机器，按单次查找峰值降序（各分段为采集期累计）");
        List<Target> ranked = data.targets.values().stream()
                .sorted(Comparator.comparingLong((Target t) -> t.peak).reversed()).toList();
        for (Target target : ranked) {
            boolean focus = target.name.equals("gtceu:mega_blast_furnace")
                    || target.name.equals("gtceu:large_assembler") || target.name.equals("gtceu:large_solidifier");
            if (!focus && target.searches == 0 && target.failed == 0) continue;
            report.append(String.format(Locale.ROOT,
                    "%n%s @ %s 查找=%d次/%.2fms 峰值=%.2fms 复用=%d 未续作=%s%n  查找阶段%s%n  完工阶段%s",
                    target.name, target.location, target.searches, target.searchNanos / 1e6, target.peak / 1e6,
                    target.reused, target.rejections, target.searchParts, target.finishParts));
            report.append("\n  逐次查找累计 输入=").append(target.inputs)
                    .append(" 其他输入=").append(target.unknownInputs)
                    .append(" 候选匹配=").append(target.candidates)
                    .append(" 空闲查找未开工=").append(target.idleMisses).append('/').append(target.idleSearches)
                    .append(" 状态未知=").append(target.unknownStatus);
            report.append("\n  影子验证 ").append(target.shadow)
                    .append(" 候选失败=").append(target.failed).append(" 同刻重复失败=").append(target.repeated)
                    .append(" 优化查找=").append(target.optimizedSearches).append(" 跳过重复匹配=").append(target.skippedMatches);
        }
        for (SlowTick slow : data.slowTicks) report.append("\n").append(slow.description());
        return report.toString();
    }
}
