package com.example.aicompanion;

import net.neoforged.fml.loading.FMLPaths;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

// Встроенные фразы (voice/N.ogg) или свои записи из config/sewerslvt/voice
class Voice {
    static final Path DIR = FMLPaths.CONFIGDIR.get().resolve("sewerslvt").resolve("voice");
    private static final Audio audio = new Audio();
    private static List<String> lines;

    static void speak(String key, String text) {
        if (!Config.VOICE.get()) return;
        audio.gain = Config.VOICE_VOLUME.get();
        try {
            if (Files.isDirectory(DIR)) {
                try (Stream<Path> files = Files.list(DIR)) {
                    List<Path> own = files.filter(f -> {
                        String n = f.getFileName().toString().toLowerCase();
                        return n.startsWith(key) && n.endsWith(".ogg");
                    }).toList();
                    if (!own.isEmpty()) {
                        Path file = own.get(ThreadLocalRandom.current().nextInt(own.size()));
                        audio.play(() -> Files.readAllBytes(file));
                        return;
                    }
                }
            }
            if (lines == null) {
                try (var reader = new BufferedReader(new InputStreamReader(
                        Voice.class.getResourceAsStream("/assets/aicompanion/voice.txt"), StandardCharsets.UTF_8))) {
                    lines = reader.lines().toList();
                }
            }
            int best = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (text.startsWith(lines.get(i)) && (best < 0 || lines.get(i).length() > lines.get(best).length())) best = i;
            }
            if (best < 0) return;
            String clip = "/assets/aicompanion/voice/" + best + ".ogg";
            audio.play(() -> {
                try (InputStream in = Voice.class.getResourceAsStream(clip)) {
                    return in.readAllBytes();
                }
            });
        } catch (Exception ignored) {
        }
    }
}
