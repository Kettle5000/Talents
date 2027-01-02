package com.seniors.talents.integration;

import com.seniors.talents.Talents;
import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.registry.RegistrySkills;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Refreshes JEI's cached search text for items whose tooltips change when the Scholar skill is turned on or off.
 *
 * Calls {@code IIngredientManager.refreshIngredientsAtRuntime} via reflection so older JEI 15.x builds still load
 * cleanly while newer builds (such as 15.75+) rebuild the tooltip search entries right away.
 */
@JeiPlugin
public final class JeiScholarPlugin implements IModPlugin {
    private static final ResourceLocation UID = new ResourceLocation(Talents.MOD_ID, "jei_scholar");
    private static final ResourceLocation IE_ANCIENT_BOOK = new ResourceLocation("immersiveenchanting", "ancient_book");
    private static final ResourceLocation TEO_ENCHANTED_SCRIPT = new ResourceLocation("teo", "enchanted_script");

    private static IJeiRuntime jeiRuntime;
    private static Boolean lastScholarEnabled;
    private static boolean refreshMethodLookedUp;
    private static Method refreshMethod;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
        lastScholarEnabled = null;
        if (Minecraft.getInstance().player == null || AptitudeCapability.get() == null) return;
        boolean enabled = isScholarEnabled();
        lastScholarEnabled = enabled;
        // Handle the join-world order where capability sync arrived before JEI finished indexing.
        if (enabled) {
            refreshAffectedItems(runtime);
        }
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
        lastScholarEnabled = null;
    }

    static void reset() {
        lastScholarEnabled = null;
    }

    static void refreshIfChanged() {
        IJeiRuntime runtime = jeiRuntime;
        if (runtime == null) return;
        if (Minecraft.getInstance().player == null || AptitudeCapability.get() == null) return;

        boolean enabled = isScholarEnabled();
        if (lastScholarEnabled != null && lastScholarEnabled == enabled) return;
        lastScholarEnabled = enabled;
        refreshAffectedItems(runtime);
    }

    private static boolean isScholarEnabled() {
        return RegistrySkills.SCHOLAR != null && RegistrySkills.SCHOLAR.get().isEnabled();
    }

    private static boolean isScholarAffected(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.isEnchanted() || stack.getItem() instanceof EnchantedBookItem) return true;
        CompoundTag tag = stack.getTag();
        if (tag != null && (tag.contains("Enchantments") || tag.contains("StoredEnchantments"))) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return IE_ANCIENT_BOOK.equals(id) || TEO_ENCHANTED_SCRIPT.equals(id);
    }

    private static void refreshAffectedItems(IJeiRuntime runtime) {
        Method method = getRefreshMethod();
        if (method == null) return;

        IIngredientManager manager = runtime.getIngredientManager();
        Collection<ItemStack> allStacks = manager.getAllIngredients(VanillaTypes.ITEM_STACK);
        List<ItemStack> affected = new ArrayList<>();
        for (ItemStack stack : allStacks) {
            if (isScholarAffected(stack)) {
                affected.add(stack);
            }
        }
        if (affected.isEmpty()) return;

        try {
            method.invoke(manager, VanillaTypes.ITEM_STACK, affected);
        } catch (ReflectiveOperationException e) {
            Talents.getLOGGER().warn("Failed to refresh JEI entries after Scholar state change", e);
        }
    }

    private static Method getRefreshMethod() {
        if (!refreshMethodLookedUp) {
            refreshMethodLookedUp = true;
            try {
                refreshMethod = IIngredientManager.class.getMethod(
                        "refreshIngredientsAtRuntime", IIngredientType.class, Collection.class);
            } catch (NoSuchMethodException e) {
                Talents.getLOGGER().debug(
                        "Installed JEI lacks refreshIngredientsAtRuntime; skipping Scholar search refresh");
            }
        }
        return refreshMethod;
    }
}
