package com.sci.torcherino;

import com.google.gson.JsonObject;
import com.sci.torcherino.Torcherino;
import java.util.function.BooleanSupplier;
import net.minecraft.util.JsonUtils;
import net.minecraftforge.common.crafting.IConditionFactory;
import net.minecraftforge.common.crafting.JsonContext;

public class TorcherinoConditionFactory
implements IConditionFactory {
    public BooleanSupplier parse(JsonContext context, JsonObject json) {
        boolean value = JsonUtils.func_151209_a((JsonObject)json, (String)"value", (boolean)true);
        String key = JsonUtils.func_151200_h((JsonObject)json, (String)"type");
        if (key.equals("torcherino:torcherino_overpowered")) {
            return () -> Torcherino.overPoweredRecipe == value;
        }
        if (key.equals("torcherino:compressed_torcherino_enabled")) {
            return () -> Torcherino.compressedTorcherino == value;
        }
        if (key.equals("torcherino:double_compressed_torcherino_enabled")) {
            return () -> Torcherino.doubleCompressedTorcherino == value;
        }
        return () -> false;
    }
}

