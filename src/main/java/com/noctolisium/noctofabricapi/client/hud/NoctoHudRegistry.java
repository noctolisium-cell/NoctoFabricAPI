package com.noctolisium.noctofabricapi.client.hud;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Реестр HUD-слоёв NoctoFabricAPI для Minecraft 26.4.1 (полная замена Fabric HudElementRegistry).
 */
public final class NoctoHudRegistry {
    @FunctionalInterface
    public interface HudLayer {
        void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker);
    }

    private record Entry(Identifier id, HudLayer layer) {}

    private static final List<Entry> LAYERS = new ArrayList<>();
    private static volatile Entry[] SNAPSHOT = new Entry[0];

    private NoctoHudRegistry() {}

    public static synchronized void addLast(Identifier id, HudLayer layer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        LAYERS.removeIf(e -> e.id().equals(id));
        LAYERS.add(new Entry(id, layer));
        rebuild();
    }

    public static synchronized void addLast(Identifier id, Consumer<GuiGraphicsExtractor> simpleRenderer) {
        Objects.requireNonNull(simpleRenderer, "simpleRenderer");
        addLast(id, (g, delta) -> simpleRenderer.accept(g));
    }

    public static synchronized void addFirst(Identifier id, HudLayer layer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        LAYERS.removeIf(e -> e.id().equals(id));
        LAYERS.add(0, new Entry(id, layer));
        rebuild();
    }

    public static synchronized void addBefore(Identifier anchorId, Identifier id, HudLayer layer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        LAYERS.removeIf(e -> e.id().equals(id));
        int idx = indexOf(anchorId);
        if (idx >= 0) {
            LAYERS.add(idx, new Entry(id, layer));
        } else {
            LAYERS.add(new Entry(id, layer));
        }
        rebuild();
    }

    public static synchronized void addAfter(Identifier anchorId, Identifier id, HudLayer layer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        LAYERS.removeIf(e -> e.id().equals(id));
        int idx = indexOf(anchorId);
        if (idx >= 0) {
            LAYERS.add(idx + 1, new Entry(id, layer));
        } else {
            LAYERS.add(new Entry(id, layer));
        }
        rebuild();
    }

    public static synchronized void remove(Identifier id) {
        if (id == null) return;
        if (LAYERS.removeIf(e -> e.id().equals(id))) {
            rebuild();
        }
    }

    public static void renderAll(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Entry[] current = SNAPSHOT;
        for (Entry e : current) {
            try {
                e.layer().render(graphics, deltaTracker);
            } catch (Throwable t) {
                NoctoFabricApiMod.LOGGER.error("[NoctoHudRegistry] Error rendering HUD layer {}: {}", e.id(), t.getMessage(), t);
            }
        }
    }

    private static int indexOf(Identifier id) {
        if (id == null) return -1;
        for (int i = 0; i < LAYERS.size(); i++) {
            if (LAYERS.get(i).id().equals(id)) return i;
        }
        return -1;
    }

    private static void rebuild() {
        SNAPSHOT = LAYERS.toArray(new Entry[0]);
    }
}
