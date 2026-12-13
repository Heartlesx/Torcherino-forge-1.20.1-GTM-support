package com.sci.torcherino.network;

import com.sci.torcherino.Targets;
import com.sci.torcherino.Torcherino;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.UUID;
import net.minecraftforge.fml.common.network.simpleimpl.*;

public class TargetPart implements IMessage {
    public static final int CHUNK = 4096;
    public UUID id;
    public int offset;
    public boolean last;
    public long[] words;
    public TargetPart() {}
    public TargetPart(UUID id, long[] all, int offset) {
        this.id = id;
        this.offset = offset;
        int end = Math.min(offset + CHUNK, all.length);
        words = Arrays.copyOfRange(all, offset, end);
        last = end == all.length;
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeLong(id.getMostSignificantBits()).writeLong(id.getLeastSignificantBits());
        b.writeInt(offset).writeBoolean(last).writeInt(words.length);
        for (long word : words) b.writeLong(word);
    }
    @Override public void fromBytes(ByteBuf b) {
        id = new UUID(b.readLong(), b.readLong());
        offset = b.readInt();
        last = b.readBoolean();
        int size = b.readInt();
        if (size < 0 || size > CHUNK || offset < 0 || offset > Targets.WORDS - size || size * 8 != b.readableBytes())
            throw new IllegalArgumentException("Invalid target fragment");
        words = new long[size];
        for (int i = 0; i < size; i++) words[i] = b.readLong();
    }
    public static class Handler implements IMessageHandler<TargetPart, IMessage> {
        @Override public IMessage onMessage(TargetPart msg, MessageContext ctx) {
            Torcherino.proxy.receive(msg);
            return null;
        }
    }
}
