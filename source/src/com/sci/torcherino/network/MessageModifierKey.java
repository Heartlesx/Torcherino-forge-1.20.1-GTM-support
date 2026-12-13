package com.sci.torcherino.network;

import com.sci.torcherino.Torcherino;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class MessageModifierKey
implements IMessage,
IMessageHandler<MessageModifierKey, MessageModifierKey> {
    public boolean pressed;

    public MessageModifierKey() {
    }

    public MessageModifierKey(boolean pressed) {
        this.pressed = pressed;
    }

    public void fromBytes(ByteBuf buf) {
        this.pressed = buf.readBoolean();
    }

    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(this.pressed);
    }

    public MessageModifierKey onMessage(MessageModifierKey msg, MessageContext ctx) {
        EntityPlayerMP player = ctx.getServerHandler().field_147369_b;
        if (Torcherino.keyStates.get(player) == null || Torcherino.keyStates.get(player) != msg.pressed) {
            Torcherino.keyStates.put((EntityPlayer)player, new Boolean(msg.pressed));
        }
        return null;
    }
}

