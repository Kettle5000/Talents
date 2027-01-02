package com.seniors.talents.integration;

import net.minecraftforge.fml.ModList;

/**
 * Safe entry points for the optional JEI integration. Never touches JEI classes unless JEI is loaded.
 */
public final class JeiScholarHook {
    private static Boolean jeiLoaded;

    private JeiScholarHook() {}

    private static boolean isJeiLoaded() {
        if (jeiLoaded == null) {
            jeiLoaded = ModList.get().isLoaded("jei");
        }
        return jeiLoaded;
    }

    /** Re-checks the Scholar skill state and refreshes affected JEI search entries if it changed. */
    public static void onStateMaybeChanged() {
        if (isJeiLoaded()) {
            JeiScholarPlugin.refreshIfChanged();
        }
    }

    /** Clears the remembered Scholar state on disconnect so the next world sync refreshes cleanly. */
    public static void reset() {
        if (isJeiLoaded()) {
            JeiScholarPlugin.reset();
        }
    }
}
