package torcherino.client;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import torcherino.block.entity.TorcherinoBlockEntity;

/**
 * Client-side state for the range box shown after sneak-clicking a torch.
 * Holds plain data only (no client classes) so it stays safe to load on a dedicated server.
 */
public final class RangeDisplay {
    private static final long SHOW_MILLIS = 5000L;

    private static BlockPos pos;
    private static int xRange, zRange, yRange, speed;
    private static long displayUntil;

    private RangeDisplay() {
    }

    public static void show(Player player, BlockEntity blockEntity) {
        if (!(blockEntity instanceof TorcherinoBlockEntity torcherino)) {
            return;
        }
        show(player, torcherino.getBlockPos(), torcherino.getXRange(), torcherino.getZRange(), torcherino.getYRange(), torcherino.getSpeed());
        if (torcherino.directed) player.displayClientMessage(Component.translatable("directed.torcherino.range", speed * 100, torcherino.targetCount()), true);
    }

    public static void show(Player player, BlockPos blockPos, int xRange, int zRange, int yRange, int speed) {
        pos = blockPos;
        RangeDisplay.xRange = xRange;
        RangeDisplay.zRange = zRange;
        RangeDisplay.yRange = yRange;
        RangeDisplay.speed = speed;
        displayUntil = System.currentTimeMillis() + SHOW_MILLIS;
        player.displayClientMessage(Component.translatable("gui.torcherino.range_display",
                xRange * 2 + 1, yRange * 2 + 1, zRange * 2 + 1, 100 * (speed == 0 ? 1 : speed)), true);
    }

    public static boolean visible() {
        return pos != null && System.currentTimeMillis() < displayUntil;
    }

    public static BlockPos getPos() {
        return pos;
    }

    public static int getXRange() {
        return xRange;
    }

    public static int getZRange() {
        return zRange;
    }

    public static int getYRange() {
        return yRange;
    }

    public static int getSpeed() {
        return speed;
    }
}
