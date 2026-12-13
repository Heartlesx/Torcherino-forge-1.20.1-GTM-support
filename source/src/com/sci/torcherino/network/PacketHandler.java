package com.sci.torcherino.network;

import com.sci.torcherino.Torcherino;
import com.sci.torcherino.network.MessageModifierKey;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.relauncher.Side;

public class PacketHandler {
    public static void preInit() {
        Torcherino.network.registerMessage(MessageModifierKey.class, MessageModifierKey.class, 0, Side.SERVER);
    }

    public static void sendUpdateToSever(boolean isKeyPressed) {
        Torcherino.network.sendToServer((IMessage)new MessageModifierKey(isKeyPressed));
    }
}

