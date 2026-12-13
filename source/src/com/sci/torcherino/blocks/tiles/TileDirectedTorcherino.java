package com.sci.torcherino.blocks.tiles;

import com.sci.torcherino.GTCECompat;
import com.sci.torcherino.Targets;
import com.sci.torcherino.TorcherinoRegistry;
import java.util.BitSet;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.IFluidBlock;

public class TileDirectedTorcherino extends TileEntity implements ITickable {
    public static final class Compressed extends TileDirectedTorcherino { public Compressed() { super(9); } }
    public static final class DoubleCompressed extends TileDirectedTorcherino { public DoubleCompressed() { super(81); } }
    public final int tier;
    private UUID id = UUID.randomUUID(), owner;
    private BitSet targets = new BitSet();
    private int count, speed;
    private boolean powered;

    public TileDirectedTorcherino() { this(1); }
    private TileDirectedTorcherino(int tier) { this.tier = tier; }
    public UUID id() { return id; }
    public int count() { return count; }
    public int speed() { return speed; }
    public BitSet targets() { return (BitSet) targets.clone(); }
    public void owner(UUID value) { owner = value; sync(); }
    public void powered(boolean value) { if (powered != value) { powered = value; sync(); } }
    public void speed(int value) { speed = Math.max(0, Math.min(4, value)); sync(); }
    public void updateTargets(BitSet value) {
        targets = (BitSet) value.clone();
        count = targets.cardinality();
        sync();
    }

    private void sync() {
        func_70296_d();
        IBlockState state = field_145850_b.func_180495_p(field_174879_c);
        field_145850_b.func_184138_a(field_174879_c, state, state, 2);
    }

    @Override public void func_73660_a() {
        World world = field_145850_b;
        if (world.field_72995_K || powered || speed == 0 || count == 0) return;
        if (owner != null && world.func_73046_m().func_184103_al().func_177451_a(owner) == null) return;
        for (int i = targets.nextSetBit(0); i >= 0; i = targets.nextSetBit(i + 1)) {
            BlockPos pos = Targets.position(field_174879_c, i);
            if (world.func_175667_e(pos)) tickBlock(world, pos, speed * tier);
        }
    }

    private void tickBlock(World world, BlockPos pos, int repeats) {
        IBlockState state = world.func_180495_p(pos);
        Block block = state.func_177230_c();
        if (block instanceof BlockLiquid || block instanceof IFluidBlock || TorcherinoRegistry.isBlockBlacklisted(block)) return;
        if (block.func_149653_t()) {
            for (int i = 0; i < repeats && world.func_180495_p(pos) == state; i++) {
                block.func_180650_b(world, pos, state, world.field_73012_v);
            }
        }
        if (world.func_180495_p(pos) != state || !block.hasTileEntity(state)) return;
        TileEntity tile = world.func_175625_s(pos);
        if (!(tile instanceof ITickable) || tile instanceof TileTorcherino || tile instanceof TileDirectedTorcherino
                || TorcherinoRegistry.isTileBlacklisted(tile.getClass())) return;
        for (int i = 0; i < repeats && !tile.func_145837_r(); i++) GTCECompat.tickTile((ITickable) tile);
    }

    @Override public NBTTagCompound func_189517_E_() {
        NBTTagCompound tag = super.func_189515_b(new NBTTagCompound());
        tag.func_186854_a("Id", id);
        tag.func_74768_a("Count", count);
        tag.func_74774_a("Speed", (byte) speed);
        tag.func_74757_a("PoweredByRedstone", powered);
        return tag;
    }
    @Override public NBTTagCompound func_189515_b(NBTTagCompound tag) {
        tag.func_179237_a(func_189517_E_());
        if (owner != null) tag.func_186854_a("Owner", owner);
        Targets.write(tag, "Targets", targets);
        return tag;
    }
    @Override public void func_145839_a(NBTTagCompound tag) {
        super.func_145839_a(tag);
        if (tag.func_186855_b("Id")) id = tag.func_186857_a("Id");
        owner = tag.func_186855_b("Owner") ? tag.func_186857_a("Owner") : null;
        speed = Math.max(0, Math.min(4, tag.func_74771_c("Speed")));
        powered = tag.func_74767_n("PoweredByRedstone");
        targets = Targets.read(tag, "Targets");
        count = tag.func_74764_b("Targets") ? targets.cardinality() : tag.func_74762_e("Count");
    }
    @Override public SPacketUpdateTileEntity func_189518_D_() {
        return new SPacketUpdateTileEntity(field_174879_c, -999, func_189517_E_());
    }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        func_145839_a(pkt.func_148857_g());
    }
}
