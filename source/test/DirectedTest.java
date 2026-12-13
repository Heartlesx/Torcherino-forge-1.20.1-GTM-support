import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import com.sci.torcherino.Targets;
import com.sci.torcherino.network.DirectedAction;
import com.sci.torcherino.network.TargetPart;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

public class DirectedTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    private static void storage(BitSet bits, int type) {
        NBTTagCompound tag = new NBTTagCompound();
        Targets.write(tag, "Targets", bits);
        check(tag.func_150297_b("Targets", type), "encoding");
        check(bits.equals(Targets.read(tag, "Targets")), "NBT round trip");
    }
    public static void main(String[] args) {
        BlockPos origin = new BlockPos(-1700, 100, 2100);
        for (int i = 0; i < Targets.SIZE; i++)
            check(Targets.index(origin, Targets.position(origin, i)) == i, "position");
        for (int x : new int[]{-65, -64, 64, 65}) {
            boolean valid = Math.abs(x) == 64;
            check((Targets.index(origin, origin.func_177982_a(x, 0, 0)) >= 0) == valid, "x");
            check((Targets.index(origin, origin.func_177982_a(0, x, 0)) >= 0) == valid, "y");
            check((Targets.index(origin, origin.func_177982_a(0, 0, x)) >= 0) == valid, "z");
        }
        BitSet set = new BitSet();
        storage(set, 7);
        set.set(Targets.SIZE - 1);
        storage(set, 11);
        set.set(0, Targets.SIZE);
        storage(set, 7);
        NBTTagCompound bad = new NBTTagCompound();
        bad.func_74783_a("Base", new int[]{-1, 1, Targets.SIZE});
        check(Targets.read(bad, "Base").equals(BitSet.valueOf(new long[]{2})), "sparse bounds");
        set.set(Targets.SIZE + 2);
        bad.func_74773_a("Base", set.toByteArray());
        check(Targets.read(bad, "Base").length() == Targets.SIZE, "dense bounds");
        for (int live = 0; live < 16; live++) for (int base = 0; base < 16; base++) for (int delta = 0; delta < 16; delta++) {
            BitSet merged = Targets.merge(bits(live), bits(base), bits(delta));
            check(merged.equals(bits((live & ~(base & delta)) | (delta & ~base))), "concurrent edits");
        }
        UUID id = UUID.randomUUID();
        for (TileDirectedTorcherino tile : new TileDirectedTorcherino[]{new TileDirectedTorcherino(),
                new TileDirectedTorcherino.Compressed(), new TileDirectedTorcherino.DoubleCompressed()}) {
            check(tile.speed() == 0 && tile.count() == 0, "new torch defaults");
            NBTTagCompound tag = new NBTTagCompound();
            tag.func_186854_a("Id", id);
            tag.func_186854_a("Owner", id);
            tag.func_74757_a("PoweredByRedstone", true);
            tag.func_74774_a("Speed", (byte) 8);
            tag.func_74768_a("Count", 999);
            Targets.write(tag, "Targets", bits(5));
            tile.func_145839_a(tag);
            check(tile.count() == 2 && tile.speed() == 4 && tile.id().equals(id), "load and clamp");
            tile.targets().clear();
            NBTTagCompound saved = tile.func_189515_b(new NBTTagCompound());
            check(saved.func_74767_n("PoweredByRedstone") && saved.func_186857_a("Owner").equals(id)
                    && Targets.read(saved, "Targets").equals(bits(5)), "tile state");
            NBTTagCompound sync = tile.func_189517_E_();
            check(!sync.func_74764_b("Targets") && sync.func_74762_e("Count") == 2, "summary only");
        }
        for (int op = 0; op <= 5; op++) {
            ByteBuf b = Unpooled.buffer();
            new DirectedAction(origin, id, op, 1234).toBytes(b);
            DirectedAction decoded = new DirectedAction();
            decoded.fromBytes(b);
            b.clear();
            decoded.toBytes(b);
            check(b.readLong() == origin.func_177986_g() && b.readLong() == id.getMostSignificantBits()
                    && b.readLong() == id.getLeastSignificantBits() && b.readByte() == op && b.readInt() == 1234
                    && b.readInt() == 0 && !b.isReadable(), "action packet");
            b.release();
        }
        for (int n : new int[]{0, 1, 4096, 4097, Targets.WORDS}) {
            long[] words = new Random(42).longs(n).toArray(), result = new long[n];
            for (int i = 0; i < Math.max(n, 1); i += TargetPart.CHUNK) {
                ByteBuf b = Unpooled.buffer();
                new TargetPart(id, words, i).toBytes(b);
                TargetPart part = new TargetPart();
                part.fromBytes(b);
                check(id.equals(part.id) && part.offset == i && part.last == (i + 4096 >= n), "fragment header");
                System.arraycopy(part.words, 0, result, part.offset, part.words.length);
                b.release();
            }
            check(Arrays.equals(words, result), "reassembly");
        }
        System.out.println("DirectedTest OK: " + Targets.SIZE + " positions, NBT, 4096 merges, actions, fragments");
    }
    private static BitSet bits(int n) { return BitSet.valueOf(new long[]{n}); }
}
