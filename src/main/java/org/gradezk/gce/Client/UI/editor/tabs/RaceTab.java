package org.gradezk.gce.Client.UI.editor.tabs;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.UI.editor.EditorTextures;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.gradezk.gce.api.editor.EditorTab;
import org.gradezk.gce.api.editor.EditorTabContext;
import org.gradezk.gce.gcemod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Race / lineage selection for the character sheet. */
public final class RaceTab implements EditorTab {

    public record RaceOption(String id, String label, String blurb) {
    }

    /** Add or reorder races here; ids are stored in the editor data. */
    public static final List<RaceOption> RACES = List.of(
            new RaceOption("human", "HUMAN", "Adaptable mortals, welcome in every polis."),
            new RaceOption("nymph", "NYMPH", "Bound to groves, springs and wild places."),
            new RaceOption("satyr", "SATYR", "Quick-footed revellers of the forest."),
            new RaceOption("centaur", "CENTAUR", "Horse-bodied archers of the plains."),
            new RaceOption("cyclops", "CYCLOPS", "Towering smiths with a single eye.")
    );

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "race");

    private final List<Button> raceButtons = new ArrayList<>();
    private Label blurbLabel;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Component title() {
        return Component.literal("RACE");
    }

    @Override
    public ResourceLocation icon() {
        return EditorTextures.ICON_RACE;
    }

    @Override
    public int order() {
        return 5;
    }

    @Override
    public UIElement buildOptions(EditorTabContext ctx) {
        raceButtons.clear();

        var root = EditorWidgets.optionsRoot();

        var section = EditorWidgets.section("RACE / LINEAGE");
        var grid = EditorWidgets.wrapGrid(4.0F);
        for (RaceOption race : RACES) {
            var button = EditorWidgets.flatButton(race.label());
            button.layout(layout -> {
                layout.width(EditorWidgets.s(76.0F));
                layout.height(EditorWidgets.s(44.0F));
            });
            button.setOnClick(event -> select(ctx, race.id()));
            raceButtons.add(button);
            grid.addChild(button);
        }
        blurbLabel = EditorWidgets.wrappedLabel("", EditorWidgets.TEXT_DIM, 6.0F);
        section.addChildren(grid, blurbLabel);
        root.addChild(section);

        refresh(ctx.data());
        return root;
    }

    private void select(EditorTabContext ctx, String raceId) {
        ctx.apply(ctx.data().withRace(raceId));
        refresh(ctx.data());
    }

    @Override
    public List<Component> summary(IEditor data) {
        return List.of(Component.literal("Race: " + label(data.getRace())));
    }

    @Override
    public Component description() {
        return Component.literal("Choose the bloodline your character was born into.");
    }

    @Override
    public void refresh(IEditor data) {
        for (int i = 0; i < raceButtons.size() && i < RACES.size(); i++) {
            EditorWidgets.setSelected(raceButtons.get(i),
                    RACES.get(i).id().equalsIgnoreCase(data.getRace()));
        }
        if (blurbLabel != null) {
            blurbLabel.setText(Component.literal(blurb(data.getRace())));
        }
    }

    private static RaceOption find(String raceId) {
        for (RaceOption race : RACES) {
            if (race.id().equalsIgnoreCase(raceId)) {
                return race;
            }
        }
        return null;
    }

    private static String blurb(String raceId) {
        RaceOption race = find(raceId);
        return race != null ? race.blurb() : "";
    }

    private static String label(String raceId) {
        RaceOption race = find(raceId);
        return race != null ? race.label() : raceId.toUpperCase(Locale.ROOT);
    }
}
