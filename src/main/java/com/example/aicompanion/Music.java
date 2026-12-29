package com.example.aicompanion;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

class Music {
    record Track(String title, String album, Path file) {}

    static final Path DIR = FMLPaths.CONFIGDIR.get().resolve("sewerslvt").resolve("music");
    static final String[] ALBUMS = {
            "Draining Love Story (In The Eyes Of Cynthoni)", "SMOKE IT TO THE BUTT",
            "Sewerslvt Presents Cynthoni, Pt. 2", "Sewerslvt Presents Cynthoni, Pt. 1",
            "we had good times together, don't forget that", "suffering from melancholia",
            "if you're out there i miss you", "Skitzofrenia Simulation", "The World Is Fvcked", "Cyberia Lyr1+2=3",
            "Sewer Idol Project", "IRLY", "Worthlessness Selected", "Draining Love Story", "infatuation",
            "Drowning in the Sewer", "Selected Sewer Works (2017-19)", "Starving Slvts Always Get Their Fix",
            "Child Sacrifice", "Sewer Slvt", "Interdimensional Snuff Films", "It Just Gets Worse",
            "Don't Be Afraid of Dying"};

    static final List<Track> tracks = new ArrayList<>();
    static final Audio audio = new Audio();
    static Track current;
    private static List<Track> queue = List.of();
    private static boolean started;

    static void scan() {
        tracks.clear();
        try {
            for (String album : ALBUMS) Files.createDirectories(DIR.resolve(album));
            try (Stream<Path> files = Files.walk(DIR, 3)) {
                files.filter(f -> f.getFileName().toString().toLowerCase().endsWith(".ogg")).sorted().forEach(f -> {
                    String name = f.getFileName().toString();
                    String album = f.getParent().equals(DIR) ? "Разное" : f.getParent().getFileName().toString();
                    tracks.add(new Track(name.substring(0, name.length() - 4), album, f));
                });
            }
        } catch (IOException ignored) {
        }
    }

    static void play(Track track, List<Track> list) {
        queue = List.copyOf(list);
        current = track;
        started = false;
        audio.play(track.file());
    }

    static void skip(int step) {
        if (current == null || queue.isEmpty()) return;
        int i = Math.floorMod(queue.indexOf(current) + step, queue.size());
        play(queue.get(i), queue);
    }

    static void stop() {
        audio.stop();
        current = null;
    }

    // играет ли музыка прямо сейчас
    static boolean on() {
        return current != null && audio.playing();
    }

    static void tick() {
        if (current == null || audio.loading) return;
        if (audio.failed) {
            stop();
        } else if (audio.playing()) {
            started = true;
            audio.volume(Config.MUSIC_VOLUME.get());
            Minecraft.getInstance().getMusicManager().stopPlaying();
        } else if (!audio.paused() && started) {
            skip(1);
        }
    }

    static String time(float seconds) {
        return String.format("%d:%02d", (int) seconds / 60, (int) seconds % 60);
    }
}
