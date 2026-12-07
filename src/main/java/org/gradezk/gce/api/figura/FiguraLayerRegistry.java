package org.gradezk.gce.api.figura;

import net.minecraft.client.player.AbstractClientPlayer;
import org.gradezk.gce.AttachmentData.IEditor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Client-side extension point for extra Figura layers that are not hair,
 * defaults or manual overlays.
 *
 * <p>Providers are asked every frame for the layers of the given player, which
 * makes race/species clothes, tails, horns and similar content dynamic: a
 * provider can read {@link IEditor#getTrait(String, String)} and return a
 * different model (or nothing) without GCE knowing what a race is.</p>
 *
 * <p>Models are classpath resources such as
 * {@code assets/mymod/figura/tail/tail_1.bbmodel}. Pass the mod's main class as
 * {@code owner} so the model and its sidecar are read through that mod's
 * class loader. When {@code skinTinted} is true the texture is converted to
 * luminance and multiplied by the current skin colour, the same correction the
 * player skin uses.</p>
 */
public final class FiguraLayerRegistry {

    /**
     * One extra layer.
     *
     * @param id         stable identity used for cache invalidation
     * @param model      classpath path of the {@code .bbmodel}
     * @param owner      class whose loader can see the resource; {@code null} for GCE
     * @param skinTinted true to convert the model texture to luminance and tint
     *                   it with the current skin colour every frame
     * @param order      render order, lower first
     */
    public record LayerSpec(String id, String model, @Nullable Class<?> owner,
                            boolean skinTinted, int order) {

        public LayerSpec {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(model, "model");
        }
    }

    @FunctionalInterface
    public interface Provider {
        /** Layers currently applicable to this player. May return an empty list. */
        List<LayerSpec> layersFor(AbstractClientPlayer player, IEditor editor);
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();

    private FiguraLayerRegistry() {
    }

    public static void register(Provider provider) {
        if (provider != null) {
            PROVIDERS.add(provider);
        }
    }

    /** Aggregated layers from every registered provider, in provider order. */
    public static List<LayerSpec> layersFor(AbstractClientPlayer player, IEditor editor) {
        if (PROVIDERS.isEmpty()) {
            return List.of();
        }
        List<LayerSpec> result = new ArrayList<>();
        for (Provider provider : PROVIDERS) {
            try {
                List<LayerSpec> layers = provider.layersFor(player, editor);
                if (layers != null) {
                    result.addAll(layers);
                }
            } catch (RuntimeException ignored) {
                // A broken content mod must not stop other layers or the player
                // renderer. The provider will be asked again next frame.
            }
        }
        return result;
    }
}
