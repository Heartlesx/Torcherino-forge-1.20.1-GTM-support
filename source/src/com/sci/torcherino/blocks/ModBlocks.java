package com.sci.torcherino.blocks;

import com.sci.torcherino.blocks.blocks.BlockCompressedLanterino;
import com.sci.torcherino.blocks.blocks.BlockCompressedTorcherino;
import com.sci.torcherino.blocks.blocks.BlockDoubleCompressedLanterino;
import com.sci.torcherino.blocks.blocks.BlockDoubleCompressedTorcherino;
import com.sci.torcherino.blocks.blocks.BlockLanterino;
import com.sci.torcherino.blocks.blocks.BlockTorcherino;
import com.sci.torcherino.blocks.tiles.TileCompressedTorcherino;
import com.sci.torcherino.blocks.tiles.TileDoubleCompressedTorcherino;
import com.sci.torcherino.blocks.tiles.TileTorcherino;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;

@GameRegistry.ObjectHolder(value="torcherino")
public final class ModBlocks {
    public static BlockTorcherino torcherino;
    public static BlockTorcherino compressedTorcherino;
    public static BlockTorcherino doubleCompressedTorcherino;
    public static BlockLanterino lanterino;
    public static BlockLanterino compressedLanterino;
    public static BlockLanterino doubleCompressedLanterino;

    public static void preInit() {
        torcherino = new BlockTorcherino();
        compressedTorcherino = new BlockCompressedTorcherino();
        doubleCompressedTorcherino = new BlockDoubleCompressedTorcherino();
        lanterino = new BlockLanterino();
        compressedLanterino = new BlockCompressedLanterino();
        doubleCompressedLanterino = new BlockDoubleCompressedLanterino();
        ForgeRegistries.BLOCKS.register(torcherino.setRegistryName("blocktorcherino"));
        ForgeRegistries.BLOCKS.register(compressedTorcherino.setRegistryName("blockcompressedtorcherino"));
        ForgeRegistries.BLOCKS.register(doubleCompressedTorcherino.setRegistryName("blockdoublecompressedtorcherino"));
        ForgeRegistries.BLOCKS.register(lanterino.setRegistryName("blocklanterino"));
        ForgeRegistries.BLOCKS.register(compressedLanterino.setRegistryName("blockcompressedlanterino"));
        ForgeRegistries.BLOCKS.register(doubleCompressedLanterino.setRegistryName("blockdoublecompressedlanterino"));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)torcherino).setRegistryName(torcherino.getRegistryName()));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)compressedTorcherino).setRegistryName(compressedTorcherino.getRegistryName()));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)doubleCompressedTorcherino).setRegistryName(doubleCompressedTorcherino.getRegistryName()));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)lanterino).setRegistryName(lanterino.getRegistryName()));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)compressedLanterino).setRegistryName(compressedLanterino.getRegistryName()));
        ForgeRegistries.ITEMS.register(new ItemBlock((Block)doubleCompressedLanterino).setRegistryName(doubleCompressedLanterino.getRegistryName()));
        GameRegistry.registerTileEntity(TileTorcherino.class, (String)"torcherino:torcherino_tile");
        GameRegistry.registerTileEntity(TileCompressedTorcherino.class, (String)"torcherino:compressed_torcherino_tile");
        GameRegistry.registerTileEntity(TileDoubleCompressedTorcherino.class, (String)"torcherino:double_compressed_torcherino_tile");
    }

    public static void initRenders() {
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)torcherino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blocktorcherino"), "inventory"));
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)compressedTorcherino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blockcompressedtorcherino"), "inventory"));
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)doubleCompressedTorcherino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blockdoublecompressedtorcherino"), "inventory"));
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)lanterino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blocklanterino"), "inventory"));
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)compressedLanterino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blockcompressedlanterino"), "inventory"));
        ModelLoader.setCustomModelResourceLocation((Item)Item.func_150898_a((Block)doubleCompressedLanterino), (int)0, (ModelResourceLocation)new ModelResourceLocation(new ResourceLocation("torcherino", "blockdoublecompressedlanterino"), "inventory"));
    }
}

