package torcherino;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import torcherino.api.TierSupplier;
import torcherino.block.entity.Targets;
import torcherino.block.entity.TorcherinoBlockEntity;

import java.util.*;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = Torcherino.MOD_ID)
public final class Selector extends Item {
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void intercept(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getItemStack().getItem() instanceof Selector)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) {
            var op = ClientHelper.BATCH.isDown() ? DirectedAction.Op.BATCH : DirectedAction.Op.CLICK;
            new DirectedAction(event.getPos(), new UUID(0, 0), op, 0, 0).send();
        }
    }

    public Selector() { super(new Properties().stacksTo(1)); }

    public static Component text(String key, Object... args) {
        return Component.translatable("directed.torcherino." + key, args);
    }

    public static boolean here(Level level, CompoundTag tag) {
        return tag != null && tag.hasUUID("Id") && tag.getString("Dim").equals(level.dimension().location().toString());
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        CompoundTag tag = stack.getTagElement("Link");
        if (tag == null) lines.add(text("unbound"));
        else {
            lines.add(Component.translatable(tag.getString("Type")));
            lines.add(Component.literal(tag.getString("Dim") + " " + BlockPos.of(tag.getLong("Pos")).toShortString()));
            lines.add(text("stats", tag.getInt("Count"), tag.getInt("Plus"), tag.getInt("Minus")));
        }
        lines.add(text("hint1"));
        lines.add(text("hint2"));
        lines.add(text("hint3"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            stack.removeTagKey("Link");
            player.displayClientMessage(text("unbound"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void snapshot(ItemStack stack, TorcherinoBlockEntity torch) {
        CompoundTag link = new CompoundTag();
        link.putUUID("Id", torch.identity());
        link.putLong("Pos", torch.getBlockPos().asLong());
        link.putString("Type", torch.getBlockState().getBlock().getDescriptionId());
        link.putString("Dim", torch.getLevel().dimension().location().toString());
        link.putInt("Count", torch.targetCount());
        Targets.write(link, "Base", torch.targets());
        stack.addTagElement("Link", link);
    }

    static Component click(ServerPlayer player, BlockPos pos, boolean batch) {
        ItemStack stack = player.getMainHandItem();
        Level level = player.level();
        CompoundTag link = stack.getTagElement("Link");
        if (level.getBlockEntity(pos) instanceof TorcherinoBlockEntity torch && torch.directed) {
            boolean same = here(level, link) && pos.asLong() == link.getLong("Pos") && torch.identity().equals(link.getUUID("Id"));
            if (player.isShiftKeyDown()) {
                if (link != null && (link.getInt("Plus") + link.getInt("Minus") > 0) &&
                        (!link.hasUUID("Confirm") || !torch.identity().equals(link.getUUID("Confirm")) || level.getGameTime() > link.getLong("Until"))) {
                    link.putUUID("Confirm", torch.identity());
                    link.putLong("Until", level.getGameTime() + 60);
                    return text("confirm");
                }
                snapshot(stack, torch);
                return text("linked", torch.getName(), torch.targetCount());
            }
            if (!same || batch) return text("wrong");
            BitSet base = Targets.read(link, "Base"), delta = Targets.read(link, "Delta"), live = torch.targets();
            int before = live.cardinality();
            BitSet removed = (BitSet) base.clone();
            removed.and(delta);
            live.andNot(removed);
            int minus = before - live.cardinality();
            delta.andNot(base);
            for (int i = delta.nextSetBit(0); i >= 0; i = delta.nextSetBit(i + 1)) {
                BlockPos target = Targets.position(pos, i);
                if (level.isOutsideBuildHeight(target) || (level.hasChunkAt(target) && level.getBlockState(target).getBlock() instanceof TierSupplier)) continue;
                live.set(i);
            }
            torch.updateTargets(live);
            snapshot(stack, torch);
            return text("sent", live.cardinality() - before + minus, minus, live.cardinality());
        }
        if (link == null) return text("unbound");
        if (!here(level, link)) return text("dimension", link.getString("Dim"));
        if (!player.isShiftKeyDown() && !batch) return text("hint1");
        BlockPos origin = BlockPos.of(link.getLong("Pos"));
        if (level.hasChunkAt(origin) && (!(level.getBlockEntity(origin) instanceof TorcherinoBlockEntity t) || !link.getUUID("Id").equals(t.identity()))) return text("wrong");
        int start = Targets.index(origin, pos);
        if (start < 0) return text("far", Math.max(0, Math.abs(pos.getX()-origin.getX())-64), Math.max(0, Math.abs(pos.getY()-origin.getY())-64), Math.max(0, Math.abs(pos.getZ()-origin.getZ())-64));
        var block = level.getBlockState(pos).getBlock();
        if (block instanceof TierSupplier || level.getBlockState(pos).isAir()) return text("invalid");
        link.remove("Confirm");
        BitSet base = Targets.read(link, "Base"), delta = Targets.read(link, "Delta");
        boolean remove = base.get(start) ^ delta.get(start);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        boolean unloaded = false, edge = false;
        int count = 0;
        while (!queue.isEmpty() && count < 64) {
            BlockPos next = queue.remove();
            int i = Targets.index(origin, next);
            if (i < 0) { edge = true; continue; }
            if ((base.get(i) ^ delta.get(i)) != remove) continue;
            if (!level.hasChunkAt(next)) { unloaded = true; continue; }
            if (!level.getBlockState(next).is(block)) continue;
            delta.flip(i);
            count++;
            if (!batch) break;
            for (Direction direction : Direction.values()) queue.add(next.relative(direction));
        }
        Targets.write(link, "Delta", delta);
        int changed = delta.cardinality();
        delta.and(base);
        int minus = delta.cardinality();
        link.putInt("Plus", changed - minus);
        link.putInt("Minus", minus);
        return Component.empty().append(text(remove ? "remove_n" : "add_n", count, changed - minus, minus))
                .append(count == 64 ? text("limit") : Component.empty())
                .append(unloaded ? text("unloaded") : Component.empty()).append(edge ? text("edge") : Component.empty());
    }
}
