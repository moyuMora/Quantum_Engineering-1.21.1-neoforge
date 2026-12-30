package com.moyumora.quantum_engineering.registry;

import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QuantumEngineering.MODID);
    public static final Supplier<AttachmentType<List<BlockPos>>> TAPED = TYPES.register("taped",
            () -> AttachmentType.<List<BlockPos>>builder(() -> List.of())
                    .serialize(BlockPos.CODEC.listOf())
                    .sync(BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list())).build());
}
