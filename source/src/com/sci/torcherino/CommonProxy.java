package com.sci.torcherino;

import com.sci.torcherino.blocks.ModBlocks;
import com.sci.torcherino.network.EventHandler;
import net.minecraftforge.common.MinecraftForge;

public class CommonProxy {
    public void select(net.minecraft.util.math.BlockPos pos) {}
    public void openDirected(com.sci.torcherino.blocks.tiles.TileDirectedTorcherino tile) {}
    public void receive(com.sci.torcherino.network.TargetPart part) {}

    public void preInit() {
        RangeHooks.initPackets();
        ModBlocks.preInit();
        DirectedContent.register();
        MinecraftForge.EVENT_BUS.register((Object)new EventHandler());
    }
}

