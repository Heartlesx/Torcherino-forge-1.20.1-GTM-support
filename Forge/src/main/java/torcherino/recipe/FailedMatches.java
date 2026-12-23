package torcherino.recipe;

import torcherino.compat.TorchProfile;

import java.util.IdentityHashMap;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

/** One predicate per GT iterator. Only consecutive simulation passes can share failures. */
public final class FailedMatches implements Predicate<Object> {
    private final Predicate<Object> original;
    private final IntSupplier clock;
    private final int tick;
    private final Thread owner = Thread.currentThread();
    private final IdentityHashMap<Object, Boolean> failed = new IdentityHashMap<>();
    private final TorchProfile.Target profile;
    private boolean valid = true;

    public FailedMatches(Predicate<Object> original, IntSupplier clock, Object logic) {
        this.original = original;
        this.clock = clock;
        this.tick = clock.getAsInt();
        this.profile = TorchProfile.lookup(logic);
        if (profile != null) profile.optimizedSearches++;
    }

    public static boolean supported(String id) {
        return id.equals("gtceu:mega_blast_furnace") || id.equals("gtceu:large_assembler")
                || id.equals("gtceu:large_solidifier");
    }

    public void invalidate() {
        valid = false;
        failed.clear();
    }

    @Override
    public boolean test(Object recipe) {
        if (Thread.currentThread() != owner || !valid || tick != clock.getAsInt()) return original.test(recipe);
        if (failed.containsKey(recipe)) {
            if (profile != null) profile.skippedMatches++;
            return false;
        }
        if (original.test(recipe)) {
            // GT may modify, check or start a recipe before advancing the iterator again.
            failed.clear();
            return true;
        }
        if (valid) failed.put(recipe, Boolean.TRUE);
        return false;
    }
}
