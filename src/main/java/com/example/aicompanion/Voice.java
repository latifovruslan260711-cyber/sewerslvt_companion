package com.example.aicompanion;

// Озвучка через встроенный синтезатор Windows. Текст передаётся переменной окружения.
class Voice {
    static boolean enabled = true;

    private static final String SCRIPT = "Add-Type -AssemblyName System.Speech;"
            + "$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
            + "$v=$s.GetInstalledVoices()|%{$_.VoiceInfo}|?{$_.Culture.Name -eq 'ru-RU' -and $_.Gender -eq 'Female'}|select -First 1;"
            + "if($v){$s.SelectVoice($v.Name)}else{$s.SelectVoiceByHints('Female')};"
            + "$t=[Security.SecurityElement]::Escape($env:SEWER_TEXT);"
            + "$q=[char]34;"
            + "$s.SpeakSsml('<speak version='+$q+'1.0'+$q+' xml:lang='+$q+'ru-RU'+$q+'><prosody pitch='+$q+'+25%'+$q+'>'+$t+'</prosody></speak>')";

    static void speak(String text) {
        if (!enabled || !System.getProperty("os.name").startsWith("Windows")) return;
        try {
            ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", SCRIPT);
            pb.environment().put("SEWER_TEXT", text);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (Exception ignored) {
        }
    }
}
