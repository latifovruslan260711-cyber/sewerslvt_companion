package com.example.aicompanion;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

class Island {
    static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + h, color);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, color);
        g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 3, x + 1, y + h - 3, color);
        g.fill(x + w - 1, y + 3, x + w, y + h - 3, color);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.ISLAND.get() || Music.current == null || mc.options.hideGui) return;
        var font = mc.font;
        int w = 160, x = g.guiWidth() - w - 6, y = 6;
        round(g, x, y, w, 34, 0xF00B0610);
        long t = System.currentTimeMillis();
        for (int i = 0; i < 4; i++) {
            int h = Music.on() ? 3 + (int) (7 * Math.abs(Math.sin(t / 170.0 + i * 1.7))) : 2;
            g.fill(x + 8 + i * 4, y + 17 - h, x + 10 + i * 4, y + 17, 0xFFC77DFF);
        }
        g.drawString(font, font.plainSubstrByWidth(Music.current.title(), w - 34), x + 28, y + 7, 0xFFFFFFFF);
        float length = Math.max(1, Music.audio.length), pos = Music.audio.position();
        g.fill(x + 8, y + 22, x + w - 8, y + 24, 0xFF3A2455);
        g.fill(x + 8, y + 22, x + 8 + (int) ((w - 16) * Math.min(1, pos / length)), y + 24, 0xFFC77DFF);
        String time = Music.audio.loading ? "загрузка..." : Music.time(pos) + " / " + Music.time(length);
        g.drawString(font, time, x + w - 8 - font.width(time), y + 25, 0xFFB9A3D6, false);
        g.drawString(font, font.plainSubstrByWidth(Music.current.artist(), w - 24 - font.width(time)), x + 8, y + 25,
                0xFFC77DFF, false);
    }
}
