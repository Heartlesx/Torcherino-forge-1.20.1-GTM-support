package torcherino.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import torcherino.TorcherinoImpl;
import torcherino.api.Tier;
import torcherino.api.TorcherinoAPI;
import torcherino.client.RangeDisplay;
import torcherino.client.screen.widgets.GradatedSliderWidget;
import torcherino.client.screen.widgets.StateButtonWidget;
import torcherino.platform.NetworkUtils;

public final class TorcherinoScreen extends Screen {
    private static final ResourceLocation SCREEN_TEXTURE = new ResourceLocation(TorcherinoImpl.MOD_ID, "textures/screens/torcherino.png");
    private static final int screenWidth = 245;
    private static final int screenHeight = 123;

    private final BlockPos blockPos;
    private final java.util.UUID directedId;
    private final Tier tier;
    private final Component cached_title;
    private int xRange, zRange, yRange, speed, redstoneMode, left, top;

    public TorcherinoScreen(Component title, int xRange, int zRange, int yRange, int speed, int redstoneMode, BlockPos pos, ResourceLocation tierID) {
        super(title);
        this.tier = TorcherinoAPI.INSTANCE.getTier(tierID);
        this.blockPos = pos;
        this.xRange = xRange;
        this.zRange = zRange;
        this.yRange = yRange;
        var level = net.minecraft.client.Minecraft.getInstance().level;
        directedId = level.getBlockEntity(pos) instanceof torcherino.block.entity.TorcherinoBlockEntity be ? be.identity() : null;
        this.speed = speed == 0 && directedId == null ? 1 : speed;
        this.redstoneMode = redstoneMode;
        this.cached_title = title;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        left = (width - screenWidth) / 2;
        top = (height - screenHeight) / 2;
        int min = directedId == null ? 1 : 0;
        int span = tier.maxSpeed() - min;
        this.addRenderableWidget(new GradatedSliderWidget(left + 8, top + 20, 205, (double) (speed - min) / span, tier.maxSpeed()) {
            @Override
            protected void updateMessage() {
                this.setMessage(Component.translatable("gui.torcherino.speed", 100 * TorcherinoScreen.this.speed));
            }

            @Override
            protected void applyValue() {
                TorcherinoScreen.this.speed = min + (int) Math.round(value * span);
                value = (double) (speed - min) / span;
                refreshDisplay();
            }
        });
        if (directedId != null) {
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(torcherino.Selector.text("manage"),
                    b -> minecraft.setScreen(new torcherino.client.TargetScreen(this, blockPos, directedId)))
                    .bounds(left + 8, top + 95, 229, 20).build());
        } else {
            this.addRenderableWidget(new GradatedSliderWidget(left + 8, top + 45, 205, (double) xRange / tier.xzRange(), tier.xzRange()) {
                @Override
                protected void updateMessage() {
                    this.setMessage(Component.translatable("gui.torcherino.x_range", TorcherinoScreen.this.xRange * 2 + 1));
                }

                @Override
                protected void applyValue() {
                    TorcherinoScreen.this.xRange = (int) Math.round(value * TorcherinoScreen.this.tier.xzRange());
                    value = (double) xRange / tier.xzRange();
                    refreshDisplay();
                }
            });
            this.addRenderableWidget(new GradatedSliderWidget(left + 8, top + 70, 205, (double) zRange / tier.xzRange(), tier.xzRange()) {
                @Override
                protected void updateMessage() {
                    this.setMessage(Component.translatable("gui.torcherino.z_range", TorcherinoScreen.this.zRange * 2 + 1));
                }

                @Override
                protected void applyValue() {
                    TorcherinoScreen.this.zRange = (int) Math.round(value * TorcherinoScreen.this.tier.xzRange());
                    value = (double) zRange / tier.xzRange();
                    refreshDisplay();
                }
            });
            this.addRenderableWidget(new GradatedSliderWidget(left + 8, top + 95, 205, (double) yRange / tier.yRange(), tier.yRange()) {
                @Override
                protected void updateMessage() {
                    this.setMessage(Component.translatable("gui.torcherino.y_range", TorcherinoScreen.this.yRange * 2 + 1));
                }

                @Override
                protected void applyValue() {
                    TorcherinoScreen.this.yRange = (int) Math.round(value * TorcherinoScreen.this.tier.yRange());
                    value = (double) yRange / tier.yRange();
                    refreshDisplay();
                }
            });
        }
        this.addRenderableWidget(new StateButtonWidget(this, left + 217, top + 20, font) {
            ItemStack buttonIcon;

            @Override
            protected void initialize() {
                this.setButtonMessage();
                this.setButtonIcon();
            }

            private void setButtonMessage() {
                String translationKey = switch (TorcherinoScreen.this.redstoneMode) {
                    case 0 -> "gui.torcherino.mode.normal";
                    case 1 -> "gui.torcherino.mode.inverted";
                    case 2 -> "gui.torcherino.mode.ignored";
                    case 3 -> "gui.torcherino.mode.off";
                    default -> "gui.torcherino.mode.error";
                };
                this.setNarrationMessage(Component.translatable("gui.torcherino.mode", Component.translatable(translationKey)));
            }

            private void setButtonIcon() {
                switch (TorcherinoScreen.this.redstoneMode) {
                    case 0 -> this.buttonIcon = new ItemStack(Items.REDSTONE);
                    case 1 -> this.buttonIcon = new ItemStack(Items.REDSTONE_TORCH);
                    case 2 -> this.buttonIcon = new ItemStack(Items.GUNPOWDER);
                    case 3 -> this.buttonIcon = new ItemStack(Items.REDSTONE_LAMP);
                    default -> this.buttonIcon = new ItemStack(Items.FURNACE);
                }
            }

            @Override
            protected void nextState() {
                TorcherinoScreen.this.redstoneMode = (TorcherinoScreen.this.redstoneMode + 1) % 4;
                this.initialize();
            }

            @Override
            protected ItemStack getButtonIcon() {
                return buttonIcon;
            }
        });
        refreshDisplay();
    }

    private void refreshDisplay() {
        if (directedId == null && minecraft != null && minecraft.player != null) {
            RangeDisplay.show(minecraft.player, blockPos, xRange, zRange, yRange, speed);
        }
    }

    @Override
    public void render(GuiGraphics context, int x, int y, float partialTicks) {
        context.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680);
        ResourceLocation panel = directedId == null ? SCREEN_TEXTURE : torcherino.client.TargetScreen.PANEL;
        RenderSystem.setShaderTexture(0, panel);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        context.blit(panel, left, top, 0, 0, screenWidth, screenHeight);
        context.drawString(font, cached_title.getVisualOrderText(), (int) ((width - font.width(cached_title)) / 2.0f), top + 6, 4210752,false);
        if (directedId != null && minecraft.level.getBlockEntity(blockPos) instanceof torcherino.block.entity.TorcherinoBlockEntity be) {
            Component info = torcherino.Selector.text("info", be.targetCount());
            context.drawString(font, info, (width - font.width(info)) / 2, top + 62, 4210752, false);
        }
        super.render(context, x, y, partialTicks);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.matches(keyCode, 0)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (directedId != null) new torcherino.DirectedAction(blockPos, directedId, torcherino.DirectedAction.Op.SETTINGS, speed, redstoneMode).send();
        else NetworkUtils.getInstance().c2s_updateTorcherinoValues(blockPos, xRange, zRange, yRange, speed, redstoneMode);
        super.onClose();
    }
}
