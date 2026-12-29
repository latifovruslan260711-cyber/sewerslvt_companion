package com.example.aicompanion;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

// Свои записи голоса: config/sewerslvt/voice/hello*.ogg, ok*.ogg, done*.ogg
class Voice {
    static final Path DIR = FMLPaths.CONFIGDIR.get().resolve("sewerslvt").resolve("voice");
    private static final Audio audio = new Audio();

    static void speak(String key, String text) {
        if (!Config.VOICE.get()) return;
        try {
            Files.createDirectories(DIR);
            try (Stream<Path> files = Files.list(DIR)) {
                List<Path> found = files.filter(f -> {
                    String n = f.getFileName().toString().toLowerCase();
                    return n.startsWith(key) && n.endsWith(".ogg");
                }).toList();
                if (!found.isEmpty()) {
                    audio.play(found.get(ThreadLocalRandom.current().nextInt(found.size())));
                    later();
                    return;
                }
            }
        } catch (IOException ignored) {
        }
        if (Config.WINDOWS_VOICE.get()) windows(text);
    }

    // громкость выставляется после загрузки файла
    private static void later() {
        java.util.concurrent.CompletableFuture.delayedExecutor(200, java.util.concurrent.TimeUnit.MILLISECONDS)
                .execute(() -> net.minecraft.client.Minecraft.getInstance()
                        .execute(() -> audio.volume(Config.VOICE_VOLUME.get())));
    }

    private static void windows(String text) {
        if (!System.getProperty("os.name").startsWith("Windows")) return;
        try {
            ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "Add-Type -AssemblyName System.Speech;$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
                    + "$s.SelectVoiceByHints('Female');$s.Speak($env:SEWER_TEXT)");
            pb.environment().put("SEWER_TEXT", text);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (Exception ignored) {
        }
    }
}
