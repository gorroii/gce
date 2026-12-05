package org.gradezk.gce.Client.Screen;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextArea;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.Client.UI.EditorUI;
import org.gradezk.gce.Network.Packets.UpdateEditorPacket;
import org.gradezk.gce.Utils.SkinUtils;
import org.lwjgl.glfw.GLFW;

/**
 * Full-screen character editor. The UI itself is built entirely from LDLib2
 * elements ({@link EditorUI}); this screen only owns the editing state,
 * commit/cancel semantics and the keyboard shortcuts that belong to the
 * preview rather than to a UI control.
 */
public class EditorScreen extends Screen implements EditorUI.Host {

    private IEditor workingData;
    private final IEditor originalData;
    private final boolean creationMode;
    private boolean finished;
    private ModularUI modularUI;
    private EditorUI editorUI;

    public EditorScreen() {
        this(false);
    }

    public EditorScreen(boolean creationMode) {
        super(Component.literal(creationMode ? "Character Creation" : "Character Editor"));
        this.creationMode = creationMode;

        var player = Minecraft.getInstance().player;
        this.originalData = player != null
                ? player.getData(ClothesDataComponents.PLAYER_EDITOR.get())
                : IEditor.DEFAULT;
        this.workingData = this.originalData;
    }

    @Override
    protected void init() {
        this.editorUI = new EditorUI(this);
        this.modularUI = ModularUI.of(UI.of(
                editorUI.buildRoot(),
                StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.GDP)));
        this.modularUI.setScreenAndInit(this);
        this.addRenderableWidget(this.modularUI.getWidget());
        this.setFocused(this.modularUI.getWidget());
        EditorLock.open();
        SkinUtils.invalidateEditorPreviewSkin();

        var player = Minecraft.getInstance().player;
        if (player != null) {
            SkinUtils.invalidateCache(player.getUUID());
        }
    }

    // =================================================================
    // EditorUI.Host
    // =================================================================

    @Override
    public IEditor data() {
        return workingData;
    }

    @Override
    public boolean isCreation() {
        return creationMode;
    }

    @Override
    public void update(IEditor data) {
        applyChange(data);
        if (editorUI != null) {
            editorUI.onDataChanged();
        }
    }

    @Override
    public void done() {
        onFinish();
    }

    @Override
    public void cancel() {
        if (creationMode) {
            return;
        }
        onClose();
    }

    // =================================================================
    // STATE
    // =================================================================

    private void applyChange(IEditor newData) {
        this.workingData = newData;
        SkinUtils.invalidateEditorPreviewSkin();

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), newData);
            SkinUtils.invalidateCache(player.getUUID());
        }
    }

    private void onFinish() {
        finished = true;
        EditorLock.close();
        SkinUtils.invalidateTattooPreviews();

        IEditor finalData = workingData.withDone(true);

        PacketDistributor.sendToServer(new UpdateEditorPacket(finalData));

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), finalData);
            SkinUtils.invalidateCache(player.getUUID());
        }

        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void onClose() {
        if (creationMode && !finished) {
            // Creation cannot be cancelled: the player is not in the world yet.
            return;
        }
        EditorLock.close();
        SkinUtils.invalidateTattooPreviews();
        if (!finished) {
            var player = Minecraft.getInstance().player;
            if (player != null) {
                player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), originalData);
                SkinUtils.invalidateCache(player.getUUID());
            }
        }
        super.onClose();
    }

    @Override
    public void removed() {
        EditorLock.close();
        SkinUtils.invalidateTattooPreviews();
        var player = Minecraft.getInstance().player;
        if (player != null) {
            SkinUtils.invalidateCache(player.getUUID());
            player.setNoGravity(false);
            player.setDeltaMovement(0.0, 0.0, 0.0);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !creationMode;
    }

    // =================================================================
    // RENDER / INPUT
    // =================================================================

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xA0000000);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editorUI != null && !isTyping()) {
            if (keyCode == GLFW.GLFW_KEY_A) {
                editorUI.rotatePreview(-15.0F);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_D) {
                editorUI.rotatePreview(15.0F);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_R) {
                editorUI.resetPreviewRotation();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean isTyping() {
        if (modularUI == null) {
            return false;
        }
        var focused = modularUI.getFocusedElement();
        return focused instanceof TextField || focused instanceof TextArea;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
