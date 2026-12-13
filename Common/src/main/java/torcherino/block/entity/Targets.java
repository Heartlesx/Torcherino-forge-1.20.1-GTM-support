package torcherino.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.util.BitSet;

// Relative indices keep even a full 129-cube below 269 KiB on disk and on the wire.
public final class Targets {
    public static final int RADIUS = 64;
    private static final int SIDE = RADIUS * 2 + 1;
    public static final int SIZE = SIDE * SIDE * SIDE;

    public static int index(BlockPos origin, BlockPos pos) {
        int x = pos.getX() - origin.getX() + RADIUS;
        int y = pos.getY() - origin.getY() + RADIUS;
        int z = pos.getZ() - origin.getZ() + RADIUS;
        if (x < 0 || y < 0 || z < 0 || x >= SIDE || y >= SIDE || z >= SIDE) return -1;
        return (y * SIDE + z) * SIDE + x;
    }

    public static BlockPos position(BlockPos origin, int i) {
        return origin.offset(i % SIDE - RADIUS, i / (SIDE * SIDE) - RADIUS, i / SIDE % SIDE - RADIUS);
    }

    public static void write(CompoundTag tag, String key, BitSet bits) {
        if (bits.cardinality() * 32 < bits.length()) tag.putIntArray(key, bits.stream().toArray());
        else tag.putLongArray(key, bits.toLongArray());
    }

    public static BitSet read(CompoundTag tag, String key) {
        if (tag.contains(key, Tag.TAG_LONG_ARRAY)) {
            BitSet bits = BitSet.valueOf(tag.getLongArray(key));
            if (bits.length() > SIZE) bits.clear(SIZE, bits.length());
            return bits;
        }
        BitSet bits = new BitSet();
        for (int i : tag.getIntArray(key)) if (i >= 0 && i < SIZE) bits.set(i);
        return bits;
    }
}
