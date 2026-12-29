package com.example.aicompanion;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

// обложки из файлов cover.jpg / cover.png в папках альбомов
class Covers {
    private static final Map<String, ResourceLocation> loaded = new HashMap<>();

    static void clear() {
        loaded.clear();
    }

    static ResourceLocation get(String album) {
        if (!loaded.containsKey(album)) loaded.put(album, load(album));
        return loaded.get(album);
    }

    private static ResourceLocation load(String album) {
        for (String file : new String[]{"cover.jpg", "cover.png", "cover.jpeg"}) {
            Path path = Music.DIR.resolve(album).resolve(file);
            if (!Files.exists(path)) continue;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                byte[] bytes = Files.readAllBytes(path);
                ByteBuffer data = MemoryUtil.memAlloc(bytes.length);
                data.put(bytes).flip();
                var w = stack.mallocInt(1);
                var h = stack.mallocInt(1);
                var c = stack.mallocInt(1);
                ByteBuffer pixels = STBImage.stbi_load_from_memory(data, w, h, c, 4);
                MemoryUtil.memFree(data);
                if (pixels == null) continue;
                NativeImage image = new NativeImage(256, 256, false);
                // уменьшение выборкой ближайших пикселей
                for (int y = 0; y < 256; y++) {
                    for (int x = 0; x < 256; x++) {
                        int sx = x * w.get(0) / 256, sy = y * h.get(0) / 256;
                        image.setPixelRGBA(x, y, pixels.getInt((sy * w.get(0) + sx) * 4));
                    }
                }
                STBImage.stbi_image_free(pixels);
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AiCompanion.ID,
                        "cover/" + Integer.toHexString(album.hashCode()));
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
                return id;
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
