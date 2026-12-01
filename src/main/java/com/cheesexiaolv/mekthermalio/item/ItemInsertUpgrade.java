package com.cheesexiaolv.mekthermalio.item;

import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import mekanism.common.item.ItemUpgrade;
import net.minecraft.world.item.Item;

public class ItemInsertUpgrade extends ItemUpgrade {

    public ItemInsertUpgrade(Item.Properties properties) {
        super(ModUpgrades.INSERTION, properties);
    }
}
