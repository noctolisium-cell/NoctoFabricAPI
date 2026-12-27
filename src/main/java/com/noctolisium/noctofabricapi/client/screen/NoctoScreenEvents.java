package com.noctolisium.noctofabricapi.client.screen;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * События экранов Minecraft (замена Fabric ScreenEvents).
 */
public final class NoctoScreenEvents {
    private NoctoScreenEvents() {}

    @FunctionalInterface
    public interface InitCallback {
        void onInit(Minecraft client, Screen screen, int width, int height);
    }

    @FunctionalInterface
    public interface RenderCallback {
        void onRender(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick);
    }

    public static final NoctoEvent<InitCallback> BEFORE_INIT = createInit("BEFORE_INIT");
    public static final NoctoEvent<InitCallback> AFTER_INIT = createInit("AFTER_INIT");

    public static final NoctoEvent<RenderCallback> AFTER_RENDER =
            NoctoEventFactory.createArrayBacked(RenderCallback.class, listeners -> (screen, g, mx, my, pt) -> {
                for (RenderCallback l : listeners) {
                    try {
                        l.onRender(screen, g, mx, my, pt);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoScreenEvents] Error in AFTER_RENDER: {}", t.getMessage(), t);
                    }
                }
            });

    private static NoctoEvent<InitCallback> createInit(String name) {
        return NoctoEventFactory.createArrayBacked(InitCallback.class, listeners -> (mc, screen, w, h) -> {
            for (InitCallback l : listeners) {
                try {
                    l.onInit(mc, screen, w, h);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoScreenEvents] Error in {}: {}", name, t.getMessage(), t);
                }
            }
        });
    }
}
