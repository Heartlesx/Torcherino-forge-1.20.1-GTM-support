import com.sci.torcherino.RangeStore;
import com.sci.torcherino.blocks.tiles.TileTorcherino;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public class LegacySaveTest {
    public static void main(String[] args) throws Exception {
        NBTTagCompound tile = new NBTTagCompound();
        tile.func_74774_a("Speed", (byte) 4);
        tile.func_74774_a("Mode", (byte) 2);
        tile.func_74757_a("PoweredByRedstone", true);
        TileTorcherino torch = new TileTorcherino();
        torch.func_145839_a(tile);
        if (!tile.equals(torch.func_189515_b(new NBTTagCompound()))) throw new AssertionError("tile");

        NBTTagCompound entry = new NBTTagCompound();
        entry.func_74772_a("pos", -12345678901L);
        entry.func_74774_a("x", (byte) 1);
        entry.func_74774_a("y", (byte) 2);
        entry.func_74774_a("z", (byte) 3);
        entry.func_74774_a("speed", (byte) 4);
        NBTTagList list = new NBTTagList();
        list.func_74742_a(entry);
        NBTTagCompound ranges = new NBTTagCompound();
        ranges.func_74782_a("ranges", list);
        RangeStore store = new RangeStore("torcherino_ranges");
        store.func_76184_a(ranges);
        if (!ranges.equals(store.func_189551_b(new NBTTagCompound()))) throw new AssertionError("ranges");
        if (args.length > 0) {
            try (java.io.InputStream in = new java.io.FileInputStream(args[0])) {
                NBTTagCompound data = net.minecraft.nbt.CompressedStreamTools.func_74796_a(in).func_74775_l("data");
                int count = data.func_150295_c("ranges", 10).func_74745_c();
                store.func_76184_a(data);
                if (count == 0 || !data.equals(store.func_189551_b(new NBTTagCompound()))) {
                    throw new AssertionError("saved ranges: " + count);
                }
                System.out.println("Saved ranges matched: " + count);
            }
        }
        System.out.println("LegacySaveTest OK");
    }
}
