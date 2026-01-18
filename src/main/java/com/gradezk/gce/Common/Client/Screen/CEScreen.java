package com.gradezk.gce.Common.Client.Screen;

import com.gradezk.gce.Common.Client.Screen.widgets.HueColorSlider;
import com.gradezk.gce.Common.Client.Screen.widgets.SkinToneSlider;
import com.gradezk.gce.Common.Client.Screen.widgets.ColorWheelWidget;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;

public class CEScreen extends Screen {
    private ResourceLocation right_bord = new ResourceLocation("gce:textures/ui/br1.png");

    // Slider textures
    private ResourceLocation sliderHandle = new ResourceLocation("gce:textures/ui/slider_handle.png");
    private ResourceLocation sliderBackground = new ResourceLocation("gce:textures/ui/slider_bg.png");

    private SkinToneSlider skinToneSlider;
    private HueColorSlider eyeColorSlider;
    private ColorWheelWidget hairColorWheel;
    private Button hairColorButton;

    private int currentSkinColor = 0xFFEAC9A0;
    private int currentEyeColor = 0x8B4513;
    private int currentHairColor = 0x8B4513;
    private int currentHairType = 0;

    private boolean colorWheelOpen = false;

    // Configure the maximum number of hair types available
    private static final int MAX_HAIR_TYPES = 10;
    private static final int MIN_HAIR_TYPE = 0;

    // Layout constants
    private static final int COLOR_BAR_WIDTH = 15;

    public CEScreen() {
        super(Component.literal("editor"));
    }

    @Override
    protected void init() {
        super.init();

        // Calculate positions
        int rightWidth = (int) (this.width * 0.3);
        int rightHeight = (int) (this.height * 0.8);
        int rightX = (int) (this.width - (rightWidth * 1.1));
        int rightY = (int) (this.height * 0.15);

        int buttonWidth = (int) (rightWidth * 0.25);
        int buttonHeight = 20;

        // Male button
        int buttonX1 = rightX + (int) (rightWidth * 0.2);
        int buttonY1 = rightY + (int) (this.height * 0.05);

        this.addRenderableWidget(
                Button.builder(
                                Component.literal("Male"),
                                button -> GCENetwork.INSTANCE.sendToServer(new SyncGender("male"))
                        )
                        .pos(buttonX1, buttonY1)
                        .size(buttonWidth, buttonHeight)
                        .build()
        );

        // Female button
        int buttonX2 = rightX + (int) (rightWidth * 0.7);
        int buttonY2 = rightY + (int) (this.height * 0.05);

        this.addRenderableWidget(
                Button.builder(
                                Component.literal("Female"),
                                button -> GCENetwork.INSTANCE.sendToServer(new SyncGender("female"))
                        )
                        .pos(buttonX2, buttonY2)
                        .size(buttonWidth, buttonHeight)
                        .build()
        );

        // Skin tone slider
        int distanceBetweenButtons = buttonX2 - (buttonX1 + buttonWidth);
        int sliderWidth = (buttonWidth * 2) + distanceBetweenButtons;
        int sliderHeight = 20;
        int sliderX = buttonX1;
        int sliderY = buttonY1 + buttonHeight + 10;

        skinToneSlider = new SkinToneSlider(
                sliderX,
                sliderY,
                sliderWidth,
                sliderHeight,
                sliderHandle,
                sliderBackground,
                color -> {
                    currentSkinColor = color;
                    GCENetwork.INSTANCE.sendToServer(new SyncSkinColor(color));
                }
        );

        this.addRenderableWidget(skinToneSlider);

        // Eye color hue slider
        int eyeSliderY = sliderY + sliderHeight + 15;
        int eyeSliderHeight = 20;
        int eyeSliderWidth = sliderWidth;

        eyeColorSlider = new HueColorSlider(
                sliderX,
                eyeSliderY,
                eyeSliderWidth,
                eyeSliderHeight,
                sliderHandle,
                sliderBackground,
                color -> {
                    currentEyeColor = color;
                    GCENetwork.INSTANCE.sendToServer(new SyncEyeColor(color));
                }
        );

        this.addRenderableWidget(eyeColorSlider);

        // Hair type selector (left arrow, text, right arrow)
        int hairSelectorY = eyeSliderY + eyeSliderHeight + 15;
        int hairSelectorWidth = sliderWidth;
        int hairButtonHeight = 20;

        // Calculate widths to fit properly
        // Total width = sliderWidth
        // We need: leftArrow + gap + text + gap + rightArrow = sliderWidth
        // Let's use: 30% arrow, 5% gap, 30% text, 5% gap, 30% arrow
        int arrowButtonWidth = (int) (hairSelectorWidth * 0.30);
        int gapWidth = (int) (hairSelectorWidth * 0.05);
        int textAreaWidth = (int) (hairSelectorWidth * 0.30);

        // Left arrow - decrease hair type
        this.addRenderableWidget(
                Button.builder(
                                Component.literal("<"),
                                button -> {
                                    if (currentHairType > MIN_HAIR_TYPE) {
                                        currentHairType--;
                                        GCENetwork.INSTANCE.sendToServer(new SyncHairType(currentHairType));
                                    }
                                }
                        )
                        .pos(sliderX, hairSelectorY)
                        .size(arrowButtonWidth, hairButtonHeight)
                        .build()
        );

        // Right arrow - increase hair type
        int rightArrowX = sliderX + arrowButtonWidth + gapWidth + textAreaWidth + gapWidth;
        this.addRenderableWidget(
                Button.builder(
                                Component.literal(">"),
                                button -> {
                                    if (currentHairType < MAX_HAIR_TYPES - 1) {
                                        currentHairType++;
                                        GCENetwork.INSTANCE.sendToServer(new SyncHairType(currentHairType));
                                        GCENetwork.INSTANCE.sendToServer(new SyncOldHair(currentHairType));
                                    }
                                }
                        )
                        .pos(rightArrowX, hairSelectorY)
                        .size(arrowButtonWidth, hairButtonHeight)
                        .build()
        );

        // Hair color button and color bar
        int hairColorY = hairSelectorY + hairButtonHeight + 10;
        int hairColorBarHeight = 20;

        // Button width = button height (square button)
        int hairColorButtonWidth = hairColorBarHeight;
        // Color bar takes up all remaining space
        int colorBarWidth = sliderWidth - hairColorButtonWidth - 5; // 5px spacing

        hairColorButton = Button.builder(
                        Component.literal("⬛"), // Using a block character as icon
                        button -> {
                            colorWheelOpen = !colorWheelOpen;
                            if (colorWheelOpen && hairColorWheel != null) {
                                this.addRenderableWidget(hairColorWheel);
                            } else if (!colorWheelOpen && hairColorWheel != null) {
                                this.removeWidget(hairColorWheel);
                            }
                        }
                )
                .pos(sliderX, hairColorY)
                .size(hairColorButtonWidth, hairColorBarHeight)
                .build();

        this.addRenderableWidget(hairColorButton);

        // Create color wheel (initially hidden)
        int wheelSize = (int) (sliderWidth * 0.9);
        int wheelX = rightX + (rightWidth - wheelSize - 30) / 2; // Center in right box
        int wheelY = hairColorY + sliderHeight + 10;

        hairColorWheel = new ColorWheelWidget(
                wheelX,
                wheelY,
                wheelSize,
                sliderHandle,
                color -> {
                    currentHairColor = color;
                    GCENetwork.INSTANCE.sendToServer(new SyncHairColor(color));
                }
        );

        hairColorWheel.setColor(currentHairColor);

        // Done button
        int doneButtonWidth = sliderWidth / 2;
        int doneButtonHeight = 20;
        int doneButtonX = sliderX + (sliderWidth - doneButtonWidth) / 2;
        int doneButtonY = rightY + rightHeight - doneButtonHeight - 15;

        this.addRenderableWidget(
                Button.builder(
                                Component.literal("Done"),
                                button -> {
                                    GCENetwork.INSTANCE.sendToServer(new SyncEditorDone());

                                    this.onClose();
                                }
                        )
                        .pos(doneButtonX, doneButtonY)
                        .size(doneButtonWidth, doneButtonHeight)
                        .build()
        );
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;

        // Left: player model
        int leftWidth = (int) (this.width * 0.4);
        int leftHeight = (int) (this.height * 0.7);
        int leftX = (int) (this.width * 0.01);
        int leftY = (int) (this.height * 1.3);
        int scale = Math.min(leftWidth, leftHeight);

        float bodyYaw = player.yBodyRot;
        float bodyYawO = player.yBodyRotO;
        float headYaw = player.yHeadRot;
        float headYawO = player.yHeadRotO;

        player.yBodyRot = 0f;
        player.yBodyRotO = 0f;
        player.yHeadRot = 20f;
        player.yHeadRotO = 20f;

        InventoryScreen.renderEntityInInventory(
                guiGraphics,
                leftX + leftWidth / 2,
                leftY + leftHeight / 2,
                scale,
                new Quaternionf().rotateX((float) Math.PI),
                null,
                player
        );

        player.yBodyRot = bodyYaw;
        player.yBodyRotO = bodyYawO;
        player.yHeadRot = headYaw;
        player.yHeadRotO = headYawO;

        // Right: image box
        int rightWidth = (int) (this.width * 0.3);
        int rightHeight = (int) (this.height * 0.8);
        int rightX = (int) (this.width - (rightWidth * 1.1));
        int rightY = (int) (this.height * 0.15);

        guiGraphics.blit(
                right_bord,
                rightX,
                rightY,
                0,
                0,
                rightWidth,
                rightHeight,
                rightWidth,
                rightHeight
        );

        // Render hair type text
        int buttonWidth = (int) (rightWidth * 0.25);
        int distanceBetweenButtons = (int) (rightWidth * 0.5) - (buttonWidth);
        int sliderWidth = (buttonWidth * 2) + distanceBetweenButtons;
        int sliderX = rightX + (int) (rightWidth * 0.2);
        int buttonX1 = sliderX;
        int buttonY1 = rightY + (int) (this.height * 0.05);
        int sliderY = buttonY1 + 20 + 10;
        int eyeSliderY = sliderY + 20 + 15;
        int hairSelectorY = eyeSliderY + 20 + 15;

        // Hair type text area calculation
        int arrowButtonWidth = (int) (sliderWidth * 0.30);
        int gapWidth = (int) (sliderWidth * 0.05);
        int textAreaWidth = (int) (sliderWidth * 0.30);
        int textX = sliderX + arrowButtonWidth + gapWidth;
        int textY = hairSelectorY + 5; // Centered vertically in 20px button

        String hairText = "Hair: " + currentHairType;
        int textRenderX = textX + (textAreaWidth / 2) - (mc.font.width(hairText) / 2);
        guiGraphics.drawString(mc.font, hairText, textRenderX, textY, 0xFFFFFF);

        // Render hair color bar (next to button)
        int hairColorY = hairSelectorY + 20 + 10;
        int hairColorBarHeight = 20;
        int hairColorButtonWidth = hairColorBarHeight;
        int colorBarWidth = sliderWidth - hairColorButtonWidth - 5;
        int colorBarX = sliderX + hairColorButtonWidth + 5;

        // Draw the color bar filled with current hair color
        guiGraphics.fill(colorBarX, hairColorY, colorBarX + colorBarWidth, hairColorY + hairColorBarHeight, currentHairColor);

        // Draw border around color bar
        guiGraphics.fill(colorBarX - 1, hairColorY - 1, colorBarX + colorBarWidth + 1, hairColorY, 0xFFFFFFFF);
        guiGraphics.fill(colorBarX - 1, hairColorY + hairColorBarHeight, colorBarX + colorBarWidth + 1, hairColorY + hairColorBarHeight + 1, 0xFFFFFFFF);
        guiGraphics.fill(colorBarX - 1, hairColorY - 1, colorBarX, hairColorY + hairColorBarHeight + 1, 0xFFFFFFFF);
        guiGraphics.fill(colorBarX + colorBarWidth, hairColorY - 1, colorBarX + colorBarWidth + 1, hairColorY + hairColorBarHeight + 1, 0xFFFFFFFF);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
}