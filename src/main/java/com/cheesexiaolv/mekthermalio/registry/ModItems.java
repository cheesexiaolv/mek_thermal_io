package com.cheesexiaolv.mekthermalio.registry;

import com.cheesexiaolv.mekthermalio.MekThermalIo;
import com.cheesexiaolv.mekthermalio.item.ItemInsertUpgrade;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MekThermalIo.MODID);
    public static final DeferredItem<ItemInsertUpgrade> INSERT_UPGRADE =
            ITEMS.registerItem("insert_upgrade", ItemInsertUpgrade::new, new ItemInsertUpgrade.Properties().stacksTo(1));

    private ModItems() {
    }
}
