package com.example.aicompanion;

import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CompanionMenu extends AbstractContainerMenu {
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    final Companion companion;
    boolean showSlots; // слоты видны только на вкладке инвентаря

    private class Cell extends Slot {
        Cell(Container c, int index, int x, int y) { super(c, index, x, y); }

        @Override
        public boolean isActive() { return showSlots; }
    }

    public CompanionMenu(int id, Inventory player, Companion companion) {
        super(AiCompanion.MENU.get(), id);
        this.companion = companion;
        for (int i = 0; i < 27; i++) addSlot(new Cell(companion.inv, i, 12 + i % 9 * 18, 76 + i / 9 * 18));
        Container gear = new Gear();
        for (int i = 0; i < 6; i++) {
            EquipmentSlot type = GEAR[i];
            addSlot(new Cell(gear, i, 12 + i * 18 + (i > 3 ? 8 : 0), 50) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !type.isArmor() || stack.canEquip(type, companion);
                }

                @Override
                public int getMaxStackSize() { return type.isArmor() ? 1 : 64; }
            });
        }
        for (int i = 0; i < 27; i++) addSlot(new Cell(player, i + 9, 12 + i % 9 * 18, 144 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Cell(player, i, 12 + i * 18, 202));
    }

    // 0..99 задачи, 101..164 количество
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide || !player.getUUID().equals(companion.owner)) return false;
        if (id > 100 && id <= 164) companion.amount = id - 100;
        else if (id >= 0 && id < Task.values().length)
            companion.assign((net.minecraft.server.level.ServerPlayer) player, Task.values()[id]);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 33) {
            if (!moveItemStackTo(stack, 33, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 27, 31, false) && !moveItemStackTo(stack, 0, 27, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return companion.isAlive() && player.distanceToSqr(companion) < 400;
    }

    private class Gear implements Container {
        public int getContainerSize() { return 6; }
        public boolean isEmpty() {
            for (int i = 0; i < 6; i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }
        public ItemStack getItem(int i) { return companion.getItemBySlot(GEAR[i]); }
        public ItemStack removeItem(int i, int amount) { return getItem(i).split(amount); }
        public ItemStack removeItemNoUpdate(int i) {
            ItemStack s = getItem(i);
            setItem(i, ItemStack.EMPTY);
            return s;
        }
        public void setItem(int i, ItemStack s) { companion.setItemSlot(GEAR[i], s); }
        public void setChanged() {}
        public boolean stillValid(Player p) { return true; }
        public void clearContent() {
            for (int i = 0; i < 6; i++) setItem(i, ItemStack.EMPTY);
        }
    }
}
