package com.moyumora.quantum_engineering;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.IntValue MAX_PORTS_PER_NETWORK;
    public static final ModConfigSpec.BooleanValue DETECTOR_TNT_ENABLED;

    static {
        var server = new ModConfigSpec.Builder();
        server.push("network");
        MAX_PORTS_PER_NETWORK = server
                .comment("Maximum number of B36 port faces per network, including blocked ports.",
                        "Exceeding the limit disables both pushing and pulling without removing any ports.")
                .defineInRange("maxPortsPerNetwork", 13, 1, Integer.MAX_VALUE);
        server.pop();
        server.push("detector");
        DETECTOR_TNT_ENABLED = server
                .comment("Give a piston-crushed B36 detector a 1% chance to prime TNT instead of dropping a frame.")
                .define("enablePrimedTnt", true);
        server.pop();
        SERVER_SPEC = server.build();
    }
}
