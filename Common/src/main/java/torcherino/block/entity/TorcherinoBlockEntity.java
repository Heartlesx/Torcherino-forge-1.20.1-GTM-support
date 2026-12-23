package torcherino.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import torcherino.api.Tier;
import torcherino.api.TierSupplier;
import torcherino.api.TorcherinoAPI;
import torcherino.compat.GTCEuCompat;
import torcherino.compat.TorchProfile;
import torcherino.config.Config;
import torcherino.platform.NetworkUtils;

public class TorcherinoBlockEntity extends BlockEntity implements Nameable, TierSupplier {
    public static int randomTicks;
    private Component customName;
    private int xRange, yRange, zRange, speed, redstoneMode;
    private Iterable<BlockPos> area;
    private boolean active;
    private ResourceLocation tierID;
    private String uuid = "";
    public final boolean directed;
    private java.util.UUID identity;
    private java.util.BitSet targets;
    private int targetCount;

    public java.util.UUID identity() { return identity; }
    public int targetCount() { return targetCount; }
    public java.util.BitSet targets() { return (java.util.BitSet) targets.clone(); }

    public void updateTargets(java.util.BitSet next) {
        targets = (java.util.BitSet) next.clone();
        targetCount = targets.cardinality();
        area = targets.stream().mapToObj(i -> Targets.position(worldPosition, i)).toList();
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public TorcherinoBlockEntity(BlockPos pos, BlockState state) {
        super(BuiltInRegistries.BLOCK_ENTITY_TYPE.get(new ResourceLocation("torcherino", "torcherino")), pos, state);
        directed = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("directed_torcherino");
        if (directed) {
            identity = java.util.UUID.randomUUID();
            targets = new java.util.BitSet();
            area = java.util.List.of();
            xRange = yRange = zRange = Targets.RADIUS;
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TorcherinoBlockEntity entity) {
        if (!entity.active || entity.speed == 0 || (entity.directed && (level.isClientSide || entity.targetCount == 0)) || (entity.xRange == 0 && entity.yRange == 0 && entity.zRange == 0)) {
            return;
        }
        if (!Config.INSTANCE.online_mode.equals("") && !NetworkUtils.getInstance().s_isPlayerOnline(entity.getOwner())) {
            return;
        }
        // todo: get on load and then when updated
        randomTicks = level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        entity.area.forEach(entity::tickBlock);
    }

    @Override
    public boolean hasCustomName() {
        return customName != null;
    }

    @Override
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(Component name) {
        customName = name;
    }

    private String getOwner() {
        return uuid;
    }

    public void setOwner(String s) {
        uuid = s;
    }

    @Override
    public Component getName() {
        return hasCustomName() ? customName : Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (!level.isClientSide()) {
            level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> getBlockState().neighborChanged(level, worldPosition, null, null, false)));
        }
    }

    private void tickBlock(BlockPos pos) {
        if (directed && !level.hasChunkAt(pos)) return;
        BlockState blockState = level.getBlockState(pos);
        Block block = blockState.getBlock();
        if (block instanceof TierSupplier || TorcherinoAPI.INSTANCE.isBlockBlacklisted(block)) {
            return;
        }
        if (level instanceof ServerLevel && block.isRandomlyTicking(blockState) &&
                level.getRandom().nextInt(Mth.clamp(4096 / (speed * Config.INSTANCE.random_tick_rate), 1, 4096)) < randomTicks) {
            blockState.randomTick((ServerLevel) level, pos, level.getRandom());
        }
        if (!(block instanceof EntityBlock entityBlock)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity != null) {
            //noinspection unchecked
            BlockEntityTicker<BlockEntity> ticker = (BlockEntityTicker<BlockEntity>) entityBlock.getTicker(level, blockState, blockEntity.getType());
            if (blockEntity.isRemoved() || TorcherinoAPI.INSTANCE.isBlockEntityBlacklisted(blockEntity.getType()) || ticker == null) {
                return;
            }
            // The block entity type is fixed for this loop. Only GT machines need per-tick compatibility checks.
            boolean gtMachine = GTCEuCompat.isMachine(blockEntity);
            TorchProfile.Target target = null;
            if (gtMachine && TorchProfile.active()) {
                target = TorchProfile.beginTarget(blockEntity, BuiltInRegistries.BLOCK.getKey(block).toString(), speed);
                if (target.location == null) {
                    target.location = level.dimension().location() + " " + pos.toShortString();
                }
            }
            for (int remaining = speed; remaining > 0 && !blockEntity.isRemoved();) {
                int handled = gtMachine ? GTCEuCompat.tick(blockEntity, remaining, target) : 0;
                if (handled == 0) {
                    if (target != null) target.fallbacks++;
                    ticker.tick(level, pos, blockState, blockEntity);
                    handled = 1;
                }
                remaining -= handled;
            }
            if (target != null) target.end();
        }
    }

    public boolean readClientData(int xRange, int zRange, int yRange, int speed, int redstoneMode) {
        Tier tier = TorcherinoAPI.INSTANCE.getTiers().get(getTier());
        if ((directed || (this.valueInRange(xRange, 0, tier.xzRange()) &&
                this.valueInRange(zRange, 0, tier.xzRange()) &&
                this.valueInRange(yRange, 0, tier.yRange()))) &&
                this.valueInRange(speed, 0, tier.maxSpeed()) &&
                this.valueInRange(redstoneMode, 0, 3)) {
            this.speed = speed;
            this.redstoneMode = redstoneMode;
            if (!directed) {
                this.xRange = xRange;
                this.zRange = zRange;
                this.yRange = yRange;
                area = BlockPos.betweenClosed(worldPosition.offset(-xRange, -yRange, -zRange), worldPosition.offset(xRange, yRange, zRange));
            }
            this.getBlockState().neighborChanged(level, worldPosition, null, null, false);
            this.setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            return true;
        }
        return false;
    }

    private boolean valueInRange(int value, int min, int max) {
        return value >= min && value <= max;
    }

    @Override
    public ResourceLocation getTier() {
        if (tierID == null) {
            Block block = this.getBlockState().getBlock();
            if (block instanceof TierSupplier supplier) {
                tierID = supplier.getTier();
            }
        }
        return tierID;
    }

    public int getXRange() {
        return xRange;
    }

    public int getZRange() {
        return zRange;
    }

    public int getYRange() {
        return yRange;
    }

    public int getSpeed() {
        return speed;
    }

    public void setPoweredByRedstone(boolean powered) {
        switch (redstoneMode) {
            case 0 -> active = !powered;
            case 1 -> active = powered;
            case 2 -> active = true;
            case 3 -> active = false;
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (directed) Targets.write(tag, "Targets", targets);
        saveSettings(tag);
    }

    private void saveSettings(CompoundTag tag) {
        if (directed) {
            tag.putUUID("TorchId", identity);
            tag.putInt("TargetCount", targetCount);
        }
        if (this.hasCustomName()) {
            tag.putString("CustomName", Component.Serializer.toJson(getCustomName()));
        }
        tag.putInt("XRange", xRange);
        tag.putInt("ZRange", zRange);
        tag.putInt("YRange", yRange);
        tag.putInt("Speed", speed);
        tag.putInt("RedstoneMode", redstoneMode);
        tag.putBoolean("Active", active);
        tag.putString("Owner", getOwner() == null ? "" : getOwner());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("CustomName", 8)) {
            this.setCustomName(Component.Serializer.fromJson(tag.getString("CustomName")));
        }
        xRange = tag.getInt("XRange");
        zRange = tag.getInt("ZRange");
        yRange = tag.getInt("YRange");
        speed = tag.getInt("Speed");
        redstoneMode = tag.getInt("RedstoneMode");
        active = tag.getBoolean("Active");
        uuid = tag.getString("Owner");
        if (directed) {
            xRange = yRange = zRange = Targets.RADIUS;
            if (tag.hasUUID("TorchId")) identity = tag.getUUID("TorchId");
            targets = Targets.read(tag, "Targets");
            targetCount = tag.contains("Targets") ? targets.cardinality() : tag.getInt("TargetCount");
            area = targets.stream().mapToObj(i -> Targets.position(worldPosition, i)).toList();
            return;
        }

        area = BlockPos.betweenClosed(worldPosition.getX() - xRange, worldPosition.getY() - yRange, worldPosition.getZ() - zRange,
                worldPosition.getX() + xRange, worldPosition.getY() + yRange, worldPosition.getZ() + zRange);
    }

    @Override
    public CompoundTag getUpdateTag() {
        if (!directed) return saveWithoutMetadata();
        CompoundTag tag = new CompoundTag();
        saveSettings(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void openTorcherinoScreen(ServerPlayer player) {
        NetworkUtils.getInstance().s2c_openTorcherinoScreen(player, worldPosition, this.getName(), xRange, zRange, yRange, speed, redstoneMode);
    }
}
