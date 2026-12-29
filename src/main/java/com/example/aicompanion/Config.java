package com.example.aicompanion;

import net.neoforged.neoforge.common.ModConfigSpec;

class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue ISLAND = B.define("island", true);
    static final ModConfigSpec.BooleanValue HALO = B.define("halo", true);
    static final ModConfigSpec.BooleanValue VOICE = B.define("voice", true);
    static final ModConfigSpec.BooleanValue WINDOWS_VOICE = B.define("windowsVoice", false);
    static final ModConfigSpec.IntValue MUSIC_VOLUME = B.defineInRange("musicVolume", 60, 0, 100);
    static final ModConfigSpec.IntValue VOICE_VOLUME = B.defineInRange("voiceVolume", 100, 0, 100);
    static final ModConfigSpec SPEC = B.build();
}
