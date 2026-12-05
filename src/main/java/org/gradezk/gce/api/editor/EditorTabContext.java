package org.gradezk.gce.api.editor;

import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.UI.PlayerPreviewElement;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Everything a tab needs to read and mutate the current character sheet.
 * Mutable state always goes through {@link #apply(IEditor)} so the screen can
 * keep the live preview and the client-side data in sync.
 */
public final class EditorTabContext {

    private final Supplier<IEditor> dataSupplier;
    private final Consumer<IEditor> updateConsumer;
    @Nullable
    private final PlayerPreviewElement preview;

    public EditorTabContext(Supplier<IEditor> dataSupplier,
                            Consumer<IEditor> updateConsumer,
                            @Nullable PlayerPreviewElement preview) {
        this.dataSupplier = dataSupplier;
        this.updateConsumer = updateConsumer;
        this.preview = preview;
    }

    public IEditor data() {
        return dataSupplier.get();
    }

    public void apply(IEditor next) {
        updateConsumer.accept(next);
    }

    /** Preview element, for tabs that render model thumbnails. */
    @Nullable
    public PlayerPreviewElement preview() {
        return preview;
    }
}
