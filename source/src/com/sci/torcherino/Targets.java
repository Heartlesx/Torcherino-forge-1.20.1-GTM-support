package com.sci.torcherino;

import java.util.BitSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

public final class Targets {
    public static final int RADIUS = 64, SIDE = 129, SIZE = SIDE * SIDE * SIDE;
    public static final int WORDS = (SIZE + 63) / 64;

    public static int index(BlockPos origin, BlockPos pos) {
        int x = pos.func_177958_n() - origin.func_177958_n() + RADIUS;
        int y = pos.func_177956_o() - origin.func_177956_o() + RADIUS;
        int z = pos.func_177952_p() - origin.func_177952_p() + RADIUS;
        if (x < 0 || x >= SIDE || y < 0 || y >= SIDE || z < 0 || z >= SIDE) return -1;
        return (y * SIDE + z) * SIDE + x;
    }

    public static BlockPos position(BlockPos origin, int i) {
        return origin.func_177982_a(i % SIDE - RADIUS, i / (SIDE * SIDE) - RADIUS, i / SIDE % SIDE - RADIUS);
    }

    public static void write(NBTTagCompound tag, String key, BitSet bits) {
        if (bits.cardinality() * 32 < bits.length()) {
            tag.func_74783_a(key, bits.stream().toArray());
        } else {
            // 1.12 has no public NBTTagLongArray getter. Keep the packed bits, little endian.
            tag.func_74773_a(key, bits.toByteArray());
        }
    }

    public static BitSet read(NBTTagCompound tag, String key) {
        if (tag.func_150297_b(key, 11)) {
            BitSet result = new BitSet();
            for (int i : tag.func_74759_k(key)) if (i >= 0 && i < SIZE) result.set(i);
            return result;
        }
        BitSet result = BitSet.valueOf(tag.func_74770_j(key));
        if (result.length() > SIZE) result.clear(SIZE, result.length());
        return result;
    }

    public static BitSet merge(BitSet live, BitSet base, BitSet delta) {
        BitSet next = (BitSet) live.clone();
        next.andNot(delta);
        BitSet additions = (BitSet) delta.clone();
        additions.andNot(base);
        next.or(additions);
        return next;
    }
}
