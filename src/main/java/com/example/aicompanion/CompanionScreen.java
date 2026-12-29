package com.example.aicompanion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class CompanionScreen extends AbstractContainerScreen<CompanionMenu> {
    private static final int PANEL = 0xFF2A1745, LIGHT = 0xFF4A2A75, ACCENT = 0xFFC77DFF, TEXT = 0xFFF3E8FF;
    private static final int[] AMOUNTS = {8, 16, 32, 64};
    private static final String[] TABS = {"Задачи", "Инвентарь", "О ней"};
    private static int tab = 0, amount = 1;
    private final List<List<Flat>> pages = new ArrayList<>();

    public CompanionScreen(CompanionMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 300;
        imageHeight = 228;
    }

    @Override
    protected void init() {
        super.init();
        pages.clear();
        for (int i = 0; i < TABS.length; i++) pages.add(new ArrayList<>());
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            addRenderableWidget(new Flat(leftPos + 8 + i * 96, topPos + 22, 92, 16, TABS[i], null,
                    () -> show(index), () -> tab == index));
        }
        for (Task t : Task.values()) {
            int i = t.ordinal();
            page(0, new Flat(leftPos + 8 + i % 3 * 96, topPos + 43 + i / 3 * 18, 92, 16, t.title,
                    new ItemStack(t.icon), () -> {
                click(101 + AMOUNTS[amount] - 1);
                click(t.ordinal());
                onClose();
            }, () -> false));
        }
        for (int i = 0; i < AMOUNTS.length; i++) {
            int index = i;
            page(0, new Flat(leftPos + 90 + i * 38, topPos + 208, 34, 16, "" + AMOUNTS[i], null,
                    () -> amount = index, () -> amount == index));
        }
        page(2, new Flat(leftPos + 130, topPos + 196, 160, 20, "Голос: вкл / выкл", null,
                () -> Voice.enabled = !Voice.enabled, () -> Voice.enabled));
        show(tab);
    }

    private void page(int index, Flat button) {
        pages.get(index).add(button);
        addRenderableWidget(button);
    }

    private void show(int index) {
        tab = index;
        menu.showSlots = index == 1;
        for (int i = 0; i < pages.size(); i++) {
            for (Flat b : pages.get(i)) b.visible = i == index;
        }
    }

    private void click(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x - 2, y - 2, x + imageWidth + 2, y + imageHeight + 2, ACCENT);
        g.fillGradient(x, y, x + imageWidth, y + imageHeight, 0xFF2D1552, 0xFF12081F);
        g.fill(x, y, x + imageWidth, y + 19, LIGHT);
        if (tab == 1) {
            preview(g, x + 182, y + 46, x + 292, y + 220, 70, mouseX, mouseY);
            for (Slot s : menu.slots) {
                g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF8350B5);
                g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, PANEL);
            }
        } else if (tab == 2) {
            preview(g, x + 10, y + 46, x + 118, y + 220, 70, mouseX, mouseY);
            var c = menu.companion;
            bar(g, x + 130, y + 62, c.getHealth() / c.getMaxHealth(), 0xFFFF5C8A);
            bar(g, x + 130, y + 92, c.food() / 20f, 0xFFFFB35C);
            bar(g, x + 130, y + 122, c.getArmorValue() / 20f, 0xFF7FC8FF);
        }
    }

    private void preview(GuiGraphics g, int x1, int y1, int x2, int y2, int size, int mouseX, int mouseY) {
        g.fill(x1, y1, x2, y2, PANEL);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, size, 0.0625f, mouseX, mouseY, menu.companion);
    }

    private void bar(GuiGraphics g, int x, int y, float part, int color) {
        g.fill(x, y, x + 160, y + 10, PANEL);
        g.fill(x, y, x + (int) (160 * Math.min(1, part)), y + 10, color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        var c = menu.companion;
        g.drawString(font, "♡ sewerslvt", 8, 6, TEXT);
        g.drawString(font, c.status(), imageWidth - 8 - font.width(c.status()), 6, ACCENT);
        if (tab == 0) {
            g.drawString(font, "Сколько:", 40, 212, TEXT);
        } else if (tab == 1) {
            g.drawString(font, "Броня и руки", 12, 40, ACCENT);
            g.drawString(font, "Твои вещи", 12, 133, ACCENT);
        } else {
            g.drawString(font, "Здоровье " + (int) Math.ceil(c.getHealth()) + "/20", 130, 50, TEXT);
            g.drawString(font, "Сытость " + c.food() + "/20", 130, 80, TEXT);
            g.drawString(font, "Броня " + c.getArmorValue() + "/20", 130, 110, TEXT);
            g.drawString(font, "Напиши в чат:", 130, 142, ACCENT);
            g.drawString(font, "сруби дерево 10", 130, 154, TEXT);
            g.drawString(font, "построй дом", 130, 166, TEXT);
            g.drawString(font, "иди за мной", 130, 178, TEXT);
        }
    }

    private class Flat extends AbstractButton {
        private final ItemStack icon;
        private final Runnable action;
        private final java.util.function.BooleanSupplier selected;

        Flat(int x, int y, int w, int h, String text, ItemStack icon, Runnable action,
             java.util.function.BooleanSupplier selected) {
            super(x, y, w, h, Component.literal(text));
            this.icon = icon;
            this.action = action;
            this.selected = selected;
        }

        @Override
        public void onPress() { action.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean on = selected.getAsBoolean();
            g.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? 0xFF6E3FA8 : on ? LIGHT : PANEL);
            g.fill(getX(), getY() + height - 2, getX() + width, getY() + height, on || isHovered() ? ACCENT : LIGHT);
            if (icon != null) g.renderItem(icon, getX() + 3, getY());
            int textX = icon == null ? getX() + (width - font.width(getMessage())) / 2 : getX() + 23;
            g.drawString(font, getMessage(), textX, getY() + (height - 8) / 2, TEXT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
