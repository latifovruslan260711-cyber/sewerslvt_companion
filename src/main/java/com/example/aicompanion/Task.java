package com.example.aicompanion;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// words: по каким словам в чате узнаётся задача; постройки стоят первыми
enum Task {
    HOUSE("Дом", Items.OAK_DOOR, "", "дом"),
    WALL("Стена", Items.BRICKS, "", "стен"),
    TOWER("Башня", Items.STONE_BRICKS, "", "башн"),
    BRIDGE("Мост", Items.OAK_SLAB, "", "мост"),
    PLATFORM("Площадка", Items.SMOOTH_STONE, "", "площадк"),
    FOLLOW("За мной", Items.LEAD, "", "за мной|ко мне|сюда"),
    STAY("Стой тут", Items.OAK_FENCE, "", "стой|жди"),
    GIVE("Отдай всё", Items.CHEST, "", "отдай|принеси мне"),
    COLLECT("Собрать", Items.HOPPER, "", "собери вещи|подбери|лут"),
    WOOD("Дерево", Items.OAK_LOG, "#minecraft:logs", "дерев|бревн|сруби|руби"),
    COAL("Уголь", Items.COAL, "#minecraft:coal_ores", "уголь|угля"),
    IRON("Железо", Items.RAW_IRON, "#minecraft:iron_ores", "желез"),
    COPPER("Медь", Items.RAW_COPPER, "#minecraft:copper_ores", "медь|меди"),
    GOLD("Золото", Items.RAW_GOLD, "#minecraft:gold_ores", "золот"),
    REDSTONE("Редстоун", Items.REDSTONE, "#minecraft:redstone_ores", "редстоун"),
    LAPIS("Лазурит", Items.LAPIS_LAZULI, "#minecraft:lapis_ores", "лазурит"),
    DIAMOND("Алмазы", Items.DIAMOND, "#minecraft:diamond_ores", "алмаз"),
    STONE("Камень", Items.STONE, "#minecraft:base_stone_overworld", "камень|камня"),
    SAND("Песок", Items.SAND, "#minecraft:sand", "песок|песка"),
    DIRT("Земля", Items.DIRT, "#minecraft:dirt", "земл"),
    GRAVEL("Гравий", Items.GRAVEL, "minecraft:gravel", "грави"),
    FARM("Урожай", Items.WHEAT, "", "урожай|ферм"),
    HUNT("Охота", Items.BEEF, "", "охот|мясо|еды"),
    KILL("Бить мобов", Items.IRON_SWORD, "", "убей|моб|защити|атакуй");

    final String title, target, words;
    final Item icon;

    Task(String title, Item icon, String target, String words) {
        this.title = title;
        this.icon = icon;
        this.target = target;
        this.words = words;
    }

    boolean builds() {
        return ordinal() <= PLATFORM.ordinal();
    }

    static Task parse(String text) {
        for (Task t : values()) {
            for (String word : t.words.split("\\|")) {
                if ((" " + text).contains(" " + word)) return t;
            }
        }
        return null;
    }
}
