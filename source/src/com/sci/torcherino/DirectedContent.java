package com.sci.torcherino;

import com.sci.torcherino.blocks.blocks.DirectedTorch;
import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.*;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.*;

public final class DirectedContent {
    public static final DirectedTorch[] TORCHES = {
        new DirectedTorch("directed_torcherino", 1),
        new DirectedTorch("compressed_directed_torcherino", 9),
        new DirectedTorch("double_compressed_directed_torcherino", 81)
    };
    public static final Selector SELECTOR = new Selector();

    public static void register() {
        for (DirectedTorch torch : TORCHES) {
            ForgeRegistries.BLOCKS.register(torch);
            ForgeRegistries.ITEMS.register(new ItemBlock(torch) {
                @Override public void func_150895_a(CreativeTabs tab, NonNullList<ItemStack> items) {
                    if (tab == CreativeTabs.field_78027_g) items.add(new ItemStack(this));
                }
                @Override public void func_77624_a(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
                    lines.add(Selector.text("limits", torch.tier * 400).func_150260_c());
                    lines.add(Selector.text("torch_hint").func_150260_c());
                }
            }.setRegistryName(torch.getRegistryName()));
            TorcherinoRegistry.blacklistBlock(torch);
        }
        ForgeRegistries.ITEMS.register(SELECTOR);
        GameRegistry.registerTileEntity(TileDirectedTorcherino.class, "torcherino:directed_torcherino_tile");
        GameRegistry.registerTileEntity(TileDirectedTorcherino.Compressed.class, "torcherino:compressed_directed_torcherino_tile");
        GameRegistry.registerTileEntity(TileDirectedTorcherino.DoubleCompressed.class, "torcherino:double_compressed_directed_torcherino_tile");
    }
}
