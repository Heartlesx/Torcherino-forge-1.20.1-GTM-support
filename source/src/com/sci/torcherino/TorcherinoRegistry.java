package com.sci.torcherino;

import com.sci.torcherino.Torcherino;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

public class TorcherinoRegistry {
    private static Set<Block> blacklistedBlocks = new HashSet<Block>();
    private static Set<Class<? extends TileEntity>> blacklistedTiles = new HashSet<Class<? extends TileEntity>>();

    public static void blacklistString(String string) {
        if (string.indexOf(58) == -1) {
            try {
                Class<?> clazz = Torcherino.instance.getClass().getClassLoader().loadClass(string);
                if (clazz == null) {
                    Torcherino.logger.info("Class null: " + string);
                    return;
                }
                if (!TileEntity.class.isAssignableFrom(clazz)) {
                    Torcherino.logger.info("Class not a TileEntity: " + string);
                    return;
                }
                TorcherinoRegistry.blacklistTile(clazz.asSubclass(TileEntity.class));
            }
            catch (ClassNotFoundException e) {
                Torcherino.logger.info("Class not found: " + string + ", ignoring");
            }
        } else {
            String[] parts = string.split(":");
            if (parts.length != 2) {
                Torcherino.logger.info("Received malformed message: " + string);
                return;
            }
            Block block = (Block)Block.field_149771_c.func_82594_a(new ResourceLocation(parts[0], parts[1]));
            if (block == null) {
                Torcherino.logger.info("Could not find block: " + string + ", ignoring");
                return;
            }
            Torcherino.logger.info("Blacklisting block: " + block.func_149739_a());
            TorcherinoRegistry.blacklistBlock(block);
        }
    }

    public static void blacklistBlock(Block block) {
        blacklistedBlocks.add(block);
    }

    public static void blacklistTile(Class<? extends TileEntity> tile) {
        blacklistedTiles.add(tile);
    }

    public static boolean isBlockBlacklisted(Block block) {
        return blacklistedBlocks.contains(block);
    }

    public static boolean isTileBlacklisted(Class<? extends TileEntity> tile) {
        return blacklistedTiles.contains(tile);
    }
}

