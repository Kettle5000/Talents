package com.seniors.talents.registry;

import com.seniors.talents.Talents;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class RegistryTags {
    public static class Entities {
        // bosses the stealth passive doesn't hide a player from
        public static final TagKey<EntityType<?>> IGNORES_STEALTH = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Talents.MOD_ID, "ignores_stealth"));
    }

    public static class Items {
        public static TagKey<Item> tag(String name) {
            return ItemTags.create(new ResourceLocation(Talents.MOD_ID, name));
        }
    }

    public static class Blocks {
        public static final TagKey<Block> OBSIDIAN = tag("obsidian");
        public static final TagKey<Block> DIRT = tag("dirt");

        public static TagKey<Block> tag(String name) {
            return BlockTags.create(new ResourceLocation(Talents.MOD_ID, name));
        }
    }
}


