package com.example.aicompanion;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
    private static final String[] TABS = {"Задачи", "Крафт", "Инвентарь", "Музыка", "О ней"};
    private static int tab = 0, category = 0, amount = 16;
    private static String album;

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final List<Hit> hits = new ArrayList<>();
    private EditBox taskSearch, musicSearch, craftSearch;
    private static final String[] GROUPS = {"Всё", "Инструм.", "Бой", "Блоки", "Еда", "Разное"};
    private static int group = 0, design = 0, color = 0;
    private float spin;
    private List<Builds.Part> preview = List.of();
    private String previewArg = "";
    private String notice = "";
    private int scroll;

    public CompanionScreen(CompanionMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 420;
        imageHeight = 240;
    }

    @Override
    protected void init() {
        super.init();
        taskSearch = box(6, "Поиск задачи...");
        taskSearch.setX(leftPos + 156);
        taskSearch.setWidth(256);
        craftSearch = box(8, "Что скрафтить? Напиши название...");
        craftSearch.setX(leftPos + 92);
        craftSearch.setWidth(320);
        musicSearch = box(8, "Поиск песни или альбома...");
        musicSearch.setX(leftPos + 110);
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
            button(g, x + 6, y + 28 + i * 21, 72, 19, TABS[i], tab == i, mx, my, true, () -> show(index));
        }
        int line = y + 140;
        for (var part : font.split(Component.literal(menu.companion.status()), 72)) {
            g.drawString(font, part, x + 8, line, DIM);
            line += 10;
        }
        if (tab == 0) tasks(g, x, y, mx, my);
        else if (tab == 1) crafting(g, x, y, mx, my);
        else if (tab == 2) items(g, x, y, mx, my);
        else if (tab == 3) music(g, x + 20, y, mx, my);
        else about(g, x + 20, y, mx, my);
    }

    private void counts(GuiGraphics g, int x, int y, int mx, int my) {
        g.drawString(font, "Сколько:", x + 92, y + 225, DIM);
        int[] counts = {1, 8, 16, 32, 64};
        for (int i = 0; i < counts.length; i++) {
            int n = counts[i];
            button(g, x + 142 + i * 28, y + 222, 26, 14, "" + n, amount == n, mx, my, true, () -> amount = n);
        }
    }

    // категории столбиком слева, задачи в два столбца
    private void tasks(GuiGraphics g, int x, int y, int mx, int my) {
        for (int i = 0; i < Task.CATEGORIES.length; i++) {
            int index = i;
            button(g, x + 90, y + 6 + i * 17, 62, 15, Task.CATEGORIES[i], category == i, mx, my, false, () -> {
                category = index;
                scroll = 0;
                taskSearch.setValue("");
            });
        }
        String query = taskSearch.getValue().toLowerCase().replace('ё', 'е');
        if (query.isEmpty() && category == Task.CATEGORIES.length - 1) {
            builds(g, x, y, mx, my);
            return;
        }
        List<Task> list = Task.ALL.stream().filter(t -> query.isEmpty() ? t.category() == category
                : t.title().toLowerCase().replace('ё', 'е').contains(query)).toList();
        scroll = Math.max(0, Math.min(scroll, (list.size() + 1) / 2 - 9));
        for (int i = scroll * 2; i < Math.min(list.size(), scroll * 2 + 18); i++) {
            Task t = list.get(i);
            int cx = x + 156 + (i - scroll * 2) % 2 * 129, cy = y + 24 + (i - scroll * 2) / 2 * 21;
            boolean over = mx >= cx && my >= cy && mx < cx + 127 && my < cy + 19;
            Island.round(g, cx, cy, 127, 19, over ? HOVER : CARD);
            g.renderItem(t.stack(), cx + 3, cy + 1);
            g.drawString(font, font.plainSubstrByWidth(t.title(), 102), cx + 23, cy + 6, TEXT);
            hits.add(new Hit(cx, cy, 127, 19, () -> {
                PacketDistributor.sendToServer(new Net.Do(t.id(), amount));
                onClose();
            }));
            if (over && font.width(t.title()) > 102) setTooltipForNextRenderPass(Component.literal(t.title()));
        }
        counts(g, x, y, mx, my);
    }

    private void crafting(GuiGraphics g, int x, int y, int mx, int my) {
        for (int i = 0; i < GROUPS.length; i++) {
            int index = i;
            button(g, x + 92 + i * 54, y + 26, 52, 14, GROUPS[i], group == i, mx, my, true, () -> {
                group = index;
                scroll = 0;
            });
        }
        String query = craftSearch.getValue();
        List<ItemStack> list = ItemSearch.craftable(query).stream()
                .filter(s -> !query.isEmpty() || group == 0 || ItemSearch.group(s) == group - 1).toList();
        int cols = 16, rows = 8;
        scroll = Math.max(0, Math.min(scroll, (list.size() + cols - 1) / cols - rows));
        for (int i = scroll * cols; i < Math.min(list.size(), (scroll + rows) * cols); i++) {
            ItemStack stack = list.get(i);
            int cx = x + 92 + (i - scroll * cols) % cols * 20, cy = y + 45 + (i - scroll * cols) / cols * 21;
            boolean over = mx >= cx && my >= cy && mx < cx + 19 && my < cy + 20;
            Island.round(g, cx, cy, 19, 20, over ? HOVER : CARD);
            g.renderItem(stack, cx + 1, cy + 2);
            if (over) {
                setTooltipForNextRenderPass(font.split(stack.getHoverName().copy()
                        .append(Component.literal("\n" + ItemSearch.ingredients(stack.getItem()))), 180));
            }
            hits.add(new Hit(cx, cy, 19, 20, () -> {
                PacketDistributor.sendToServer(new Net.Talk("скрафти " + amount, ItemSearch.id(stack)));
                onClose();
            }));
        }
        if (list.isEmpty()) g.drawString(font, "Ничего не нашлось.", x + 200, y + 110, DIM);
        counts(g, x, y, mx, my);
    }

    // постройки: список, материал, вращающаяся 3D-модель и нужные блоки
    private void builds(GuiGraphics g, int x, int y, int mx, int my) {
        int total = Builds.DESIGNS.length;
        scroll = Math.max(0, Math.min(scroll, total - 14));
        for (int i = scroll; i < Math.min(total, scroll + 14); i++) {
            int index = i;
            button(g, x + 156, y + 24 + (i - scroll) * 15, 96, 14, Builds.DESIGNS[i].title(), design == i, mx, my, false,
                    () -> design = index);
        }
        Builds.Design d = Builds.DESIGNS[design];
        String arg = d.key() + "," + (d.colored() ? color : 0);
        if (!arg.equals(previewArg)) {
            previewArg = arg;
            preview = Builds.parts(arg, BlockPos.ZERO, Direction.SOUTH).stream().filter(part -> !part.state().isAir()).toList();
        }
        Island.round(g, x + 256, y + 24, 158, 122, CARD);
        model(g, x + 256, y + 24, x + 414, y + 146);
        if (d.colored()) {
            for (int i = 0; i < Builds.PALETTES.length; i++) {
                int index = i, cx = x + 256 + i * 20, cy = y + 149;
                Island.round(g, cx, cy, 18, 18, color == i ? ON : CARD);
                g.renderItem(new ItemStack(Builds.PALETTES[i].wall()), cx + 1, cy + 1);
                hits.add(new Hit(cx, cy, 18, 18, () -> color = index));
                if (mx >= cx && my >= cy && mx < cx + 18 && my < cy + 18)
                    setTooltipForNextRenderPass(Component.literal(Builds.PALETTES[i].name()));
            }
        }
        int i = 0;
        for (var entry : Builds.materials(preview).entrySet()) {
            if (i >= 14) break;
            int have = 0;
            for (int slot = 0; slot < 27; slot++) {
                ItemStack s = menu.slots.get(slot).getItem();
                if (s.is(entry.getKey())) have += s.getCount();
            }
            int cx = x + 256 + i % 7 * 22, cy = y + 170 + i / 7 * 26;
            ItemStack icon = new ItemStack(entry.getKey());
            g.renderItem(icon, cx + 3, cy);
            String need = "" + entry.getValue();
            g.drawString(font, need, cx + 11 - font.width(need) / 2, cy + 16, have >= entry.getValue() ? 0xFF7CFF9B : 0xFFFF8AA8);
            if (mx >= cx && my >= cy && mx < cx + 22 && my < cy + 25)
                setTooltipForNextRenderPass(icon.getHoverName().copy().append(": есть " + have + " из " + need));
            i++;
        }
        button(g, x + 256, y + 222, 158, 15, "Построить", true, mx, my, true, () -> Task.ALL.stream()
                .filter(t -> t.arg().equals(arg)).findFirst().ifPresent(t -> {
                    PacketDistributor.sendToServer(new Net.Do(t.id(), 1));
                    onClose();
                }));
    }

    private void model(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int minX = 999, minY = 999, minZ = 999, maxX = -999, maxY = -999, maxZ = -999;
        for (var part : preview) {
            BlockPos b = part.pos();
            minX = Math.min(minX, b.getX());
            maxX = Math.max(maxX, b.getX());
            minY = Math.min(minY, b.getY());
            maxY = Math.max(maxY, b.getY());
            minZ = Math.min(minZ, b.getZ());
            maxZ = Math.max(maxZ, b.getZ());
        }
        float width = maxX - minX + 1, height = maxY - minY + 1, depth = maxZ - minZ + 1;
        float across = (float) Math.sqrt(width * width + depth * depth);
        float scale = Math.min((x2 - x1 - 8) / across, (y2 - y1 - 8) / (height * 0.87f + across * 0.5f));
        g.enableScissor(x1, y1, x2, y2);
        var pose = g.pose();
        pose.pushPose();
        pose.translate((x1 + x2) / 2f, (y1 + y2) / 2f, 300);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(30));
        pose.mulPose(Axis.YP.rotationDegrees(spin + (System.currentTimeMillis() % 16000) / 16000f * 360));
        pose.translate(-(minX + maxX + 1) / 2f, -(minY + maxY + 1) / 2f, -(minZ + maxZ + 1) / 2f);
        Lighting.setupFor3DItems();
        var blocks = minecraft.getBlockRenderer();
        for (var part : preview) {
            pose.pushPose();
            pose.translate(part.pos().getX(), part.pos().getY(), part.pos().getZ());
            blocks.renderSingleBlock(part.state(), pose, g.bufferSource(), 0xF000F0, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        g.flush();
        pose.popPose();
        g.disableScissor();
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (tab == 0 && mx > leftPos + 256 && my < topPos + 146) {
            spin += (float) dx * 2;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    private void items(GuiGraphics g, int x, int y, int mx, int my) {
        g.drawString(font, "Броня и руки", x + 96, y + 12, ACCENT);
        g.drawString(font, "Твой инвентарь", x + 96, y + 122, ACCENT);
        preview(g, x + 270, y + 12, x + 410, y + 228, 80, mx, my);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF6F3FB0);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, CARD);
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
                    : (t.artist() + " " + t.title() + " " + t.album()).toLowerCase().contains(query)).toList();
            button(g, x + 90, y + 26, 282, 15, "< Все альбомы", false, mx, my, false, () -> {
                album = null;
                scroll = 0;
                musicSearch.setValue("");
            });
            scroll = Math.max(0, Math.min(scroll, found.size() - 9));
            if (!found.isEmpty()) cover(g, found.get(Math.min(scroll, found.size() - 1)).album(), x + 90, y + 44, 64);
            for (int i = scroll; i < Math.min(found.size(), scroll + 9); i++) {
                Music.Track t = found.get(i);
                int row = y + 43 + (i - scroll) * 16;
                button(g, x + 158, row, 214, 15, "", t.equals(Music.current), mx, my, false, () -> Music.play(t, found));
                String artist = font.plainSubstrByWidth(t.artist(), 60);
                g.drawString(font, font.plainSubstrByWidth(t.title(), 198 - font.width(artist)), x + 163, row + 4, TEXT);
                g.drawString(font, artist, x + 368 - font.width(artist), row + 4, DIM);
            }
            if (found.isEmpty()) g.drawString(font, "Перетащи сюда .zip, .mp3 или .ogg", x + 92, y + 120, DIM);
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
            Music.refresh();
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
        g.drawString(font, "В чате: дай факелы", x + 200, y + 198, DIM);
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
