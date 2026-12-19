package com.seniors.talents.handler;

import com.kettle.pml.core.DamageControl;
import com.kettle.pml.util.AdvancedDamageSource;
import com.seniors.talents.client.core.Aptitudes;
import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.network.packet.client.SyncAptitudeCapabilityCP;
import com.seniors.talents.network.packet.common.AptitudeLevelUpSP;
import com.seniors.talents.registry.RegistryAptitudes;
import com.seniors.talents.registry.aptitude.Aptitude;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.food.FoodProperties;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.util.ArrayList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.brewing.PlayerBrewedPotionEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Learn by doing: when learnByDoing is on, aptitudes level up from what the player does. Levels up to
 * learnByDoingMaxBoughtLevel can still be bought with XP as well ({@link #canBuyLevel}); above it, doing is the only way. Every source is measured in vanilla XP points (anything that drops XP in vanilla feeds the matching
 * aptitude with that much, times the rate in talents.learn-by-doing.json5), and a level needs as many points as
 * buying it with XP would cost ({@link AptitudeLevelUpSP#requiredPoints}), so the pace matches the old one.
 * <ul>
 *   <li>kills: the XP the mob actually drops (after Simple Difficulty blights, Champions...), split between
 *       attack, defense and agility depending on melee or ranged; Infernal Mobs elites add a bonus</li>
 *   <li>damage stopped by armor or blocked with a shield -> defense (damage taken to health too, if configured);
 *       magic damage dealt -> magic</li>
 *   <li>block XP (ores) and stone -> mining, logs -> gathering, grown crops -> farming, placing -> building</li>
 *   <li>fishing -> gathering, breeding -> farming, smelting -> farming/mining/building by what came out</li>
 *   <li>XP spent on enchanting, anvils and Golden Osmosis, brewing, and casting Wizardry spells from a wand
 *       ({@link com.seniors.talents.integration.WizardryLearnByDoing}) -> magic; sprinting and jumping -> agility</li>
 *   <li>crafting and workstations (anvil, smithing table, ... see {@link StationXp}) -> building</li>
 * </ul>
 * Late-game sources, most scaled by the Talents lock level of what's involved ({@link #lockLevel}):
 * <ul>
 *   <li>ores by their lock level squared -> mining; crafted or smithed gear by the lock levels it gains -> building</li>
 *   <li>listed items used up by a right-click (chest/crate upgrades, socketed gems; {@link #onRightClickItem}) ->
 *       their aptitude; meals from a cooking pot or crafted, by how filling they are -> farming</li>
 *   <li>dragons reaching a new stage and Lycanites pets reaching a new level ({@link LearnByDoingGrowth}) -> farming</li>
 *   <li>loot chests the first time they're opened, by stacks, their lock levels and the chest's tier
 *       ({@link LearnByDoingLoot}) -> gathering; fishing by junk/fish/treasure -> gathering</li>
 *   <li>taming by the animal's max health ({@link LearnByDoingTaming}) and breeding by the parent's -> farming</li>
 *   <li>projectile hits by health taken off and distance, and elytra or survival flight per block -> agility</li>
 *   <li>Wizardry spell discovery, arcane tomes and wand upgrades, and Tarnished Relics identification -> magic</li>
 * </ul>
 * Every handler runs at LOWEST priority, so other mods' changes to the event (and cancels) come first.
 */
public final class HandlerLearnByDoing {

    public static final String ATTACK = "attack", DEFENSE = "defense", AGILITY = "agility", MINING = "mining",
            BUILDING = "building", GATHERING = "gathering", FARMING = "farming", MAGIC = "magic";

    // persistent-data key on a killed mob: true when the killing blow was a projectile
    private static final String RANGED_KILL = "talents_ranged_kill";
    private static final TagKey<Block> FORGE_STONE = BlockTags.create(new ResourceLocation("forge", "stone"));
    private static final TagKey<Block> FORGE_ORES = BlockTags.create(new ResourceLocation("forge", "ores"));
    private static final TagKey<Block> FORGE_NETHERRACK = BlockTags.create(new ResourceLocation("forge", "netherrack"));
    // smelting outputs that count as mining (anything else that isn't food counts as building)
    private static final TagKey<Item> FORGE_INGOTS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "ingots"));
    private static final TagKey<Item> FORGE_GEMS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "gems"));
    private static final TagKey<Item> FORGE_NUGGETS = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "nuggets"));

    // set while Talents itself spends XP (passives, Golden Osmosis), so that spend doesn't count as magic XP
    private static boolean spendingOnTalents;
    // players whose aptitude XP changed since the last sync (synced together every SYNC_TICKS)
    private static final Set<UUID> DIRTY = new HashSet<>();
    private static final int SYNC_TICKS = 10;
    // player -> position last tick, for measuring sprint distance
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();

    private HandlerLearnByDoing() {}

    /** Learn by doing is on (synced to clients, so the screen can use this too). */
    public static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().learnByDoing;
    }

    /**
     * Whether an aptitude at this level can still be bought up one level with XP: always with learn by doing off,
     * otherwise only while the level being bought is at most learnByDoingMaxBoughtLevel. Used by the level-up
     * packet (server) and the screen (client), so both agree.
     */
    public static boolean canBuyLevel(int currentLevel) {
        return !enabled() || currentLevel + 1 <= HandlerCommonConfig.HANDLER.instance().learnByDoingMaxBoughtLevel;
    }

    /**
     * Same as {@link #canBuyLevel(int)}, but creative players can always buy (for testing): they already level for
     * free, and learn by doing gives them nothing, so without this they'd be stuck at learnByDoingMaxBoughtLevel.
     */
    public static boolean canBuyLevel(Player player, int currentLevel) {
        return player.isCreative() || canBuyLevel(currentLevel);
    }

    /**
     * Points of learn-by-doing XP an aptitude at this level needs for the next one. While the level can still be
     * bought, that's the buy cost times learnByDoingBuyableCostMultiplier: the XP orbs from the same actions can buy
     * it too, so those levels came about twice as fast as the ones above. Used by give() and the screen.
     */
    public static int doingPoints(int currentLevel) {
        int points = AptitudeLevelUpSP.requiredPoints(currentLevel);
        if (!canBuyLevel(currentLevel)) return points;
        return Math.round(points * Math.max(1.0F, HandlerCommonConfig.HANDLER.instance().learnByDoingBuyableCostMultiplier));
    }

    private static HandlerLearnByDoingConfig rates() {
        return HandlerLearnByDoingConfig.HANDLER.instance();
    }

    // ---------------------------------------------------------------- item locks as a late-game scale

    /**
     * An item's lock level: the highest aptitude level any of its locks in talents.lockItems.json5 needs (0 if it has
     * none). The pack locks almost every late-game item and block (iron ore at mining 4, dragonbone gear at 24), so this
     * makes late-game mining, crafting and loot worth more without a separate list to keep up to date.
     */
    public static int lockLevel(Item item) {
        List<Aptitudes> locks = HandlerAptitude.getValue(item);
        // a lock above the highest aptitude level (the pack's Magic 69420) means nobody can use the item at all, not
        // that it's late-game, so it counts as no lock: otherwise one such item (a vanilla fishing rod in a battle
        // tower chest) was worth tens of thousands of points and maxed an aptitude at once
        int max = HandlerCommonConfig.HANDLER.instance().aptitudeMaxLevel;
        int level = 0;
        if (locks != null) for (Aptitudes lock : locks)
            if (lock.getAptitudeLvl() <= max) level = Math.max(level, lock.getAptitudeLvl());
        return level;
    }

    public static int lockLevel(ItemStack stack) {
        return stack.isEmpty() ? 0 : lockLevel(stack.getItem());
    }

    /**
     * Lock XP for making {@code output}: craftLockBuilding per lock level it has above the highest-locked ingredient.
     * Only unstackable outputs (gear) count, and only the levels gained, so dyeing a shulker box, repairing or
     * renaming gives nothing while a diamond -> netherite upgrade gives the 8 levels it adds.
     */
    public static double lockBonus(ItemStack output, int inputLock) {
        if (output.isEmpty() || output.isStackable()) return 0;
        return Math.max(0, lockLevel(output) - inputLock) * rates().craftLockBuilding;
    }

    // ---------------------------------------------------------------- debug log (/talents_lbd debug)

    // players who asked to see every learn-by-doing gain in chat
    private static final Set<UUID> DEBUG = new HashSet<>();

    /** Turns the per-gain chat log on or off for a player; returns the new state. */
    public static boolean toggleDebug(ServerPlayer player) {
        if (DEBUG.remove(player.getUUID())) return false;
        DEBUG.add(player.getUUID());
        return true;
    }

    // ---------------------------------------------------------------- giving XP and levelling up

    /**
     * Gives {@code vanillaXp} vanilla XP points' worth of XP (times the config scale) toward an aptitude, levelling
     * it up as many times as the XP covers. Stops at the max aptitude level, and holds the XP at the next level's
     * cost while the player is at the global level limit (so it levels as soon as the limit is raised).
     */
    public static void give(ServerPlayer player, String aptitudeName, double vanillaXp) {
        if (!enabled() || vanillaXp <= 0 || player instanceof FakePlayer || player.isSpectator()) return;
        // debug log: every gain worth showing (sprint/jump/flight ticks are too small and would flood the chat)
        if (DEBUG.contains(player.getUUID()) && vanillaXp * rates().scale >= 0.1)
            player.sendSystemMessage(Component.literal(String.format("[LBD] +%.2f %s", vanillaXp * rates().scale, aptitudeName))
                    .withStyle(ChatFormatting.GRAY));
        if (player.isCreative()) return;   // creative gains nothing (the debug line above still shows what it would)
        Aptitude aptitude = RegistryAptitudes.getAptitude(aptitudeName);
        AptitudeCapability capability = AptitudeCapability.get(player);
        if (aptitude == null || capability == null) return;

        HandlerCommonConfig common = HandlerCommonConfig.HANDLER.instance();
        int level = capability.getAptitudeLevel(aptitude);
        if (level >= common.aptitudeMaxLevel) return;
        // where this XP came from (the calling handler), for the popups and /talents_lbd stats
        double gain = vanillaXp * rates().scale;
        LearnByDoingFeedback.gained(player, aptitudeName, LearnByDoingFeedback.source(), gain);

        double xp = capability.getAptitudeXp(aptitude) + gain;
        boolean leveled = false;
        while (level < common.aptitudeMaxLevel) {
            int needed = doingPoints(level);
            if (xp < needed) break;
            if (capability.getGlobalLevel() >= common.playersMaxGlobalLevel) {
                xp = needed;                 // can't level now: keep exactly enough for when the limit goes up
                break;
            }
            xp -= needed;
            level++;
            capability.setAptitudeLevel(aptitude, level);
            leveled = true;
            player.displayClientMessage(Component.translatable("message.talents.aptitude.level_up",
                    Component.translatable(aptitude.getKey()).withStyle(ChatFormatting.GOLD), level).withStyle(ChatFormatting.GREEN), false);
        }
        capability.setAptitudeXp(aptitude, level >= common.aptitudeMaxLevel ? 0 : xp);

        if (leveled) {
            // a level changes which skills and passives are available, so sync right away
            SyncAptitudeCapabilityCP.send(player);
            DIRTY.remove(player.getUUID());
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
        } else {
            DIRTY.add(player.getUUID());     // plain progress only needs to reach the screen eventually
        }
    }

    /** Sends the aptitude XP of players who gained some, every SYNC_TICKS instead of on every jump or block. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || DIRTY.isEmpty()) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % SYNC_TICKS != 0) return;
        for (UUID id : DIRTY) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            // A dead player stays in the player list until they respawn, but once removed (20 ticks after
            // dying) Forge has invalidated their capabilities. Skip them: the respawn sync sends everything.
            if (player != null && !player.isRemoved()) SyncAptitudeCapabilityCP.send(player);
        }
        DIRTY.clear();
    }

    // ---------------------------------------------------------------- kills

    /** Remembers whether the killing blow was ranged; the XP drop event that follows doesn't know the damage source. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!enabled() || !(event.getSource().getEntity() instanceof ServerPlayer)) return;
        event.getEntity().getPersistentData().putBoolean(RANGED_KILL, event.getSource().is(DamageTypeTags.IS_PROJECTILE));
    }

    /**
     * The mob's final XP drop feeds attack/defense/agility, plus gathering (more for a melee kill with an axe, knife or
     * shears). Simple Difficulty blights and Champions change the drop through this same event at normal priority, so
     * it's already in the amount here. Infernal Mobs instead spawns its own extra orbs, so that is added on top.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onXpDrop(LivingExperienceDropEvent event) {
        if (!enabled() || !(event.getAttackingPlayer() instanceof ServerPlayer player)) return;
        LivingEntity mob = event.getEntity();
        if (mob instanceof Player) return;                          // no aptitude XP for killing players
        HandlerLearnByDoingConfig rates = rates();
        double xp = event.getDroppedExperience();
        if (isInfernal(mob)) xp += rates.infernalBonusXp;
        xp *= playerDamageFactor(mob);
        if (mob.getPersistentData().getBoolean(RANGED_KILL)) {
            give(player, AGILITY, xp * rates.rangedKillAgility);
            give(player, ATTACK, xp * rates.rangedKillAttack);
            give(player, DEFENSE, xp * rates.rangedKillDefense);
            give(player, GATHERING, xp * rates.killGathering);    // hunting: the base share (no tool did the work)
        } else {
            give(player, ATTACK, xp * rates.meleeKillAttack);
            give(player, DEFENSE, xp * rates.meleeKillDefense);
            // hunting: the base share, or more when the killing blow came from a gathering tool (axe, knife, shears)
            give(player, GATHERING, xp * rates.killGatheringShare(player.getMainHandItem()));
        }
    }

    /**
     * Kill XP share for how much of the mob players hurt themselves: 1 once they took killPlayerDamageShare of its max
     * health, scaling down to 0 below that. A farm that drops mobs to 1 health for a player to finish pays ~nothing.
     */
    private static double playerDamageFactor(LivingEntity mob) {
        double share = rates().killPlayerDamageShare;
        if (share <= 0) return 1;
        return Math.min(1, mob.getPersistentData().getDouble(PLAYER_DAMAGE) / (mob.getMaxHealth() * share));
    }

    // Infernal Mobs' "is this an elite" check, looked up once by reflection (null when Infernal Mobs isn't installed)
    private static Method infernalCheck;
    private static boolean infernalLooked;

    private static boolean isInfernal(LivingEntity mob) {
        if (!infernalLooked) {
            infernalLooked = true;
            try {
                infernalCheck = Class.forName("atomicstryker.infernalmobs.common.InfernalMobsCore")
                        .getMethod("getIsRareEntityOnline", LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                infernalCheck = null;
            }
        }
        if (infernalCheck == null) return false;
        try {
            return (Boolean) infernalCheck.invoke(null, mob);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- damage

    /** Final damage (after armor) taken from a mob or player -> defense; magic damage dealt by a player -> magic. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (!enabled()) return;
        float amount = Math.min(event.getAmount(), event.getEntity().getHealth());   // overkill doesn't count
        Entity source = event.getSource().getEntity();
        if (event.getEntity() instanceof ServerPlayer player && source != null && source != player)
            give(player, DEFENSE, amount * rates().damageTakenDefense);
        if (event.getEntity() instanceof ServerPlayer player)
            armorBlocked(player, event.getSource());   // armor and enchantments have been applied by now
        if (source instanceof ServerPlayer attacker && event.getEntity() != attacker
                && event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO))   // vanilla's list of magic damage types
            give(attacker, MAGIC, amount * rates().magicDamageMagic);
        else if (source instanceof ServerPlayer attacker && event.getSource().getDirectEntity() instanceof Projectile)
            rangedHit(attacker, event.getEntity(), amount);
        else if (source instanceof ServerPlayer attacker && event.getSource().getDirectEntity() == attacker)
            meleeHit(attacker, event.getEntity(), amount);
        if (source instanceof ServerPlayer attacker) active(attacker);   // fighting isn't AFK
        // health players (or their pets) took off a mob, for scaling its kill XP (killPlayerDamageShare)
        Entity owner = source instanceof OwnableEntity pet ? pet.getOwner() : source;
        if (owner instanceof ServerPlayer && !(event.getEntity() instanceof Player)) {
            CompoundTag data = event.getEntity().getPersistentData();
            data.putDouble(PLAYER_DAMAGE, data.getDouble(PLAYER_DAMAGE) + amount);
        }
    }

    // persistent-data key on a mob: health players (or their pets) took off it
    private static final String PLAYER_DAMAGE = "talents_player_damage";

    // persistent-data keys on a mob: health worth of ranged / melee hits already counted on it (for the target caps)
    private static final String RANGED_HIT_TOTAL = "talents_ranged_hit_total", MELEE_HIT_TOTAL = "talents_melee_hit_total";

    /**
     * A projectile the player shot hurt a mob -> agility, per point of health it took off (the caller already capped
     * it at the mob's health), times a distance bonus. Arrows, bolts, thrown weapons, gun bullets and blunderbuss
     * pellets all count; spells are magic damage and go to magic instead.
     */
    private static void rangedHit(ServerPlayer player, LivingEntity target, float health) {
        HandlerLearnByDoingConfig rates = rates();
        double counts = hitCounts(player, target, health, RANGED_HIT_TOTAL, rates.rangedHitTargetCap);
        if (counts <= 0) return;
        // distance bonus: 1x up to rangedBonusFrom blocks, rising to rangedBonusMax at rangedBonusTo
        double span = Math.max(1e-3, rates.rangedBonusTo - rates.rangedBonusFrom);
        double t = Math.max(0, Math.min(1, (player.distanceTo(target) - rates.rangedBonusFrom) / span));
        give(player, AGILITY, counts * rates.rangedHitAgility * (1 + t * (rates.rangedBonusMax - 1)));
    }

    /**
     * The player hit a mob in melee -> attack, per point of health taken off. Kill XP only reaches the killing blow, so
     * without this the rest of a group fighting a boss earned nothing for their damage.
     */
    private static void meleeHit(ServerPlayer player, LivingEntity target, float health) {
        double counts = hitCounts(player, target, health, MELEE_HIT_TOTAL, rates().meleeHitTargetCap);
        if (counts > 0) give(player, ATTACK, counts * rates().meleeHitAttack);
    }

    /**
     * How much of a hit's health counts, after the guards both hit sources share: players, pets (anyone's), armor
     * stands, mobs with no AI and small passive animals (they can be bred or hatched endlessly) give nothing, and each
     * mob counts up to {@code cap} x its max health in total under {@code key}, so one that heals can't be farmed.
     */
    private static double hitCounts(ServerPlayer player, LivingEntity target, float health, String key, double cap) {
        if (health <= 0 || target == player || target instanceof Player || !(target instanceof Mob mob) || mob.isNoAi()) return 0;
        if (target instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return 0;
        if (!(target instanceof Enemy) && target.getType().getCategory().isFriendly()
                && target.getMaxHealth() < rates().rangedHitPassiveMinHealth) return 0;
        CompoundTag data = target.getPersistentData();
        double counted = data.getDouble(key);
        double counts = Math.min(health, target.getMaxHealth() * cap - counted);
        if (counts <= 0) return 0;
        data.putDouble(key, counted + counts);
        return counts;
    }

    /**
     * Damage stopped by armor and its enchantments -> defense. PML records both on the hit's damage source
     * ({@link DamageControl#getArmorReduction}, {@link DamageControl#getEnchantmentReduction}) wherever they're applied:
     * in vanilla's armor and magic-absorb steps, and in First Aid's per-body-part armor and enchantment steps (PML
     * replaces First Aid's ArmorUtils). Called from {@link #onDamage}: LivingDamageEvent fires after both steps, and
     * with First Aid it fires once per damaged body part, right after that part's armor, so every part counts once.
     * Only hits from a mob or player count; hits that ignore armor (bypasses_armor: fall, starving, Parasites...)
     * give nothing.
     */
    private static void armorBlocked(ServerPlayer player, DamageSource damage) {
        Entity source = damage.getEntity();
        if (source == null || source == player || damage.is(DamageTypeTags.BYPASSES_ARMOR)) return;
        DamageControl control = ((AdvancedDamageSource) damage).getDamageControl();
        float stopped = control.getArmorReduction() + control.getEnchantmentReduction();
        if (stopped > 0) give(player, DEFENSE, stopped * rates().armorBlockDefense);
    }

    /** Damage stopped by a shield -> defense. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player)
            give(player, DEFENSE, event.getBlockedDamage() * rates().shieldBlockDefense);
    }

    // ---------------------------------------------------------------- blocks

    /**
     * Block XP (ores, spawners; 0 with silk touch like vanilla) and stone -> mining, logs -> gathering, fully grown
     * crops -> farming. XP a crop drops goes to farming instead of mining.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!enabled() || !(event.getPlayer() instanceof ServerPlayer player)) return;
        HandlerLearnByDoingConfig rates = rates();
        BlockState state = event.getState();
        boolean grownCrop = isGrownCrop(state);
        // a block a player placed pays nothing when broken (else place + break is endless XP); crops still count
        if (event.getLevel() instanceof Level level && LearnByDoingPlaced.broken(level, event.getPos())
                && !grownCrop && !state.is(BlockTags.CROPS)) return;
        give(player, grownCrop ? FARMING : MINING, event.getExpToDrop() * rates.blockXp);
        if (state.is(FORGE_STONE) || state.is(FORGE_ORES) || state.is(FORGE_NETHERRACK)
                || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER))
            give(player, MINING, rates.stoneMining);
        else if (state.is(BlockTags.LOGS))
            give(player, GATHERING, rates.logGathering);
        else if (grownCrop)
            give(player, FARMING, rates.cropFarming);
        if (state.is(FORGE_ORES)) give(player, MINING, oreLockXp(player, event, state));
    }

    /**
     * Mining XP for an ore's lock level: oreLockMining x lock ^ oreLockPower (squared by default, so a diamond ore at lock
     * 8 is worth 4x an iron ore at lock 4). Nothing with silk touch, or when the ore drops itself: either way it could
     * be placed back and mined again for the same XP.
     */
    private static double oreLockXp(ServerPlayer player, BlockEvent.BreakEvent event, BlockState state) {
        int lock = lockLevel(state.getBlock().asItem());
        if (lock <= 0 || !(event.getLevel() instanceof ServerLevel level)) return 0;
        ItemStack tool = player.getMainHandItem();
        if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) return 0;
        Item self = state.getBlock().asItem();
        for (ItemStack drop : Block.getDrops(state, level, event.getPos(), level.getBlockEntity(event.getPos()), player, tool))
            if (drop.is(self)) return 0;
        return Math.pow(lock, rates().oreLockPower) * rates().oreLockMining;
    }

    /** A crop at its last growth stage: vanilla-style crops, or anything in minecraft:crops with a maxed "age". */
    private static boolean isGrownCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (!state.is(BlockTags.CROPS)) return false;
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && property.getName().equals("age"))
                return state.getValue(age) == age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
        }
        return false;
    }

    /**
     * Placing a block -> building. The block is remembered as player-placed; putting one back where a placed block was
     * just broken pays nothing (see {@link LearnByDoingPlaced}).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!enabled() || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof Level level)) return;
        if (LearnByDoingPlaced.placed(level, event.getPos()))
            give(player, BUILDING, rates().placeBuilding);
    }

    // ---------------------------------------------------------------- fishing, breeding, smelting, brewing

    /**
     * A catch -> gathering, by what was caught: junk, a fish, or treasure (enchanted, unstackable, locked, or above
     * common rarity: books, bows, rods, saddles, nautilus shells, relics...). Treasure adds its lock level too.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFished(ItemFishedEvent event) {
        if (!enabled() || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        HandlerLearnByDoingConfig rates = rates();
        double xp = 0;
        for (ItemStack caught : event.getDrops()) {
            if (caught.is(ItemTags.FISHES)) xp += rates.fishingFish;
            else if (caught.isEnchanted() || !caught.isStackable() || lockLevel(caught) > 0 || caught.getRarity() != Rarity.COMMON)
                xp += rates.fishingTreasure + lockLevel(caught) * rates.chestLockGathering;
            else xp += rates.fishingJunk;
        }
        give(player, GATHERING, xp * rates.fishingGathering);
    }

    // persistent-data key on a baby from breeding, so becoming its parent's pet doesn't count as taming it
    public static final String BRED = "talents_bred";

    /** Breeding two animals -> farming, at vanilla's breeding XP (1 to 7) plus a share of the parent's max health. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getChild() != null) event.getChild().getPersistentData().putBoolean(BRED, true);
        if (enabled() && !event.isCanceled() && event.getCausedByPlayer() instanceof ServerPlayer player)
            give(player, FARMING, (1 + player.getRandom().nextInt(7)) * rates().breedingFarming
                    + event.getParentA().getMaxHealth() * rates().breedHealthFarming);
    }

    /** Taking furnace output: the recipe's XP goes to farming (food), mining (ingots, gems, nuggets) or building. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!enabled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack out = event.getSmelting();
        double xp = recipeXp(player, out) * out.getCount() * rates().smelting;
        if (out.isEdible()) give(player, FARMING, xp);
        else if (out.is(FORGE_INGOTS) || out.is(FORGE_GEMS) || out.is(FORGE_NUGGETS)) give(player, MINING, xp);
        else give(player, BUILDING, xp);
    }

    /** XP per item of the furnace, blast furnace or smoker recipe that makes this item (the highest if several). */
    private static float recipeXp(ServerPlayer player, ItemStack out) {
        var recipes = player.server.getRecipeManager();
        var access = player.server.registryAccess();
        float best = 0;
        for (RecipeType<? extends AbstractCookingRecipe> type : new RecipeType[]{RecipeType.SMELTING, RecipeType.BLASTING, RecipeType.SMOKING}) {
            for (AbstractCookingRecipe recipe : recipes.getAllRecipesFor(type)) {
                if (recipe.getResultItem(access).is(out.getItem())) best = Math.max(best, recipe.getExperience());
            }
        }
        return best;
    }

    /** Taking a potion from a brewing stand -> magic. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBrewed(PlayerBrewedPotionEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player)
            give(player, MAGIC, rates().brewingMagic);
    }

    /**
     * Crafting in a crafting table or the inventory grid -> building, per craft, plus the lock levels the output gains
     * over its ingredients ({@link #lockBonus}). The ingredients are still in the grid when this fires.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!enabled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        int inputLock = 0;
        Container grid = event.getInventory();
        for (int i = 0; i < grid.getContainerSize(); i++) inputLock = Math.max(inputLock, lockLevel(grid.getItem(i)));
        give(player, BUILDING, rates().craftBuilding + lockBonus(event.getCrafting(), inputLock));
        give(player, FARMING, foodXp(event.getCrafting()));   // crafted meals (sandwiches, pies...) -> farming
    }

    /** Farming XP for this food: cookFoodFarming per point of hunger it restores, per item (0 if it isn't food). */
    public static double foodXp(ItemStack stack) {
        FoodProperties food = stack.isEmpty() ? null : stack.getFoodProperties(null);
        return food == null ? 0 : food.getNutrition() * rates().cookFoodFarming * stack.getCount();
    }

    // ---------------------------------------------------------------- items used up by a right-click

    // player -> the item each use-listed right-click started with and how many of it the player had, checked at the
    // end of the player's tick
    private record Use(Item item, int had, HandlerLearnByDoingConfig.UseXp xp) {}
    private static final Map<UUID, List<Use>> USES = new HashMap<>();

    /**
     * A right-click (on air or a block) with an item in useItems: remember it, and if by the end of the tick the player
     * has fewer of that item (chest upgrade applied, gem socketed), give its XP. Counted over the whole inventory, so
     * switching hotbar slots doesn't look like a use; throwing an item that tick cancels it. Right-clicks that do
     * nothing leave the item there and give nothing, so they can't be spammed.
     * <p>
     * Unlike the other handlers these run at HIGHEST and also see cancelled clicks: the count has to be taken before
     * any mod uses the item, and a mod that uses it often cancels the click afterwards (RLMT socketing does).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        rememberUse(event.getEntity(), event.getItemStack());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        rememberUse(event.getEntity(), event.getItemStack());
    }

    /** Throwing an item away isn't using it up. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onToss(ItemTossEvent event) {
        USES.remove(event.getPlayer().getUUID());
    }

    private static void rememberUse(Player player, ItemStack stack) {
        if (!enabled() || !(player instanceof ServerPlayer) || stack.isEmpty()) return;
        HandlerLearnByDoingConfig.UseXp xp = rates().useXp(stack);
        if (xp == null) return;
        List<Use> uses = USES.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
        for (Use use : uses) if (use.item() == stack.getItem()) return;   // already watching this item this tick
        uses.add(new Use(stack.getItem(), player.getInventory().countItem(stack.getItem()), xp));
    }

    /** End of the player's tick: each remembered use counts once if the player now has fewer of that item. */
    private static void checkUses(ServerPlayer player) {
        List<Use> uses = USES.remove(player.getUUID());
        if (uses == null) return;
        for (Use use : uses)
            if (player.getInventory().countItem(use.item()) < use.had()) give(player, use.xp().aptitude(), use.xp().xp());
    }

    // ---------------------------------------------------------------- levels spent

    /**
     * Levels spent on the enchanting table or an anvil (both go through giveExperienceLevels with a negative
     * amount, which fires this before the levels change) -> magic, as the vanilla XP points those levels were worth.
     * Ignored while Talents itself spends XP.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLevelChange(PlayerXpEvent.LevelChange event) {
        if (!enabled() || spendingOnTalents || event.getLevels() >= 0 || !(event.getEntity() instanceof ServerPlayer player)) return;
        int from = player.experienceLevel;
        int to = Math.max(0, from + event.getLevels());
        give(player, MAGIC, (totalXpForLevel(from) - totalXpForLevel(to)) * rates().levelsSpentMagic);
    }

    /**
     * Takes XP points for something Talents sells (passive levels). The levels this costs don't count as magic XP;
     * only enchanting, anvils and Golden Osmosis do.
     */
    public static void spendXpPoints(Player player, int points) {
        boolean was = spendingOnTalents;
        spendingOnTalents = true;
        try {
            player.giveExperiencePoints(-points);
        } finally {
            spendingOnTalents = was;
        }
    }

    /**
     * Takes XP points for a Golden Osmosis repair and counts exactly those points as magic XP (at the enchanting/
     * anvil rate). Golden Osmosis spends a few points at a time, which only rarely crosses a whole level, so the
     * level-change event alone would miss almost all of it; the spend itself is kept out of that event so it isn't
     * counted twice.
     */
    public static void spendXpPointsAsMagic(Player player, int points) {
        spendXpPoints(player, points);
        if (player instanceof ServerPlayer serverPlayer)
            give(serverPlayer, MAGIC, points * rates().levelsSpentMagic);
    }

    /** Total vanilla XP points needed to reach an XP level (Minecraft's own formula). */
    private static int totalXpForLevel(int level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) (2.5 * level * level - 40.5 * level + 360);
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    // ---------------------------------------------------------------- movement

    /**
     * Distance sprinted on the ground or flown -> agility, by horizontal distance (hovering gives nothing). Teleports
     * and fast travel don't count: over 2 blocks a tick sprinting, over 10 flying. Flight speed is capped at
     * flightMaxPerTick, so rockets don't multiply it.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!USES.isEmpty()) checkUses(player);   // items used up by this tick's right-clicks
        Vec3 pos = player.position();
        Vec3 last = LAST_POS.put(player.getUUID(), pos);
        if (last == null) return;
        double dx = pos.x - last.x, dz = pos.z - last.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= 0) return;
        active(player);                          // moved (walking, riding...): not AFK, for chest sharing
        if (!enabled() || player.isPassenger()) return;
        if (player.isSprinting() && player.onGround()) {
            if (distance < 2) give(player, AGILITY, distance * rates().sprintAgility);
        } else if (distance < 10) {
            double perBlock = flightXpPerBlock(player);
            if (perBlock > 0) give(player, AGILITY, Math.min(distance, rates().flightMaxPerTick) * perBlock);
        }
    }

    // player -> game time they last moved or hit something (players standing AFK get no share of others' chests)
    private static final Map<UUID, Long> LAST_ACTIVE = new HashMap<>();

    private static void active(ServerPlayer player) {
        LAST_ACTIVE.put(player.getUUID(), player.level().getGameTime());
    }

    /** Whether the player moved or hit something within chestShareActiveTicks. */
    public static boolean recentlyActive(ServerPlayer player) {
        Long at = LAST_ACTIVE.get(player.getUUID());
        return at != null && player.level().getGameTime() - at <= rates().chestShareActiveTicks;
    }

    /**
     * Agility per block for how the player is flying, or 0 when they aren't: elytra gliding (and anything that glides
     * like one), or survival creative-style flight, at the rate of the first listed curio worn (Trinkets and Baubles'
     * dragon ring uses mana, its fairy ring is free) or otherFlightAgility. Creative mode itself never counts.
     */
    private static double flightXpPerBlock(ServerPlayer player) {
        HandlerLearnByDoingConfig rates = rates();
        if (player.isFallFlying()) return rates.elytraAgility;
        if (!player.getAbilities().flying || player.isCreative() || player.isSpectator()) return 0;
        for (String id : rates.flightCurioIds()) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            Item item = key == null ? null : ForgeRegistries.ITEMS.getValue(key);   // air when the mod isn't installed
            if (item != null && item != Items.AIR && wearsCurio(player, item)) return rates.flightCurioXp(id);
        }
        return rates.otherFlightAgility;
    }

    /** Whether the player wears this item in a curio slot. */
    private static boolean wearsCurio(ServerPlayer player, Item item) {
        return CuriosApi.getCuriosInventory(player).resolve()
                .flatMap(curios -> curios.findFirstCurio(item)).isPresent();
    }

    /** Each jump -> agility. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player)
            give(player, AGILITY, rates().jumpAgility);
    }

    /** Drops per-player bookkeeping on logout (the XP itself is saved in the capability). */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_POS.remove(event.getEntity().getUUID());
        DIRTY.remove(event.getEntity().getUUID());
        USES.remove(event.getEntity().getUUID());
        LAST_ACTIVE.remove(event.getEntity().getUUID());
        DEBUG.remove(event.getEntity().getUUID());   // the debug log is per session
    }
}
