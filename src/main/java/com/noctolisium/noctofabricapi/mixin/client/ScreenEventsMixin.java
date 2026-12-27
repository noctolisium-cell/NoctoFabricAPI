package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.client.screen.NoctoScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * События экранов BEFORE_INIT, AFTER_INIT и AFTER_RENDER (MC 26.4.1).
 */
@Mixin(Screen.class)
public abstract class ScreenEventsMixin {

    @Shadow
    public int width;

    @Shadow
    public int height;

    @Unique
    private static volatile boolean noctoApi$mouseResolved = false;
    @Unique
    private static volatile Method noctoApi$mouseXMethod = null;
    @Unique
    private static volatile Method noctoApi$mouseYMethod = null;
    @Unique
    private static volatile Field noctoApi$mouseXField = null;
    @Unique
    private static volatile Field noctoApi$mouseYField = null;

    @Inject(method = "init()V", at = @At("HEAD"), require = 0)
    private void noctoApi$beforeInit(CallbackInfo ci) {
        NoctoScreenEvents.BEFORE_INIT.invoker().onInit(Minecraft.getInstance(), (Screen) (Object) this, this.width, this.height);
    }

    @Inject(method = "init()V", at = @At("TAIL"), require = 0)
    private void noctoApi$afterInit(CallbackInfo ci) {
        NoctoScreenEvents.AFTER_INIT.invoker().onInit(Minecraft.getInstance(), (Screen) (Object) this, this.width, this.height);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"), require = 0)
    private void noctoApi$afterRender(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        int mouseX = 0;
        int mouseY = 0;
        float partialTick = 0.0f;
        if (mc != null) {
            if (mc.mouseHandler != null && mc.getWindow() != null) {
                double scale = mc.getWindow().getGuiScale();
                if (scale > 0.0) {
                    mouseX = (int) (noctoApi$readMouseCoord(mc.mouseHandler, true) / scale);
                    mouseY = (int) (noctoApi$readMouseCoord(mc.mouseHandler, false) / scale);
                }
            }
            if (mc.getDeltaTracker() != null) {
                partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            }
        }
        NoctoScreenEvents.AFTER_RENDER.invoker().onRender((Screen) (Object) this, graphics, mouseX, mouseY, partialTick);
    }

    @Unique
    private static double noctoApi$readMouseCoord(MouseHandler handler, boolean x) {
        if (!noctoApi$mouseResolved) {
            noctoApi$resolveMouseAccessors();
        }
        try {
            Method m = x ? noctoApi$mouseXMethod : noctoApi$mouseYMethod;
            if (m != null) {
                Object val = m.invoke(handler);
                if (val instanceof Number n) {
                    return n.doubleValue();
                }
            }
            Field f = x ? noctoApi$mouseXField : noctoApi$mouseYField;
            if (f != null) {
                return f.getDouble(handler);
            }
        } catch (Throwable ignored) {
        }
        return 0.0;
    }

    @Unique
    private static void noctoApi$resolveMouseAccessors() {
        noctoApi$mouseResolved = true;
        Class<?> cls = MouseHandler.class;
        for (String name : new String[]{"xpos", "getXPos", "x"}) {
            try {
                Method m = cls.getMethod(name);
                if (m.getParameterCount() == 0 && (m.getReturnType() == double.class || m.getReturnType() == float.class)) {
                    noctoApi$mouseXMethod = m;
                    break;
                }
            } catch (NoSuchMethodException ignored) {
            }
        }
        for (String name : new String[]{"ypos", "getYPos", "y"}) {
            try {
                Method m = cls.getMethod(name);
                if (m.getParameterCount() == 0 && (m.getReturnType() == double.class || m.getReturnType() == float.class)) {
                    noctoApi$mouseYMethod = m;
                    break;
                }
            } catch (NoSuchMethodException ignored) {
            }
        }
        if (noctoApi$mouseXMethod == null || noctoApi$mouseYMethod == null) {
            for (Field f : cls.getDeclaredFields()) {
                if (f.getType() != double.class) continue;
                String n = f.getName().toLowerCase();
                if (noctoApi$mouseXField == null && (n.equals("xpos") || n.equals("x"))) {
                    f.setAccessible(true);
                    noctoApi$mouseXField = f;
                } else if (noctoApi$mouseYField == null && (n.equals("ypos") || n.equals("y"))) {
                    f.setAccessible(true);
                    noctoApi$mouseYField = f;
                }
            }
        }
    }
}
