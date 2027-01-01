package com.example.aicompanion;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

class Music {
    record Track(int number, String artist, String title, String album, Path file) {}

    private static final Pattern NUMBERED = Pattern.compile("^(\\d{1,3})(?:\\s*[.)_-]\\s*|\\s+)(.+)$");

    // "14. Автор - Песня" или "Автор - Альбом - 14 Песня" -> номер, автор и название отдельно
    private static Track parse(String file, String album, Path path) {
        String name = file.substring(0, file.length() - 4).replace('_', ' ').trim();
        int number = 999;
        var start = NUMBERED.matcher(name);
        if (start.matches()) {
            number = Integer.parseInt(start.group(1));
            name = start.group(2);
        }
        String[] parts = name.split("\\s+[-–—]\\s+");
        String artist = "Sewerslvt", title = name;
        if (parts.length > 1) {
            artist = parts[0];
            var last = NUMBERED.matcher(parts[parts.length - 1]);
            if (number == 999 && last.matches()) {
                number = Integer.parseInt(last.group(1));
                title = last.group(2);
            } else {
                title = String.join(" - ", Arrays.copyOfRange(parts, 1, parts.length));
            }
        }
        return new Track(number, artist, title, album, path);
    }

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

    // zip-архивы, положенные прямо в папку музыки, распаковываются сами
    private static void unpack() {
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path zip : files.filter(f -> f.toString().toLowerCase().endsWith(".zip")).toList()) {
                if (importFiles(List.of(zip), null) > 0) Files.move(zip, Path.of(zip + ".done"), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {
        }
    }

    static void refresh() {
        if (Files.isDirectory(DIR)) unpack();
        scan();
    }

    static void scan() {
        tracks.clear();
        try {
            for (String album : ALBUMS) Files.createDirectories(DIR.resolve(album));
            try (Stream<Path> files = Files.walk(DIR, 3)) {
                files.filter(f -> f.getFileName().toString().toLowerCase().matches(".*\\.(ogg|mp3)")).sorted().forEach(f -> {
                    String name = f.getFileName().toString();
                    String album = f.getParent().equals(DIR) ? "Разное" : f.getParent().getFileName().toString();
                    tracks.add(parse(name, album, f));
                });
            }
        } catch (IOException ignored) {
        }
        // по альбомам, внутри альбома по номеру
        tracks.sort(Comparator.comparing(Track::album).thenComparingInt(Track::number).thenComparing(Track::title));
    }

    static void play(Track track, List<Track> list) {
        queue = List.copyOf(list);
        current = track;
        started = false;
        audio.gain = Config.MUSIC_VOLUME.get();
        audio.play(() -> Files.readAllBytes(track.file()));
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

    private static String plain(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    // перетащенные в окно .ogg и .zip раскладываются по альбомам; возвращает число песен
    static int importFiles(List<Path> paths, String openAlbum) {
        int added = 0;
        for (Path path : paths) {
            String name = path.getFileName().toString(), lower = name.toLowerCase();
            try {
                if (lower.endsWith(".ogg") || lower.endsWith(".mp3")) {
                    Path dir = openAlbum == null || openAlbum.equals("Разное") ? DIR : DIR.resolve(openAlbum);
                    Files.copy(path, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                    added++;
                } else if (lower.endsWith(".zip")) {
                    String album = Arrays.stream(ALBUMS).filter(a -> plain(name).contains(plain(a)))
                            .max(Comparator.comparingInt(String::length))
                            .orElse(name.substring(0, name.length() - 4));
                    Path dir = Files.createDirectories(DIR.resolve(album));
                    try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(path))) {
                        for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                            String file = e.getName().substring(e.getName().lastIndexOf('/') + 1);
                            String f = file.toLowerCase();
                            boolean song = f.endsWith(".ogg") || f.endsWith(".mp3"), image = f.matches(".*\\.(png|jpe?g)");
                            if (e.isDirectory() || !(song || image)) continue;
                            if (image) file = "cover" + f.substring(f.lastIndexOf('.'));
                            Files.copy(zip, dir.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                            if (song) added++;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        scan();
        Covers.clear();
        return added;
    }

    static String time(float seconds) {
        return String.format("%d:%02d", (int) seconds / 60, (int) seconds % 60);
    }
}
