package com.sci.torcherino.blocks.blocks;

import com.sci.torcherino.*;
import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import com.sci.torcherino.network.RangeScreenMessage;
import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class DirectedTorch extends BlockTorch {
    public final int tier;
    public DirectedTorch(String name, int tier) {
        this.tier = tier;
        setRegistryName("torcherino", name);
        func_149663_c("torcherino." + name);
        func_149711_c(0);
        func_149715_a(0.9375f);
        func_149672_a(SoundType.field_185848_a);
    }
    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) {
        if (tier == 81) return new TileDirectedTorcherino.DoubleCompressed();
        if (tier == 9) return new TileDirectedTorcherino.Compressed();
        return new TileDirectedTorcherino();
    }
    @Override public void func_180633_a(World w, BlockPos p, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.func_180633_a(w, p, state, placer, stack);
        if (!w.field_72995_K && placer instanceof EntityPlayer && w.func_175625_s(p) instanceof TileDirectedTorcherino)
            ((TileDirectedTorcherino) w.func_175625_s(p)).owner(placer.func_110124_au());
    }
    private void power(World w, BlockPos p) {
        if (!w.field_72995_K && w.func_175625_s(p) instanceof TileDirectedTorcherino)
            ((TileDirectedTorcherino) w.func_175625_s(p)).powered(w.func_175687_A(p) > 0);
    }
    @Override public void func_176213_c(World w, BlockPos p, IBlockState state) {
        super.func_176213_c(w, p, state);
        power(w, p);
    }
    @Override public void func_189540_a(IBlockState state, World w, BlockPos p, Block b, BlockPos from) {
        super.func_189540_a(state, w, p, b, from);
        power(w, p);
    }
    @Override public boolean func_180639_a(World w, BlockPos p, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float x, float y, float z) {
        if (hand != EnumHand.MAIN_HAND || !(w.func_175625_s(p) instanceof TileDirectedTorcherino)) return false;
        TileDirectedTorcherino tile = (TileDirectedTorcherino) w.func_175625_s(p);
        if (player.func_70093_af()) {
            if (player instanceof EntityPlayerMP) {
                player.func_146105_b(Selector.text("range", tile.speed() * tier * 100, tile.count()), true);
                Torcherino.network.sendTo(new RangeScreenMessage(p.func_177986_g(), RangeScreenMessage.ACTION_SHOW,
                        new RangeValues(64, 64, 64, tile.speed()), tier, 64, 64), (EntityPlayerMP) player);
            }
        } else if (w.field_72995_K) Torcherino.proxy.openDirected(tile);
        return true;
    }
}
