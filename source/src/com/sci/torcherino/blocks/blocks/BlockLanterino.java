package com.sci.torcherino.blocks.blocks;

import com.sci.torcherino.RangeHooks;
import com.sci.torcherino.Torcherino;
import com.sci.torcherino.blocks.tiles.TileTorcherino;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class BlockLanterino
extends BlockPumpkin {
    public BlockLanterino() {
        this.func_149711_c(1.0f);
        this.func_149672_a(SoundType.field_185848_a);
        this.func_149715_a(1.0f);
        this.func_149663_c("torcherino.lanterino");
    }

    public void func_176213_c(World world, BlockPos pos, IBlockState state) {
        TileEntity tile;
        if (!world.field_72995_K && (tile = world.func_175625_s(pos)) != null && tile instanceof TileTorcherino) {
            RangeHooks.onPowered((TileTorcherino)tile, world.func_175687_A(pos) > 0);
        }
        super.func_176213_c(world, pos, state);
        if (Torcherino.logPlacement) {
            Torcherino.logger.info(((Object)((Object)this)).getClass().getName().substring(30) + " was placed at " + pos.func_177958_n() + ", " + pos.func_177956_o() + ", " + pos.func_177952_p());
        }
    }

    public void func_189540_a(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        TileEntity tile;
        if (!world.field_72995_K && (tile = world.func_175625_s(pos)) != null && tile instanceof TileTorcherino) {
            RangeHooks.onPowered((TileTorcherino)tile, world.func_175687_A(pos) > 0);
        }
        super.func_189540_a(state, world, pos, block, fromPos);
    }

    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileTorcherino();
    }
}

