package com.sci.torcherino.client;

import com.sci.torcherino.Selector;
import com.sci.torcherino.Targets;
import com.sci.torcherino.network.DirectedAction;
import com.sci.torcherino.network.TargetPart;
import java.io.IOException;
import java.util.BitSet;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.*;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class TargetListScreen extends GuiScreen {
    private final DirectedTorchScreen parent;
    private final long[] words = new long[Targets.WORDS];
    private final GuiButton[] remove = new GuiButton[8];
    private BitSet all = new BitSet();
    private int[] matches = new int[0];
    private int page, x, y, expected;
    private GuiTextField search;
    private GuiButton prev, next, clear;
    TargetListScreen(DirectedTorchScreen parent) { this.parent = parent; }
    @Override public boolean func_73868_f() { return false; }
    private String text(String key, Object... args) { return I18n.func_135052_a("directed.torcherino." + key, args); }
    private GuiButton button(int id, int dx, int dy, int width, String label) {
        GuiButton b = new GuiButton(id, x + dx, y + dy, width, 20, label);
        field_146292_n.add(b);
        return b;
    }
    @Override public void func_73866_w_() {
        Keyboard.enableRepeatEvents(true);
        x = field_146294_l / 2 - 150;
        y = field_146295_m / 2 - 112;
        String query = search == null ? "" : search.func_146179_b();
        search = new GuiTextField(0, field_146289_q, x + 2, y + 16, 296, 16);
        search.func_146180_a(query);
        for (int i = 0; i < 8; i++) remove[i] = button(i, 246, 38 + i * 20, 54, text("remove"));
        prev = button(8, 0, 202, 22, "<");
        next = button(9, 90, 202, 22, ">");
        clear = button(10, 126, 202, 84, TextFormatting.RED + text("clear"));
        button(11, 230, 202, 70, I18n.func_135052_a("gui.done"));
        filter();
        parent.send(DirectedAction.LIST, 0);
    }
    public void accept(TargetPart part) {
        if (!parent.tile.id().equals(part.id)) return;
        if (part.offset == 0) expected = 0;
        if (part.offset != expected) return;
        System.arraycopy(part.words, 0, words, expected, part.words.length);
        expected += part.words.length;
        if (part.last) {
            all = BitSet.valueOf(java.nio.LongBuffer.wrap(words, 0, expected));
            filter();
        }
    }
    private String name(BlockPos pos) {
        World w = field_146297_k.field_71441_e;
        if (!w.func_175667_e(pos)) return text("unloaded");
        if (w.func_175623_d(pos)) return text("empty");
        IBlockState state = w.func_180495_p(pos);
        Block block = state.func_177230_c();
        // GT machines share one block. Its position-aware item contains the machine variant.
        ItemStack stack = block.func_185473_a(w, pos, state);
        if (!stack.func_190926_b()) {
            String item = TextFormatting.func_110646_a(stack.func_82833_r());
            if (translated(item)) return item;
        }
        TileEntity tile = w.func_175625_s(pos);
        ITextComponent display = tile == null ? null : tile.func_145748_c_();
        if (display != null) {
            String machine = TextFormatting.func_110646_a(display.func_150260_c());
            if (translated(machine)) return machine;
        }
        String generic = block.func_149732_F();
        return translated(generic) ? generic : String.valueOf(block.getRegistryName());
    }
    private static boolean translated(String name) {
        return name != null && !name.trim().isEmpty() && !name.endsWith(".name") && !name.startsWith("metatileentity.");
    }
    private void filter() {
        String q = search.func_146179_b().toLowerCase(Locale.ROOT).replace(" ", "").replace('\uff0c', ',');
        matches = all.stream().filter(i -> {
            if (q.isEmpty()) return true;
            BlockPos pos = Targets.position(parent.tile.func_174877_v(), i);
            return Selector.coords(pos).contains(q) || name(pos).toLowerCase(Locale.ROOT).replace(" ", "").contains(q);
        }).toArray();
        show(page);
    }
    private int pages() { return Math.max(1, (matches.length + 7) / 8); }
    private void show(int p) {
        page = Math.max(0, Math.min(pages() - 1, p));
        prev.field_146124_l = page > 0;
        next.field_146124_l = page + 1 < pages();
        clear.field_146124_l = !all.isEmpty();
        for (int i = 0; i < 8; i++) remove[i].field_146125_m = page * 8 + i < matches.length;
    }
    @Override public void func_73863_a(int mx, int my, float partial) {
        func_146276_q_();
        func_73732_a(field_146289_q, text("manage") + " (" + matches.length + ")", x + 150, y, 0xffffff);
        search.func_146194_f();
        if (search.func_146179_b().isEmpty() && !search.func_146206_l())
            func_73731_b(field_146289_q, text("search"), x + 6, y + 20, 0xaaaaaa);
        String tooltip = null;
        for (int i = 0; i < 8 && page * 8 + i < matches.length; i++) {
            BlockPos pos = Targets.position(parent.tile.func_174877_v(), matches[page * 8 + i]);
            int row = y + 44 + 20 * i;
            String full = name(pos);
            String label = full;
            if (field_146289_q.func_78256_a(full) > 120) {
                label = field_146289_q.func_78269_a(full, 120 - field_146289_q.func_78256_a("...")) + "...";
                if (mx >= x && mx < x + 120 && my >= row - 6 && my < row + 14) tooltip = full;
            }
            func_73731_b(field_146289_q, label, x, row, 0xffffff);
            func_73731_b(field_146289_q, Selector.coords(pos), x + 124, row, 0x99ffaa);
        }
        func_73732_a(field_146289_q, (page + 1) + " / " + pages(), x + 56, y + 208, 0xffffff);
        super.func_73863_a(mx, my, partial);
        if (tooltip != null) func_146279_a(tooltip, mx, my);
    }
    @Override protected void func_146284_a(GuiButton b) {
        int id = b.field_146127_k;
        if (id < 8) parent.send(DirectedAction.REMOVE, matches[page * 8 + id]);
        else if (id == 8 || id == 9) show(page + (id == 8 ? -1 : 1));
        else if (id == 10) field_146297_k.func_147108_a(new GuiYesNo(this, text("clear"), text("sure", all.cardinality()), 0) {
            @Override public boolean func_73868_f() { return false; }
        });
        else field_146297_k.func_147108_a(parent);
    }
    @Override public void func_73878_a(boolean yes, int id) {
        if (yes) parent.send(DirectedAction.CLEAR, 0);
        field_146297_k.func_147108_a(this);
    }
    @Override public void func_146274_d() throws IOException {
        super.func_146274_d();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) show(page - Integer.signum(wheel));
    }
    @Override protected void func_73864_a(int mx, int my, int b) throws IOException {
        search.func_146192_a(mx, my, b);
        super.func_73864_a(mx, my, b);
    }
    @Override protected void func_73869_a(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) field_146297_k.func_147108_a(parent);
        else if (search.func_146201_a(c, key)) { page = 0; filter(); }
        else super.func_73869_a(c, key);
    }
    @Override public void func_73876_c() { search.func_146178_a(); }
    @Override public void func_146281_b() { Keyboard.enableRepeatEvents(false); }
}
