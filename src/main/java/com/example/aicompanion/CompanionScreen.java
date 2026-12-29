package com.example.aicompanion;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class CompanionScreen extends AbstractContainerScreen<CompanionMenu> {
    private static final int CARD = 0xFF261540, HOVER = 0xFF5B3590, ON = 0xFF6F3FB0, ACCENT = 0xFFC77DFF,
            TEXT = 0xFFF3E8FF, DIM = 0xFFA78BC9;
    private static final String[] TABS = {"Задачи", "Крафт", "Вещи", "Музыка", "О ней"};
    private static int tab = 0, category = 0, amount = 16;
    private static String album;

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final List<Hit> hits = new ArrayList<>();
    private EditBox taskSearch, musicSearch, craftSearch;
    private static int craftAmount = 1;
    private String notice = "";
    private int scroll;

    public CompanionScreen(CompanionMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 380;
        imageHeight = 232;
    }

    @Override
    protected void init() {
        super.init();
        taskSearch = box(38, "Поиск задачи...");
        musicSearch = box(8, "Поиск песни или альбома...");
        craftSearch = box(8, "Что скрафтить? Напиши название...");
        show(tab);
    }

    private EditBox box(int y, String hint) {
        EditBox box = new EditBox(font, leftPos + 90, topPos + y, 282, 14, Component.literal(hint));
        box.setHint(Component.literal(hint));
        box.setResponder(text -> scroll = 0);
        return addRenderableWidget(box);
    }

    private void show(int index) {
        tab = index;
        scroll = 0;
        menu.showSlots = index == 2;
        taskSearch.visible = index == 0;
        craftSearch.visible = index == 1;
        musicSearch.visible = index == 3;
        setFocused(null);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    // кнопка: рисуется и запоминается для клика
    private void button(GuiGraphics g, int x, int y, int w, int h, String text, boolean on, int mx, int my,
                        boolean center, Runnable action) {
        boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
        Island.round(g, x, y, w, h, over ? HOVER : on ? ON : CARD);
        String shown = font.plainSubstrByWidth(text, w - 6);
        g.drawString(font, shown, center ? x + (w - font.width(shown)) / 2 : x + 5, y + (h - 8) / 2, TEXT);
        hits.add(new Hit(x, y, w, h, action));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        hits.clear();
        int x = leftPos, y = topPos;
        Island.round(g, x - 2, y - 2, imageWidth + 4, imageHeight + 4, ACCENT);
        g.fillGradient(x, y, x + imageWidth, y + imageHeight, 0xFF22113D, 0xFF0E0719);
        g.fill(x, y, x + 84, y + imageHeight, 0xFF180C2C);
        g.drawString(font, "♡ sewerslvt", x + 10, y + 10, ACCENT);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(g, x + 6, y + 28 + i * 22, 72, 19, TABS[i], tab == i, mx, my, true, () -> show(index));
        }
        int line = y + 140;
        for (var part : font.split(Component.literal(menu.companion.status()), 72)) {
            g.drawString(font, part, x + 8, line, DIM);
            line += 10;
        }
        if (tab == 0) tasks(g, x, y, mx, my);
        else if (tab == 1) crafting(g, x, y, mx, my);
        else if (tab == 2) items(g, x, y, mx, my);
        else if (tab == 3) music(g, x, y, mx, my);
        else about(g, x, y, mx, my);
    }

    private void tasks(GuiGraphics g, int x, int y, int mx, int my) {
        for (int i = 0; i < Task.CATEGORIES.length; i++) {
            int index = i;
            button(g, x + 90 + i % 5 * 57, y + 6 + i / 5 * 15, 55, 13, Task.CATEGORIES[i], category == i, mx, my, true, () -> {
                category = index;
                scroll = 0;
                taskSearch.setValue("");
            });
        }
        String query = taskSearch.getValue().toLowerCase();
        List<Task> list = Task.ALL.stream().filter(t -> query.isEmpty() ? t.category() == category
                : t.title().toLowerCase().contains(query)).toList();
        scroll = Math.max(0, Math.min(scroll, (list.size() + 2) / 3 - 8));
        for (int i = scroll * 3; i < Math.min(list.size(), scroll * 3 + 24); i++) {
            Task t = list.get(i);
            int cx = x + 90 + (i - scroll * 3) % 3 * 95, cy = y + 56 + (i - scroll * 3) / 3 * 19;
            boolean over = mx >= cx && my >= cy && mx < cx + 93 && my < cy + 17;
            Island.round(g, cx, cy, 93, 17, over ? HOVER : CARD);
            g.renderItem(t.stack(), cx + 2, cy);
            g.drawString(font, font.plainSubstrByWidth(t.title(), 71), cx + 20, cy + 5, TEXT);
            hits.add(new Hit(cx, cy, 93, 17, () -> {
                PacketDistributor.sendToServer(new Net.Do(t.id(), amount));
                onClose();
            }));
            if (over && font.width(t.title()) > 71) setTooltipForNextRenderPass(Component.literal(t.title()));
        }
        g.drawString(font, "Сколько:", x + 90, y + 215, DIM);
        int[] counts = {8, 16, 32, 64};
        for (int i = 0; i < counts.length; i++) {
            int n = counts[i];
            button(g, x + 140 + i * 30, y + 212, 28, 14, "" + n, amount == n, mx, my, true, () -> amount = n);
        }
        g.drawString(font, "всего: " + Task.ALL.size(), x + 310, y + 215, DIM);
    }

    private void items(GuiGraphics g, int x, int y, int mx, int my) {
        g.drawString(font, "Броня и руки", x + 96, y + 12, ACCENT);
        g.drawString(font, "Твой инвентарь", x + 96, y + 122, ACCENT);
        preview(g, x + 266, y + 12, x + 372, y + 210, 70, mx, my);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF6F3FB0);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, CARD);
        }
    }

    private void crafting(GuiGraphics g, int x, int y, int mx, int my) {
        List<ItemStack> list = ItemSearch.craftable(craftSearch.getValue());
        int cols = 14, rows = 9;
        scroll = Math.max(0, Math.min(scroll, (list.size() + cols - 1) / cols - rows));
        for (int i = scroll * cols; i < Math.min(list.size(), (scroll + rows) * cols); i++) {
            ItemStack stack = list.get(i);
            int cx = x + 91 + (i - scroll * cols) % cols * 20, cy = y + 27 + (i - scroll * cols) / cols * 20;
            boolean over = mx >= cx && my >= cy && mx < cx + 19 && my < cy + 19;
            Island.round(g, cx, cy, 19, 19, over ? HOVER : CARD);
            g.renderItem(stack, cx + 1, cy + 1);
            if (over) setTooltipForNextRenderPass(stack.getHoverName());
            hits.add(new Hit(cx, cy, 19, 19, () -> {
                PacketDistributor.sendToServer(new Net.Craft(ItemSearch.id(stack), craftAmount));
                onClose();
            }));
        }
        g.drawString(font, "Сколько:", x + 90, y + 215, DIM);
        int[] counts = {1, 4, 16, 64};
        for (int i = 0; i < counts.length; i++) {
            int n = counts[i];
            button(g, x + 140 + i * 30, y + 212, 28, 14, "" + n, craftAmount == n, mx, my, true, () -> craftAmount = n);
        }
    }

    @Override
    public void onFilesDrop(List<java.nio.file.Path> paths) {
        notice = "Добавлено: " + Music.importFiles(paths, album);
    }

    private void cover(GuiGraphics g, String name, int x, int y, int size) {
        var texture = Covers.get(name);
        if (texture != null) {
            g.blit(texture, x, y, size, size, 0, 0, 256, 256, 256, 256);
        } else {
            int hue = 0xFF000000 | ((name.hashCode() & 0x5F3F7F) + 0x301850);
            g.fillGradient(x, y, x + size, y + size, hue, 0xFF12081F);
            g.drawString(font, "♪", x + size / 2 - 2, y + size / 2 - 4, TEXT);
        }
    }

    private void music(GuiGraphics g, int x, int y, int mx, int my) {
        String query = musicSearch.getValue().toLowerCase();
        List<String> names = new ArrayList<>(List.of(Music.ALBUMS));
        for (Music.Track t : Music.tracks) if (!names.contains(t.album())) names.add(t.album());
        if (query.isEmpty() && album == null) {
            scroll = Math.max(0, Math.min(scroll, (names.size() + 3) / 4 - 2));
            for (int i = scroll * 4; i < Math.min(names.size(), scroll * 4 + 8); i++) {
                String name = names.get(i);
                int cx = x + 90 + (i - scroll * 4) % 4 * 71, cy = y + 26 + (i - scroll * 4) / 4 * 80;
                boolean over = mx >= cx && my >= cy && mx < cx + 69 && my < cy + 78;
                Island.round(g, cx, cy, 69, 78, over ? HOVER : CARD);
                cover(g, name, cx + 5, cy + 4, 59);
                long count = Music.tracks.stream().filter(t -> t.album().equals(name)).count();
                String label = count + " | " + name;
                g.drawString(font, font.plainSubstrByWidth(label, 63), cx + 3, cy + 67, TEXT, false);
                if (over) setTooltipForNextRenderPass(Component.literal(name));
                hits.add(new Hit(cx, cy, 69, 78, () -> {
                    album = name;
                    scroll = 0;
                }));
            }
        } else {
            List<Music.Track> found = Music.tracks.stream().filter(t -> query.isEmpty() ? t.album().equals(album)
                    : (t.title() + " " + t.album()).toLowerCase().contains(query)).toList();
            button(g, x + 90, y + 26, 282, 15, "< Все альбомы", false, mx, my, false, () -> {
                album = null;
                scroll = 0;
                musicSearch.setValue("");
            });
            scroll = Math.max(0, Math.min(scroll, found.size() - 9));
            if (!found.isEmpty()) cover(g, found.get(Math.min(scroll, found.size() - 1)).album(), x + 90, y + 44, 64);
            for (int i = scroll; i < Math.min(found.size(), scroll + 9); i++) {
                Music.Track t = found.get(i);
                button(g, x + 158, y + 43 + (i - scroll) * 16, 214, 15, t.title(), t.equals(Music.current), mx, my,
                        false, () -> Music.play(t, found));
            }
            if (found.isEmpty()) g.drawString(font, "Перетащи сюда .zip или .ogg", x + 92, y + 120, DIM);
        }
        if (!notice.isEmpty()) g.drawString(font, notice, x + 6, y + 218, DIM);

        float length = Math.max(1, Music.audio.length);
        g.fill(x + 90, y + 193, x + 372, y + 197, CARD);
        if (Music.current != null) g.fill(x + 90, y + 193, x + 90 + (int) (282 * Math.min(1, Music.audio.position() / length)), y + 197, ACCENT);
        hits.add(new Hit(x + 90, y + 190, 282, 10, () -> Music.audio.seek(
                (float) ((minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth() - x - 90) / 282))));
        control(g, x + 90, y, 24, "<<", mx, my, () -> Music.skip(-1));
        control(g, x + 116, y, 30, Music.on() ? "||" : ">", mx, my, () -> Music.audio.toggle());
        control(g, x + 148, y, 24, ">>", mx, my, () -> Music.skip(1));
        control(g, x + 174, y, 22, "■", mx, my, Music::stop);
        control(g, x + 204, y, 18, "-", mx, my, () -> volume(-10));
        g.drawString(font, Config.MUSIC_VOLUME.get() + "%", x + 226, y + 210, TEXT);
        control(g, x + 252, y, 18, "+", mx, my, () -> volume(10));
        control(g, x + 278, y, 46, "Папка", mx, my, () -> Util.getPlatform().openFile(Music.DIR.toFile()));
        control(g, x + 326, y, 46, "Обновить", mx, my, () -> {
            Music.scan();
            Covers.clear();
        });
    }

    private void control(GuiGraphics g, int bx, int y, int w, String text, int mx, int my, Runnable action) {
        button(g, bx, y + 206, w, 16, text, false, mx, my, true, action);
    }

    private void volume(int step) {
        Config.MUSIC_VOLUME.set(Math.max(0, Math.min(100, Config.MUSIC_VOLUME.get() + step)));
        Config.SPEC.save();
    }

    private void about(GuiGraphics g, int x, int y, int mx, int my) {
        var c = menu.companion;
        preview(g, x + 90, y + 10, x + 190, y + 222, 75, mx, my);
        bar(g, x + 200, y + 24, "Здоровье " + (int) Math.ceil(c.getHealth()) + "/20", c.getHealth() / 20, 0xFFFF5C8A);
        bar(g, x + 200, y + 54, "Сытость " + c.food() + "/20", c.food() / 20f, 0xFFFFB35C);
        bar(g, x + 200, y + 84, "Броня " + c.getArmorValue() + "/20", c.getArmorValue() / 20f, 0xFF7FC8FF);
        toggle(g, x, y + 118, "Голос", Config.VOICE, mx, my);
        toggle(g, x, y + 136, "Остров", Config.ISLAND, mx, my);
        toggle(g, x, y + 154, "Венок", Config.HALO, mx, my);
        button(g, x + 200, y + 172, 172, 16, "Папка голоса", false, mx, my, true, () -> {
            Voice.DIR.toFile().mkdirs();
            Util.getPlatform().openFile(Voice.DIR.toFile());
        });
        g.drawString(font, "В чате: сруби дуб 10", x + 200, y + 198, DIM);
        g.drawString(font, "и построй дом", x + 200, y + 209, DIM);
    }

    private void toggle(GuiGraphics g, int x, int y, String name,
                        net.neoforged.neoforge.common.ModConfigSpec.BooleanValue value, int mx, int my) {
        button(g, x + 200, y, 172, 16, name + ": " + (value.get() ? "вкл" : "выкл"), value.get(), mx, my, true, () -> {
            value.set(!value.get());
            Config.SPEC.save();
        });
    }

    private void bar(GuiGraphics g, int x, int y, String text, float part, int color) {
        g.drawString(font, text, x, y, TEXT);
        Island.round(g, x, y + 11, 172, 8, CARD);
        if (part > 0) g.fill(x + 1, y + 12, x + 1 + (int) (170 * Math.min(1, part)), y + 18, color);
    }

    private void preview(GuiGraphics g, int x1, int y1, int x2, int y2, int size, int mx, int my) {
        Island.round(g, x1, y1, x2 - x1, y2 - y1, CARD);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, size, 0.0625f, mx, my, menu.companion);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Hit h : List.copyOf(hits)) {
                if (mx >= h.x() && my >= h.y() && mx < h.x() + h.w() && my < h.y() + h.h()) {
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f));
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, scroll - (int) Math.signum(sy));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        EditBox box = tab == 0 ? taskSearch : tab == 1 ? craftSearch : tab == 3 ? musicSearch : null;
        // пока печатаешь в поиске, клавиша E не закрывает окно
        if (key != 256 && box != null && box.isFocused()) {
            box.keyPressed(key, scan, modifiers);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
