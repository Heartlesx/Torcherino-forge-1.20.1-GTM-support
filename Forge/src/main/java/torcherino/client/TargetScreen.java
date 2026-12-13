package torcherino.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import torcherino.DirectedAction;
import torcherino.DirectedAction.Op;
import torcherino.block.entity.Targets;
import java.util.*;
import static torcherino.Selector.text;

public final class TargetScreen extends Screen {
    public static final ResourceLocation PANEL = new ResourceLocation("torcherino", "textures/screens/directed.png");
    private final Screen parent;
    private final BlockPos origin;
    private final UUID id;
    private final BitSet all = new BitSet();
    private final Button[] remove = new Button[8];
    private int[] matches = new int[0];
    private int x, y, page;
    private String query = "";
    private EditBox search;
    private Button previous, next, clear;

    public TargetScreen(Screen parent, BlockPos origin, UUID id) {
        super(text("manage"));
        this.parent = parent;
        this.origin = origin;
        this.id = id;
    }

    public static void accept(UUID id, int offset, boolean last, long[] words) {
        if (Minecraft.getInstance().screen instanceof TargetScreen screen && screen.id.equals(id)) {
            if (offset == 0) screen.all.clear();
            BitSet part = BitSet.valueOf(words);
            part.stream().forEach(i -> screen.all.set(i + offset * 64));
            if (last) screen.filter();
        }
    }

    private void request(Op op, int index) {
        new DirectedAction(origin, id, op, index, 0).send();
    }

    private Button button(Component label, int left, int top, int w, Button.OnPress action) {
        return addRenderableWidget(Button.builder(label, action).bounds(x + left, y + top, w, 18).build());
    }

    @Override protected void init() {
        x = (width - 304) / 2;
        y = (height - 232) / 2;
        search = addRenderableWidget(new EditBox(font, x + 9, y + 18, 286, 16, text("search")));
        search.setHint(text("search"));
        search.setValue(query);
        search.setResponder(s -> { query = s; page = 0; filter(); });
        for (int row = 0; row < 8; row++) {
            int r = row;
            remove[row] = button(text("remove"), 246, 38 + 20 * row, 50, b -> request(Op.REMOVE, matches[page * 8 + r]));
        }
        previous = button(Component.literal("<"), 86, 205, 18, b -> turn(-1));
        next = button(Component.literal(">"), 200, 205, 18, b -> turn(1));
        button(Component.translatable("gui.back"), 226, 205, 70, b -> onClose());
        clear = button(text("clear"), 8, 205, 70, b -> minecraft.setScreen(new ConfirmScreen(answer -> {
            minecraft.setScreen(this);
            if (answer) request(Op.CLEAR, 0);
        }, text("clear"), text("sure", all.cardinality()))));
        filter();
        request(Op.LIST, 0);
    }

    private String name(BlockPos pos) {
        if (!minecraft.level.hasChunkAt(pos)) return text("unloaded").getString();
        var state = minecraft.level.getBlockState(pos);
        return state.isAir() ? text("empty").getString() : state.getBlock().getName().getString();
    }

    private void filter() {
        String q = query.toLowerCase(Locale.ROOT).replace(" ", "").replace('\uff0c', ',');
        matches = all.stream().filter(i -> {
            if (q.isEmpty()) return true;
            BlockPos pos = Targets.position(origin, i);
            return pos.toShortString().replace(" ", "").contains(q) || name(pos).toLowerCase(Locale.ROOT).replace(" ", "").contains(q);
        }).toArray();
        turn(0);
    }

    private int pages() { return Math.max(1, (matches.length + 7) / 8); }
    private void turn(int step) {
        page = Math.max(0, Math.min(pages() - 1, page + step));
        previous.active = page > 0;
        next.active = page + 1 < pages();
        clear.active = !all.isEmpty();
        for (int r = 0; r < 8; r++) remove[r].visible = page * 8 + r < matches.length;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        turn(delta > 0 ? -1 : 1);
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.blitNineSliced(PANEL, x, y, 304, 232, 6, 245, 123, 0, 0);
        String header = title.getString() + " (" + matches.length + ")";
        g.drawString(font, header, x + 152 - font.width(header) / 2, y + 6, 4210752, false);
        String number = (page + 1) + " / " + pages();
        g.drawString(font, number, x + 152 - font.width(number) / 2, y + 210, 4210752, false);
        Component hover = null;
        for (int r = 0; r < 8 && page * 8 + r < matches.length; r++) {
            BlockPos pos = Targets.position(origin, matches[page * 8 + r]);
            String coords = pos.toShortString(), label = name(pos);
            int top = y + 38 + r * 20;
            int right = x + 239 - font.width(coords);
            g.drawString(font, font.plainSubstrByWidth(label, right - x - 14), x + 9, top + 5, 4210752, false);
            g.drawString(font, coords, right, top + 5, 4210752, false);
            if (mx >= x + 8 && mx < x + 244 && my >= top && my < top + 18) hover = Component.literal(label + "  " + coords);
        }
        super.render(g, mx, my, partial);
        if (hover != null) g.renderTooltip(font, hover, mx, my);
    }
}
