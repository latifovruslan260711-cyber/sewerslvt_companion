package com.example.aicompanion;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// slot: место кнопки в меню; target: тег или id блока
enum Task {
    COPPER(33, "Добыть медь", Items.RAW_COPPER, "#minecraft:copper_ores"),
    REDSTONE(34, "Добыть редстоун", Items.REDSTONE, "#minecraft:redstone_ores"),
    SAND(35, "Копать песок", Items.SAND, "#minecraft:sand"),
    FOLLOW(36, "Иди за мной", Items.LEAD, ""),
    STAY(37, "Стой тут", Items.OAK_FENCE, ""),
    WOOD(38, "Рубить дерево", Items.OAK_LOG, "#minecraft:logs"),
    STONE(39, "Добыть камень", Items.STONE, "#minecraft:base_stone_overworld"),
    COAL(40, "Добыть уголь", Items.COAL, "#minecraft:coal_ores"),
    IRON(41, "Добыть железо", Items.RAW_IRON, "#minecraft:iron_ores"),
    GOLD(42, "Добыть золото", Items.RAW_GOLD, "#minecraft:gold_ores"),
    DIAMOND(43, "Добыть алмазы", Items.DIAMOND, "#minecraft:diamond_ores"),
    FARM(44, "Собрать урожай", Items.WHEAT, ""),
    HUNT(45, "Охота", Items.BEEF, ""),
    KILL(46, "Бить мобов", Items.IRON_SWORD, ""),
    COLLECT(47, "Собрать вещи", Items.HOPPER, ""),
    GIVE(48, "Отдай всё", Items.CHEST, ""),
    HOUSE(49, "Построить дом 5x5", Items.OAK_DOOR, ""),
    WALL(50, "Построить стену", Items.BRICKS, ""),
    TOWER(51, "Построить башню", Items.STONE_BRICKS, ""),
    BRIDGE(52, "Построить мост", Items.OAK_SLAB, ""),
    PLATFORM(53, "Построить площадку", Items.SMOOTH_STONE, "");

    final int slot;
    final String title, target;
    final Item icon;

    Task(int slot, String title, Item icon, String target) {
        this.slot = slot;
        this.title = title;
        this.icon = icon;
        this.target = target;
    }

    boolean builds() {
        return ordinal() >= HOUSE.ordinal();
    }
}
