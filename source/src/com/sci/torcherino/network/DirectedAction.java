package com.sci.torcherino.network;

import com.sci.torcherino.*;
import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.*;

public class DirectedAction implements IMessage {
    public static final int CLICK = 0, BATCH = 1, LIST = 2, REMOVE = 3, CLEAR = 4, SETTINGS = 5;
    private long pos;
    private UUID id;
    private int op, value, mode;
    public DirectedAction() {}
    public DirectedAction(BlockPos pos, UUID id, int op, int value) {
        this.pos = pos.func_177986_g();
        this.id = id;
        this.op = op;
        this.value = value;
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeLong(pos).writeLong(id.getMostSignificantBits()).writeLong(id.getLeastSignificantBits());
        b.writeByte(op).writeInt(value).writeInt(mode);
    }
    @Override public void fromBytes(ByteBuf b) {
        pos = b.readLong();
        id = new UUID(b.readLong(), b.readLong());
        op = b.readUnsignedByte();
        value = b.readInt();
        mode = b.readInt();
    }
    public static class Handler implements IMessageHandler<DirectedAction, IMessage> {
        @Override public IMessage onMessage(DirectedAction msg, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().field_147369_b;
            player.func_71121_q().func_152344_a(() -> msg.apply(player));
            return null;
        }
    }
    private void apply(EntityPlayerMP player) {
        BlockPos p = BlockPos.func_177969_a(pos);
        World world = player.field_70170_p;
        if (player.func_175149_v() || player.func_70092_e(p.func_177958_n() + .5, p.func_177956_o() + .5,
                p.func_177952_p() + .5) > 64 || !world.func_175667_e(p)) return;
        if (op == CLICK || op == BATCH) {
            if (player.func_184614_ca().func_77973_b() instanceof Selector)
                player.func_146105_b(Selector.click(player, p, op == BATCH), true);
            return;
        }
        TileEntity target = world.func_175625_s(p);
        if (!(target instanceof TileDirectedTorcherino)) return;
        TileDirectedTorcherino tile = (TileDirectedTorcherino) target;
        if (!id.equals(tile.id())) return;
        if (op == SETTINGS) { tile.speed(value); return; }
        BitSet bits = tile.targets();
        if (op == CLEAR) bits.clear();
        else if (op == REMOVE && value >= 0 && value < Targets.SIZE) bits.clear(value);
        else if (op != LIST) return;
        if (op != LIST) tile.updateTargets(bits);
        long[] words = bits.toLongArray();
        for (int i = 0; i < Math.max(1, words.length); i += TargetPart.CHUNK)
            Torcherino.network.sendTo(new TargetPart(id, words, i), player);
    }
}
