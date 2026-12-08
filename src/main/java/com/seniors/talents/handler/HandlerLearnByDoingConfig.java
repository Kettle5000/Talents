package com.seniors.talents.handler;

import com.google.gson.GsonBuilder;
import com.seniors.talents.Talents;
import com.seniors.talents.config.Configuration;

import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Rates for learn-by-doing aptitude XP (only used when learnByDoing is on in talents.common.json5).
 * Every amount is in vanilla XP points: an aptitude needs as many points to level up as buying that level
 * with XP costs, so "1.0" of something that drops 5 XP is worth the same as picking up those 5 XP.
 * Server side only, so it isn't synced to clients.
 */
public class HandlerLearnByDoingConfig {
    public static ConfigClassHandler<HandlerLearnByDoingConfig> HANDLER = ConfigClassHandler.createBuilder(HandlerLearnByDoingConfig.class)
            .id(new ResourceLocation(Talents.MOD_ID, "learn_by_doing"))
            .serializer(config -> GsonConfigSerializerBuilder.create(config)
                    .setPath(Configuration.getAbsoluteDirectory().resolve("talents.learn-by-doing.json5"))
                    .appendGsonBuilder(GsonBuilder::setPrettyPrinting)
                    .setJson5(true)
                    .build())
            .build();

    @SerialEntry(comment = "Multiplies every amount below. 2.0 = aptitudes level twice as fast.")
    public double scale = 1.0;

    // kills: the XP the mob actually drops (after other mods change it, e.g. Simple Difficulty blights x40)
    @SerialEntry(comment = "Melee kill: share of the XP the mob drops that goes to attack.")
    public double meleeKillAttack = 1.0;
    @SerialEntry(comment = "Melee kill: share of the dropped XP that goes to defense.")
    public double meleeKillDefense = 0.5;
    @SerialEntry(comment = "Ranged kill (arrow, bolt, thrown weapon): share of the dropped XP that goes to agility.")
    public double rangedKillAgility = 1.0;
    @SerialEntry(comment = "Ranged kill: share of the dropped XP that goes to attack.")
    public double rangedKillAttack = 0.5;
    @SerialEntry(comment = "Ranged kill: share of the dropped XP that goes to defense.")
    public double rangedKillDefense = 0.25;
    @SerialEntry(comment = "Extra XP counted for killing an Infernal Mobs elite. Infernal Mobs drops its own 25 XP outside the normal XP drop, so it isn't in the mob's dropped XP.")
    public double infernalBonusXp = 25.0;
    // gathering from kills: hunting and butchering, more with a gathering tool (see HandlerLearnByDoing.onXpDrop)
    @SerialEntry(comment = "Any kill (melee or ranged): share of the dropped XP that goes to gathering. A melee kill with a tool in killGatheringTools uses that tool's share instead.")
    public double killGathering = 0.25;
    // the weaker the tool is as a weapon, the more it pays: axes are everyday weapons (0.5), knives hit weakly (1.0) and
    // shears hit weakest of all (1.5), so the slower kill is paid back in gathering
    @SerialEntry(comment = "Melee kill with a gathering tool in the main hand: that tool's share of the dropped XP for gathering (instead of killGathering), as \"item_id=share\" or \"#tag=share\". An exact item id wins, then tags in this order.")
    public List<String> killGatheringTools = Arrays.asList(
            "#minecraft:axes=0.5",
            "#forge:tools/axes=0.5",
            "#forge:tools/knives=1.0",
            "#simple_difficulty:knives=1.0",
            "#forge:shears=1.5");

    // damage
    @SerialEntry(comment = "Defense XP per point of damage (half a heart) taken from a mob or player that gets through to your health, after armor. 0 = off: defense comes from what armor and shields stop instead.")
    public double damageTakenDefense = 0.0;
    @SerialEntry(comment = "Defense XP per point of damage from a mob or player that your armor stops (armor points, toughness and protection enchantments).")
    public double armorBlockDefense = 0.25;
    @SerialEntry(comment = "Defense XP per point of damage blocked with a shield.")
    public double shieldBlockDefense = 0.25;
    @SerialEntry(comment = "Magic XP per point of magic damage dealt (potions, spells: damage types in minecraft:witch_resistant_to).")
    public double magicDamageMagic = 0.25;

    // blocks
    @SerialEntry(comment = "Share of the XP a broken block drops that goes to mining (ores, spawners) or farming (crops).")
    public double blockXp = 1.0;
    @SerialEntry(comment = "Mining XP per stone or ore block broken (forge:stone, forge:ores, forge:netherrack, base_stone_overworld/nether).")
    public double stoneMining = 0.1;
    @SerialEntry(comment = "Gathering XP per log broken (minecraft:logs).")
    public double logGathering = 0.2;
    @SerialEntry(comment = "Farming XP per fully grown crop harvested.")
    public double cropFarming = 0.3;
    @SerialEntry(comment = "Building XP per block placed.")
    public double placeBuilding = 0.25;

    // fishing, breeding, smelting, brewing, levels spent
    @SerialEntry(comment = "Multiplier for fishing's gathering XP: each catch gives fishingJunk, fishingFish or fishingTreasure (below) times this.")
    public double fishingGathering = 1.0;
    @SerialEntry(comment = "Farming XP for breeding: a random 1 to 7 (like vanilla's breeding XP) times this. breedHealthFarming is added on top.")
    public double breedingFarming = 1.0;
    @SerialEntry(comment = "Share of a furnace recipe's XP given when you take the output: food -> farming, ingots/gems/nuggets -> mining, anything else -> building.")
    public double smelting = 1.0;
    @SerialEntry(comment = "Share of the XP points spent on enchanting, anvils and Golden Osmosis repairs that goes to magic.")
    public double levelsSpentMagic = 0.5;
    @SerialEntry(comment = "Electroblob's Wizardry: magic XP per point of a spell's mana cost when it's cast from a wand (continuous spells: per second of casting).")
    public double wandSpellMagic = 0.25;
    @SerialEntry(comment = "Magic XP per potion taken out of a brewing stand.")
    public double brewingMagic = 0.5;

    // crafting and workstations
    @SerialEntry(comment = "Building XP per craft in a crafting table or the inventory grid (shift-click counts each craft).")
    public double craftBuilding = 0.25;
    @SerialEntry(comment = "XP for each use of a workstation (taking its output), as \"menu_type_id=xp\" (building) or \"menu_type_id=aptitude:xp\". Menus not listed give nothing.")
    public List<String> stations = Arrays.asList(
            "minecraft:anvil=1.0", "minecraft:smithing=2.0", "minecraft:grindstone=0.5", "minecraft:stonecutter=0.25",
            "minecraft:loom=0.5", "minecraft:cartography_table=0.5",
            "lycanitesmobs:equipment_forge=2.0", "lycanitesmobs:equipment_station=1.0", "lycanitesmobs:equipment_infuser=1.0",
            "lycanitesmobs:summoning_pedestal=1.0", "quality_forked:reforging_station=1.0",
            "forgottenitems:rune_reader=1.0", "forgottenitems:advanced_rune_reader=2.0",
            "farmersdelight:cooking_pot=farming:1.0");

    // movement
    @SerialEntry(comment = "Agility XP per block sprinted on the ground.")
    public double sprintAgility = 0.01;
    @SerialEntry(comment = "Agility XP per jump.")
    public double jumpAgility = 0.02;

    // ------------------------------------------------------------ late game: scaled by Talents item locks
    // "lock level" = the highest aptitude level an item needs in talents.lockItems.json5 (0 if it isn't locked)

    @SerialEntry(comment = "Mining XP for an ore broken without silk touch: this x (the ore's lock level ^ oreLockPower). With 0.15 and 2: iron ore (lock 4) 2.4, diamond ore (lock 8) 9.6. Ores that drop themselves give nothing extra, so they can't be placed and mined again.")
    public double oreLockMining = 0.15;
    @SerialEntry(comment = "Power the ore's lock level is raised to (1 = straight line, 2 = late ores worth much more than early ones).")
    public double oreLockPower = 2.0;

    @SerialEntry(comment = "Items that give XP when a right-click uses one up (chest/crate upgrades, socketing a gem...), as \"item_id=aptitude:xp\" or \"#tag=aptitude:xp\" (first match wins). Counted only if the item in that hand was used up by the end of the tick.")
    public List<String> useItems = Arrays.asList(
            "ironchest:wood_to_copper_chest_upgrade=building:2", "ironchest:wood_to_iron_chest_upgrade=building:5",
            "ironchest:copper_to_iron_chest_upgrade=building:4", "ironchest:iron_to_gold_chest_upgrade=building:6",
            "ironchest:gold_to_diamond_chest_upgrade=building:10", "ironchest:diamond_to_crystal_chest_upgrade=building:15",
            "ironchest:diamond_to_obsidian_chest_upgrade=building:15", "#forge:gems=building:5");

    @SerialEntry(comment = "Farming XP per point of hunger a food restores, for food taken out of a farming station (cooking pot) or crafted.")
    public double cookFoodFarming = 0.4;

    @SerialEntry(comment = "Ice and Fire: farming XP when a dragon you own grows into a stage, by stage (1 to 5). Stage 1 (hatching) counts as taming.")
    public List<Double> dragonStageFarming = Arrays.asList(0.0, 25.0, 50.0, 100.0, 200.0);
    @SerialEntry(comment = "Lycanites Mobs: farming XP per level a pet you own reaches (level 10 -> 10). Minions and temporary summons don't count.")
    public double petLevelFarming = 1.0;

    @SerialEntry(comment = "Building XP per lock level a craft or workstation adds: the output's lock level minus the highest lock among its ingredients. Only for unstackable outputs (gear), so dyeing, repairing or re-crafting a locked item gives nothing.")
    public double craftLockBuilding = 1.0;

    // loot chests (gathering), on the first time a chest's loot is rolled for a player
    @SerialEntry(comment = "Gathering XP per stack in a loot chest, the first time it's opened (its loot is rolled then, once).")
    public double chestStackGathering = 1.0;
    @SerialEntry(comment = "Extra gathering XP per lock level of each item in a loot chest.")
    public double chestLockGathering = 0.5;
    @SerialEntry(comment = "Multiplier for loot tables, as \"table_id=multiplier\" or \"/regex/=multiplier\" (first match wins). Tables not listed use 1.")
    public List<String> chestTiers = Arrays.asList("/.*:chests/.*boss.*/=3.0", "/.*:chests/.*treasure.*/=2.0");

    // fishing by what was caught (replaces vanilla's 1-6 roll; times fishingGathering)
    @SerialEntry(comment = "Fishing: XP for junk (anything that isn't a fish or treasure), times fishingGathering.")
    public double fishingJunk = 1.0;
    @SerialEntry(comment = "Fishing: XP for a fish (minecraft:fishes), times fishingGathering.")
    public double fishingFish = 3.0;
    @SerialEntry(comment = "Fishing: XP for treasure (enchanted, unstackable, locked or above common rarity), times fishingGathering. Its lock level x chestLockGathering is added on top.")
    public double fishingTreasure = 10.0;

    // taming and breeding (farming), scaled by the animal's max health
    @SerialEntry(comment = "Farming XP per point of max health of an animal you tame (first time only; wolves, horses, Lycanites pets, hatched dragons...).")
    public double tameHealthFarming = 0.5;
    @SerialEntry(comment = "Most farming XP one tame can give.")
    public double tameMaxFarming = 100.0;
    @SerialEntry(comment = "Fixed farming XP for taming these, as \"entity_type_id=xp\" (instead of the health formula).")
    public List<String> tameOverrides = Arrays.asList(
            "iceandfire:fire_dragon=60", "iceandfire:ice_dragon=60", "iceandfire:lightning_dragon=60");
    @SerialEntry(comment = "Extra farming XP per point of a parent's max health when breeding.")
    public double breedHealthFarming = 0.1;

    // ranged hits (agility)
    @SerialEntry(comment = "Agility XP per point of health a projectile you shot takes off a mob (overkill doesn't count). Spells don't count: they train magic.")
    public double rangedHitAgility = 0.1;
    @SerialEntry(comment = "Ranged hits: distance (blocks) where the distance bonus starts.")
    public double rangedBonusFrom = 8.0;
    @SerialEntry(comment = "Ranged hits: distance (blocks) where the distance bonus is full.")
    public double rangedBonusTo = 40.0;
    @SerialEntry(comment = "Ranged hits: multiplier at full distance (1 = no distance bonus).")
    public double rangedBonusMax = 2.5;
    @SerialEntry(comment = "Ranged hits: a mob only counts up to this many times its max health in total (stops farming a mob that heals).")
    public double rangedHitTargetCap = 2.0;
    @SerialEntry(comment = "Ranged hits: passive mobs (animals) only count with at least this much max health, so farmed animals give nothing but big ones (dragons) still do.")
    public double rangedHitPassiveMinHealth = 40.0;

    // flight (agility), per block flown horizontally
    @SerialEntry(comment = "Agility XP per block flown with an elytra (or anything that glides like one).")
    public double elytraAgility = 0.02;
    @SerialEntry(comment = "Agility XP per block of survival creative-style flight, by the curio worn, as \"item_id=xp\". The first listed curio worn is used.")
    public List<String> flightCurios = Arrays.asList(
            "xat:dragon_ring=0.02", "xat:dragon_ring_fire=0.02", "xat:dragon_ring_ice=0.02", "xat:dragon_ring_lightning=0.02",
            "xat:fairy_ring=0.01");
    @SerialEntry(comment = "Agility XP per block of survival creative-style flight from anything else (no listed curio worn).")
    public double otherFlightAgility = 0.01;
    @SerialEntry(comment = "Flight: most blocks counted per tick (anything faster, like rockets, counts as this).")
    public double flightMaxPerTick = 3.0;

    // ------------------------------------------------------------ farm guards, group play, feedback

    @SerialEntry(comment = "Blocks a player places are remembered (saved with the chunk). Breaking one gives no mining/gathering XP (crops still count), and placing a block where a placed block was broken less than this many ticks ago gives no building XP. Stops place-and-break loops.")
    public int placedBlockCooldownTicks = 12000;
    @SerialEntry(comment = "Kill XP is full once players (and their pets) took at least this share of the mob's max health off it, and less below that, so a mob farm that drops mobs to 1 health for a player to finish pays almost nothing. Fire, poison and the like don't count as the player's. 0 turns it off.")
    public double killPlayerDamageShare = 0.5;

    @SerialEntry(comment = "Attack XP per point of health a player's melee hit takes off a mob (overkill doesn't count), so everyone in a fight earns, not just the killing blow. Same guards as ranged hits.")
    public double meleeHitAttack = 0.1;
    @SerialEntry(comment = "Melee hits: a mob only counts up to this many times its max health in total.")
    public double meleeHitTargetCap = 2.0;
    @SerialEntry(comment = "Loot chests: other players within this many blocks of the one who opens it also get XP for it.")
    public double chestShareRadius = 32.0;
    @SerialEntry(comment = "Loot chests: share of the chest's XP the other nearby players get (the opener gets all of it).")
    public double chestShareFraction = 0.5;
    @SerialEntry(comment = "Loot chests: only players who moved or hit something within this many ticks get a share (no XP for standing AFK next to someone looting).")
    public int chestShareActiveTicks = 1200;

    @SerialEntry(comment = "Show players an action-bar line with their aptitude XP gains (\"+9.6 Mining\"). Each player can switch it with /talents_lbd popups.")
    public boolean gainPopupsByDefault = false;
    @SerialEntry(comment = "Smallest total gain (per aptitude, over a second) shown in the action bar.")
    public double gainPopupMin = 0.5;

    // magic: Electroblob's Wizardry and Tarnished Relics
    @SerialEntry(comment = "Electroblob's Wizardry: magic XP for discovering a spell, by tier (novice, apprentice, advanced, master). Commands don't count.")
    public List<Double> spellDiscoveryMagic = Arrays.asList(2.0, 6.0, 15.0, 40.0);
    @SerialEntry(comment = "Electroblob's Wizardry: magic XP for using up an arcane tome at the arcane workbench, by the tier it unlocks (novice, apprentice, advanced, master).")
    public List<Double> arcaneTomeMagic = Arrays.asList(0.0, 15.0, 35.0, 80.0);
    @SerialEntry(comment = "Electroblob's Wizardry: magic XP for any other wand upgrade used up at the arcane workbench.")
    public double wandUpgradeMagic = 10.0;
    @SerialEntry(comment = "Tarnished Relics: magic XP for having a smith identify a relic, by the smith level it needs (1 to 5).")
    public List<Double> relicIdentifyMagic = Arrays.asList(2.0, 5.0, 10.0, 20.0, 40.0);

    // parsed copies of the "id=value" lists, rebuilt when the list object changes (config reload)
    private transient Map<String, Double> parsedStations;
    private transient Map<String, String> parsedStationAptitudes;
    private transient List<String> parsedFrom;
    private transient Map<String, Double> parsedTame, parsedFlight;
    private transient List<String> parsedTameFrom, parsedFlightFrom, parsedTiersFrom;
    private transient List<Map.Entry<Pattern, Double>> parsedTiers;

    /**
     * XP for one use of the station with this menu type id, or 0 if it isn't listed. An entry is
     * "menu_type_id=xp" (building) or "menu_type_id=aptitude:xp" (another aptitude, e.g. farming for a cooking pot).
     */
    public double stationXp(String menuTypeId) {
        parseStations();
        return parsedStations.getOrDefault(menuTypeId, 0.0);
    }

    /** Which aptitude a station trains (building unless its entry names another). */
    public String stationAptitude(String menuTypeId) {
        parseStations();
        return parsedStationAptitudes.getOrDefault(menuTypeId, "building");
    }

    private void parseStations() {
        if (parsedFrom == stations) return;
        Map<String, Double> xp = new HashMap<>();
        Map<String, String> aptitudes = new HashMap<>();
        for (String entry : stations) {
            int eq = entry.lastIndexOf('=');
            if (eq <= 0) continue;
            String id = entry.substring(0, eq).trim(), value = entry.substring(eq + 1).trim();
            int colon = value.indexOf(':');
            try {
                xp.put(id, Double.parseDouble(colon < 0 ? value : value.substring(colon + 1).trim()));
                if (colon > 0) aptitudes.put(id, value.substring(0, colon).trim());
            } catch (NumberFormatException e) {
                Talents.getLOGGER().warn("Bad learn-by-doing station entry \"{}\", skipping it", entry);
            }
        }
        parsedStations = xp;
        parsedStationAptitudes = aptitudes;
        parsedFrom = stations;
    }

    /** Fixed taming XP for this entity type id, or null to use the health formula. */
    public Double tameOverride(String entityTypeId) {
        if (parsedTameFrom != tameOverrides) {
            parsedTame = parseIdValues(tameOverrides, "tame override");
            parsedTameFrom = tameOverrides;
        }
        return parsedTame.get(entityTypeId);
    }

    /** Agility XP per block of flight while this curio is worn, or null if it isn't listed. */
    public Double flightCurioXp(String itemId) {
        parseFlight();
        return parsedFlight.get(itemId);
    }

    /** The curio ids in flightCurios, in config order. */
    public java.util.Set<String> flightCurioIds() {
        parseFlight();
        return parsedFlight.keySet();
    }

    private void parseFlight() {
        if (parsedFlightFrom == flightCurios) return;
        parsedFlight = parseIdValues(flightCurios, "flight curio");
        parsedFlightFrom = flightCurios;
    }

    /** Multiplier for a loot table's chest XP: the first chestTiers entry that matches, else 1. */
    public double chestTier(String tableId) {
        if (parsedTiersFrom != chestTiers) {
            List<Map.Entry<Pattern, Double>> list = new ArrayList<>();
            for (String entry : chestTiers) {
                int eq = entry.lastIndexOf('=');
                if (eq <= 0) continue;
                String key = entry.substring(0, eq).trim();
                try {
                    double value = Double.parseDouble(entry.substring(eq + 1).trim());
                    // "/regex/" is a pattern; anything else must match the table id exactly
                    Pattern pattern = key.length() > 1 && key.startsWith("/") && key.endsWith("/")
                            ? Pattern.compile(key.substring(1, key.length() - 1)) : Pattern.compile(Pattern.quote(key));
                    list.add(Map.entry(pattern, value));
                } catch (NumberFormatException | PatternSyntaxException e) {
                    Talents.getLOGGER().warn("Bad learn-by-doing chest tier entry \"{}\", skipping it", entry);
                }
            }
            parsedTiers = list;
            parsedTiersFrom = chestTiers;
        }
        for (Map.Entry<Pattern, Double> tier : parsedTiers)
            if (tier.getKey().matcher(tableId).matches()) return tier.getValue();
        return 1.0;
    }

    // parsed useItems: item id or tag -> (aptitude, xp), in config order
    public record UseXp(String aptitude, double xp) {}
    private transient List<String> parsedUseFrom;
    private transient Map<String, UseXp> parsedUseItems;
    private transient List<Map.Entry<TagKey<Item>, UseXp>> parsedUseTags;

    /** The useItems entry for this stack (exact id first, then tags in config order), or null. */
    public UseXp useXp(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (parsedUseFrom != useItems) {
            Map<String, UseXp> items = new HashMap<>();
            List<Map.Entry<TagKey<Item>, UseXp>> tags = new ArrayList<>();
            for (String entry : useItems) {
                int eq = entry.lastIndexOf('=');
                int colon = eq < 0 ? -1 : entry.indexOf(':', eq);
                if (eq <= 0 || colon < 0) continue;
                String key = entry.substring(0, eq).trim();
                try {
                    UseXp value = new UseXp(entry.substring(eq + 1, colon).trim(), Double.parseDouble(entry.substring(colon + 1).trim()));
                    if (key.startsWith("#")) {
                        ResourceLocation tag = ResourceLocation.tryParse(key.substring(1));
                        if (tag != null) tags.add(Map.entry(TagKey.create(Registries.ITEM, tag), value));
                    } else items.put(key, value);
                } catch (NumberFormatException e) {
                    Talents.getLOGGER().warn("Bad learn-by-doing use item entry \"{}\", skipping it", entry);
                }
            }
            parsedUseItems = items;
            parsedUseTags = tags;
            parsedUseFrom = useItems;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        UseXp exact = id == null ? null : parsedUseItems.get(id.toString());
        if (exact != null) return exact;
        for (Map.Entry<TagKey<Item>, UseXp> tag : parsedUseTags) if (stack.is(tag.getKey())) return tag.getValue();
        return null;
    }

    // parsed killGatheringTools: "item_id" or "#tag" -> share, in config order (rebuilt on config reload)
    private transient List<String> parsedKillToolsFrom;
    private transient Map<String, Double> parsedKillTools;

    /**
     * Gathering share of a melee kill's dropped XP for the weapon used: the killGatheringTools entry for it (exact item id
     * first, then tags in config order), or killGathering when it isn't a listed gathering tool.
     */
    public double killGatheringShare(ItemStack weapon) {
        if (parsedKillToolsFrom != killGatheringTools) {
            parsedKillTools = parseIdValues(killGatheringTools, "kill gathering tool");
            parsedKillToolsFrom = killGatheringTools;
        }
        if (weapon.isEmpty()) return killGathering;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(weapon.getItem());
        Double exact = id == null ? null : parsedKillTools.get(id.toString());
        if (exact != null) return exact;
        for (Map.Entry<String, Double> entry : parsedKillTools.entrySet()) {
            if (!entry.getKey().startsWith("#")) continue;
            ResourceLocation tag = ResourceLocation.tryParse(entry.getKey().substring(1));
            if (tag != null && weapon.is(TagKey.create(Registries.ITEM, tag))) return entry.getValue();
        }
        return killGathering;
    }

    /** Value from a per-tier list (index clamped to the list; 0 if the list is empty). */
    public static double byTier(List<Double> values, int tier) {
        if (values == null || values.isEmpty()) return 0;
        Double value = values.get(Math.max(0, Math.min(values.size() - 1, tier)));
        return value == null ? 0 : value;
    }

    // "id=number" entries -> map, keeping config order; bad entries are logged and skipped
    private static Map<String, Double> parseIdValues(List<String> entries, String what) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (String entry : entries) {
            int eq = entry.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                map.put(entry.substring(0, eq).trim(), Double.parseDouble(entry.substring(eq + 1).trim()));
            } catch (NumberFormatException e) {
                Talents.getLOGGER().warn("Bad learn-by-doing {} entry \"{}\", skipping it", what, entry);
            }
        }
        return map;
    }
}
