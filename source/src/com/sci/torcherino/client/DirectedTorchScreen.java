package com.sci.torcherino.client;

import com.sci.torcherino.Torcherino;
import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import com.sci.torcherino.network.DirectedAction;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiSlider;

public final class DirectedTorchScreen extends GuiScreen {
    final TileDirectedTorcherino tile;
    private GuiSlider speed;
    public DirectedTorchScreen(TileDirectedTorcherino tile) { this.tile = tile; }
    @Override public boolean func_73868_f() { return false; }
    @Override public void func_73866_w_() {
        int x = field_146294_l / 2 - 100, y = field_146295_m / 2;
        int value = speed == null ? tile.speed() : speed.getValueInt();
        speed = new GuiSlider(0, x, y - 24, 200, 20, "", "", 0, 4, value, false, false);
        field_146292_n.add(speed);
        field_146292_n.add(new GuiButton(1, x, y + 4, I18n.func_135052_a("directed.torcherino.manage")));
        field_146292_n.add(new GuiButton(2, x, y + 32, I18n.func_135052_a("gui.done")));
    }
    @Override public void func_73863_a(int mx, int my, float partial) {
        func_146276_q_();
        int x = field_146294_l / 2, y = field_146295_m / 2;
        func_73732_a(field_146289_q, tile.func_145838_q().func_149732_F(), x, y - 60, 0xffffff);
        func_73732_a(field_146289_q, I18n.func_135052_a("directed.torcherino.info", tile.count()), x, y - 42, 0x88ff99);
        speed.field_146126_j = (speed.getValueInt() * tile.tier * 100) + "%";
        super.func_73863_a(mx, my, partial);
    }
    @Override protected void func_146284_a(GuiButton b) {
        if (b.field_146127_k == 1) field_146297_k.func_147108_a(new TargetListScreen(this));
        if (b.field_146127_k == 2) field_146297_k.func_147108_a(null);
    }
    void send(int op, int value) {
        Torcherino.network.sendToServer(new DirectedAction(tile.func_174877_v(), tile.id(), op, value));
    }
    @Override public void func_146281_b() { send(DirectedAction.SETTINGS, speed.getValueInt()); }
}
