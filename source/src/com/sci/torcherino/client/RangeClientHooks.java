package com.sci.torcherino.client;

import com.sci.torcherino.network.KeyHandler;
import com.sci.torcherino.DirectedContent;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.input.Keyboard;

import net.minecraftforge.common.MinecraftForge;

/**
 * 客户端注入点：替代 ClientProxy.preInit 里的 KeyHandler.preInit()。
 * 先执行原逻辑，再把世界内方框的渲染监听注册到 Forge 事件总线。
 * 这个类是客户端专属的（ClientProxy 只会被客户端加载），服务端不会碰。
 */
public final class RangeClientHooks {

    public static KeyBinding batch;

    private RangeClientHooks() {
    }

    public static void init() {
        KeyHandler.preInit();
        batch = new KeyBinding("key.torcherino.batch", Keyboard.KEY_LCONTROL, "key.categories.gameplay");
        ClientRegistry.registerKeyBinding(batch);
        MinecraftForge.EVENT_BUS.register(new DirectedRenderer());
        for (Block block : DirectedContent.TORCHES) {
            ModelLoader.setCustomModelResourceLocation(Item.func_150898_a(block), 0,
                    new ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
        ModelLoader.setCustomModelResourceLocation(DirectedContent.SELECTOR, 0,
                new ModelResourceLocation(DirectedContent.SELECTOR.getRegistryName(), "inventory"));
        MinecraftForge.EVENT_BUS.register(new RangeRenderer());
    }
}
