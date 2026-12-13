package com.sci.torcherino.network;

import com.sci.torcherino.RangeHooks;
import com.sci.torcherino.Torcherino;
import com.sci.torcherino.blocks.tiles.TileTorcherino;
import com.sci.torcherino.network.KeyHandler;
import com.sci.torcherino.network.PacketHandler;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class EventHandler {
    private boolean state = false;

    @SubscribeEvent
    @SideOnly(value=Side.CLIENT)
    public void clientTick(TickEvent.ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == TickEvent.Phase.END) {
            if (Minecraft.func_71410_x().func_147113_T()) {
                return;
            }
            if (Minecraft.func_71410_x().field_71439_g == null) {
                return;
            }
            GameSettings cfr_ignored_0 = Minecraft.func_71410_x().field_71474_y;
            boolean keyDown = GameSettings.func_100015_a((KeyBinding)KeyHandler.usageKey);
            if (keyDown != this.state) {
                PacketHandler.sendUpdateToSever(keyDown);
                this.state = keyDown;
            }
        }
    }

    @SubscribeEvent
    public void onPlayerRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == EnumHand.OFF_HAND) {
            return;
        }
        if (event.getEntityPlayer().func_184614_ca().func_77973_b() instanceof com.sci.torcherino.Selector) {
            event.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
            event.setCanceled(true);
            if (event.getWorld().field_72995_K) Torcherino.proxy.select(event.getPos());
            return;
        }
        EntityPlayer player = RangeHooks.capturePlayer(event);
        Block blockClicked = event.getWorld().func_180495_p(event.getPos()).func_177230_c();
        TileEntity tile = event.getWorld().func_175625_s(event.getPos());
        if (tile == null || !(tile instanceof TileTorcherino)) {
            return;
        }
        if (!event.getWorld().field_72995_K) {
            TileTorcherino torch = (TileTorcherino)tile;
            if (Torcherino.keyStates.get(player) == null) {
                RangeHooks.changeMode(torch, false);
            } else {
                RangeHooks.changeMode(torch, Torcherino.keyStates.get(player) == true);
            }
            player.func_146105_b((ITextComponent)RangeHooks.describe(torch), true);
        }
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
    }
}

