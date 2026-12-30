package com.moyumora.quantum_engineering.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.moyumora.quantum_engineering.QuantumEngineering;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.minecraft.util.FastColor.ABGR32;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Derive both sprites from the active iron ore textures when the atlas is loaded. */
public final class CryogenicOreSprites implements SpriteSource {
    private static final int FRAMES = 16;
    private static final SpriteSourceType TYPE = new SpriteSourceType(MapCodec.unit(new CryogenicOreSprites()));

    public static void register(RegisterSpriteSourceTypesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "cryogenic_ores"), TYPE);
    }

    @Override public SpriteSourceType type() { return TYPE; }

    @Override public void run(ResourceManager resources, Output output) {
        for (String prefix : List.of("", "deepslate_")) {
            var source = ResourceLocation.withDefaultNamespace("textures/block/" + prefix + "iron_ore.png");
            var id = ResourceLocation.fromNamespaceAndPath(QuantumEngineering.MODID, "block/" + prefix + "cryogenic_metal_ore");
            resources.getResource(source).ifPresent(resource -> output.add(id, loader -> build(id, resource)));
        }
    }

    private static SpriteContents build(ResourceLocation id, Resource resource) {
        try (var stream = resource.open(); var base = NativeImage.read(stream)) {
            int size = base.getWidth();
            var strip = new NativeImage(size, size * FRAMES, false);
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int pixel = base.getPixelRGBA(x, y);
                int red = ABGR32.red(pixel), green = ABGR32.green(pixel), blue = ABGR32.blue(pixel);
                boolean iron = red > green && green > blue && red - blue >= 16;
                for (int f = 0; f < FRAMES; f++) {
                    int color = pixel;
                    if (iron) {
                        double phase = 2 * Math.PI * ((x + 2.0 * y) / size - (double) f / FRAMES);
                        int glint = (int) (72 * Math.pow(0.5 + 0.5 * Math.cos(phase), 3));
                        color = ABGR32.color(ABGR32.alpha(pixel), Math.min(255, red + 42 + glint),
                                Math.min(255, green + 35 + glint), Math.clamp(blue - 22 + glint, 0, 255));
                    }
                    strip.setPixelRGBA(x, y + f * size, color);
                }
            }
            var animation = new AnimationMetadataSection(List.of(), size, size, 2, true);
            var metadata = new ResourceMetadata.Builder().put(AnimationMetadataSection.SERIALIZER, animation).build();
            return new SpriteContents(id, new FrameSize(size, size), strip, metadata);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
