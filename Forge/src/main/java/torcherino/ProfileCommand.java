package torcherino;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import torcherino.compat.TorchProfile;

@Mod.EventBusSubscriber(modid = Torcherino.MOD_ID)
public final class ProfileCommand {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("torcherino")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("profile")
                        .then(Commands.literal("start").executes(context -> start(context.getSource())))
                        .then(Commands.literal("stop").executes(context -> {
                            if (!TorchProfile.active()) {
                                context.getSource().sendFailure(Component.literal("当前没有采集任务"));
                                return 0;
                            }
                            finish(context.getSource().getServer());
                            return 1;
                        }))));
    }

    private static int start(CommandSourceStack source) {
        if (TorchProfile.active()) {
            source.sendFailure(Component.literal("正在采集，使用 /torcherino profile stop 提前结束"));
            return 0;
        }
        TorchProfile.start();
        source.sendSuccess(() -> Component.literal("火把性能采集已开始，60 秒后报告写入服务端 latest.log"), false);
        return 1;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (!TorchProfile.active()) return;
        if (event.phase == TickEvent.Phase.START) {
            TorchProfile.beginTick();
        } else if (TorchProfile.nextTick()) {
            finish(event.getServer());
        }
    }

    private static void finish(net.minecraft.server.MinecraftServer server) {
        String report = TorchProfile.finish();
        Torcherino.LOGGER.info(report);
        String summary = report.lines().limit(3).collect(java.util.stream.Collectors.joining("\n"))
                + "\n详细分段、坐标及慢刻见服务端 logs/latest.log";
        server.getPlayerList().getPlayers().stream().filter(player -> player.hasPermissions(2))
                .forEach(player -> player.sendSystemMessage(Component.literal(summary)));
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        TorchProfile.clear();
    }
}
