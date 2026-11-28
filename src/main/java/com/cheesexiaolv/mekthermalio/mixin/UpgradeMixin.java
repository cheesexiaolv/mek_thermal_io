package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.function.Function;
import java.util.function.IntFunction;
import mekanism.api.Upgrade;
import mekanism.api.text.EnumColor;
import mekanism.api.text.ILangEntry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Upgrade.class, remap = false)
public abstract class UpgradeMixin {

    @Shadow @Final @Mutable private static Upgrade[] $VALUES;
    @Shadow @Final @Mutable private static Codec<Upgrade> CODEC;
    @Shadow @Final @Mutable private static IntFunction<Upgrade> BY_ID;
    @Shadow @Final @Mutable private static StreamCodec<ByteBuf, Upgrade> STREAM_CODEC;

    @Invoker("<init>")
    private static Upgrade mek_thermal_io$createUpgrade(String enumName, int ordinal, String serializedName,
            ILangEntry name, ILangEntry description, int max, EnumColor color) {
        throw new AssertionError();
    }

    // Append after standard enum extensions so existing upgrades retain their ordinals.
    @Inject(method = "<clinit>", at = @At("TAIL"), order = 1100, require = 1, remap = false)
    private static void mek_thermal_io$registerUpgrade(CallbackInfo ci) {
        int ordinal = $VALUES.length;
        Upgrade insertion = mek_thermal_io$createUpgrade(ModUpgrades.INSERTION_ENUM_NAME, ordinal,
                "mek_thermal_io_insertion", () -> "upgrade.mek_thermal_io.insertion",
                () -> "tooltip.mek_thermal_io.insert_upgrade", 1, EnumColor.AQUA);
        Upgrade[] values = Arrays.copyOf($VALUES, ordinal + 1);
        values[ordinal] = insertion;
        $VALUES = values;

        Function<String, Upgrade> lookup = StringRepresentable.createNameLookup(values, Function.identity());
        CODEC = new StringRepresentable.EnumCodec<>(values, name -> "gas".equals(name) ? Upgrade.CHEMICAL : lookup.apply(name));
        BY_ID = ByIdMap.continuous(Upgrade::ordinal, values, ByIdMap.OutOfBoundsStrategy.WRAP);
        STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Upgrade::ordinal);
    }
}
