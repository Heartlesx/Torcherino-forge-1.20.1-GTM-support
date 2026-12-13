package com.sci.torcherino;

import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import com.sci.torcherino.client.DirectedTorchScreen;
import com.sci.torcherino.client.TargetListScreen;
import com.sci.torcherino.network.DirectedAction;
import com.sci.torcherino.network.TargetPart;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import java.util.UUID;
import com.sci.torcherino.blocks.ModBlocks;
import com.sci.torcherino.client.RangeClientHooks;

public class ClientProxy
extends CommonProxy {
    @Override public void select(BlockPos pos) {
        int op = RangeClientHooks.batch.func_151470_d() ? DirectedAction.BATCH : DirectedAction.CLICK;
        Torcherino.network.sendToServer(new DirectedAction(pos, new UUID(0, 0), op, 0));
    }
    @Override public void openDirected(TileDirectedTorcherino tile) {
        Minecraft.func_71410_x().func_147108_a(new DirectedTorchScreen(tile));
    }
    @Override public void receive(TargetPart part) {
        Minecraft mc = Minecraft.func_71410_x();
        mc.func_152344_a(() -> {
            if (mc.field_71462_r instanceof TargetListScreen) ((TargetListScreen) mc.field_71462_r).accept(part);
        });
    }
    @Override
    public void preInit() {
        super.preInit();
        ModBlocks.initRenders();
        RangeClientHooks.init();
    }
}

