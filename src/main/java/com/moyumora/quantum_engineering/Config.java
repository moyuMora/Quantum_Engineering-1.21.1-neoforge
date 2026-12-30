package com.moyumora.quantum_engineering;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class Config {
    static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.IntValue MAX_PORTS_PER_NETWORK;

    public static final ModConfigSpec.ConfigValue<List<? extends String>> UNQUANTIFIABLE;

    static {
        var server = new ModConfigSpec.Builder();
        server.push("network");
        MAX_PORTS_PER_NETWORK = server
                .comment("Maximum number of B36 port faces per network, including blocked ports.",
                        "Exceeding the limit disables both pushing and pulling without removing any ports.")
                .defineInRange("maxPortsPerNetwork", 13, 1, Integer.MAX_VALUE);
        server.pop();
        server.push("quantization");
        UNQUANTIFIABLE = server
                .comment("Extra block or item IDs excluded from quantization and B36 port transport.",
                        "Extends the quantum_engineering:unquantifiable tags. Example: [\"minecraft:stone\"]")
                .defineListAllowEmpty("unquantifiable", List.<String>of(), () -> "minecraft:stone",
                        value -> value instanceof String id && id.contains(":") && ResourceLocation.tryParse(id) != null);
        server.pop();
        SERVER_SPEC = server.build();
    }
}
