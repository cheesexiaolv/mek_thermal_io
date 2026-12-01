package com.cheesexiaolv.mekthermalio.registry;

import com.cheesexiaolv.mekthermalio.MekThermalIo;
import com.cheesexiaolv.mekthermalio.item.ItemInsertUpgrade;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MekThermalIo.MODID);

    public static final RegistryObject<Item> INSERT_UPGRADE = ITEMS.register("insert_upgrade",
            () -> new ItemInsertUpgrade(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
