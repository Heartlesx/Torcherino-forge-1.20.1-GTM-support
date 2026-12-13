package torcherino;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import torcherino.block.entity.TorcherinoBlockEntity;
import torcherino.client.TargetScreen;
import java.util.*;
import java.util.function.Supplier;
import static torcherino.platform.NetworkUtilsImpl.torcherinoChannel;

public record DirectedAction(BlockPos pos, UUID id, Op op, int value, int mode) {
    public enum Op { CLICK, BATCH, LIST, REMOVE, CLEAR, SETTINGS }

    public static void register() {
        torcherinoChannel.registerMessage(3, DirectedAction.class, DirectedAction::encode, DirectedAction::decode,
                DirectedAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        torcherinoChannel.registerMessage(4, Part.class, Part::encode, Part::decode, Part::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public void send() { torcherinoChannel.sendToServer(this); }

    private void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos).writeUUID(id).writeEnum(op).writeInt(value).writeInt(mode);
    }

    private static DirectedAction decode(FriendlyByteBuf buf) {
        return new DirectedAction(buf.readBlockPos(), buf.readUUID(), buf.readEnum(Op.class), buf.readInt(), buf.readInt());
    }

    private void handle(Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null || player.isSpectator() || !player.canReach(pos, 1.0) || !player.level().hasChunkAt(pos)) return;
            if (op == Op.CLICK || op == Op.BATCH) {
                if (player.getMainHandItem().getItem() instanceof Selector)
                    player.displayClientMessage(Selector.click(player, pos, op == Op.BATCH), true);
                return;
            }
            if (!(player.level().getBlockEntity(pos) instanceof TorcherinoBlockEntity torch) || !id.equals(torch.identity())) return;
            if (op == Op.SETTINGS) {
                torch.readClientData(0, 0, 0, value, mode);
                return;
            }
            BitSet targets = torch.targets();
            if (op == Op.CLEAR) targets.clear();
            if (op == Op.REMOVE && value >= 0 && value < torcherino.block.entity.Targets.SIZE) targets.clear(value);
            if (op != Op.LIST) torch.updateTargets(targets);
            long[] words = targets.toLongArray();
            for (int i = 0; i < Math.max(1, words.length); i += 4096) {
                int end = Math.min(i + 4096, words.length);
                torcherinoChannel.sendTo(new Part(id, i, end == words.length, Arrays.copyOfRange(words, i, end)),
                        player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
            }
        });
        ctx.setPacketHandled(true);
    }

    private record Part(UUID id, int offset, boolean last, long[] words) {
        void encode(FriendlyByteBuf buf) {
            buf.writeUUID(id).writeInt(offset).writeBoolean(last);
            buf.writeLongArray(words);
        }
        static Part decode(FriendlyByteBuf buf) {
            return new Part(buf.readUUID(), buf.readInt(), buf.readBoolean(), buf.readLongArray());
        }
        void handle(Supplier<NetworkEvent.Context> supplier) {
            var ctx = supplier.get();
            ctx.enqueueWork(() -> TargetScreen.accept(id, offset, last, words));
            ctx.setPacketHandled(true);
        }
    }
}
