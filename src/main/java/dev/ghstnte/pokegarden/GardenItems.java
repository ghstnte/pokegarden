package dev.ghstnte.pokegarden;

import dev.ghstnte.pokegarden.pokemon.LifecycleCoordinator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class GardenItems implements ModInitializer {
    public static final Item LEAF_CLUSTER = Registry.register(BuiltInRegistries.ITEM,
            ResourceLocation.parse(LifecycleCoordinator.FOOD), new Item(new Item.Properties()));

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> entries.accept(LEAF_CLUSTER));
    }
}
