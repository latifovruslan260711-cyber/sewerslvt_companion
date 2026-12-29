package com.example.aicompanion;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

record Task(int id, Kind kind, int category, String title, String icon, String arg, String stems) {
    enum Kind { CMD, MINE, HUNT, KILL, BUILD, CRAFT, CHAIN }

    static final String[] CATEGORIES = {"Команды", "Дерево", "Руды", "Блоки", "Природа", "Охота", "Бой", "Стройка", "Путь"};
    static final List<Task> ALL = new ArrayList<>();

    // название;иконка;цель;слова для чата
    private static void add(Kind kind, int category, String rows) {
        for (String row : rows.strip().split("\n")) {
            String[] f = row.strip().split(";", -1);
            ALL.add(new Task(ALL.size(), kind, category, f[0], f[1], f[2], f[3]));
        }
    }

    static {
        add(Kind.CMD, 0, """
            За мной;lead;follow;за мной|ко мне|сюда
            Стой тут;oak_fence;stay;стой|жди
            Стоп;barrier;stop;стоп|хватит|отмена
            Отдай всё;chest;give;отдай|принеси
            Собрать вещи;hopper;collect;собери вещи|подбери|лут
            """);
        String[][] woods = {{"Дуб", "oak", "дуб"}, {"Ель", "spruce", "ель|ели|елк"}, {"Берёза", "birch", "берез"},
                {"Тропическое", "jungle", "тропич"}, {"Акация", "acacia", "акаци"}, {"Тёмный дуб", "dark_oak", "темн дуб"},
                {"Мангровое", "mangrove", "мангр"}, {"Вишня", "cherry", "вишн"}};
        add(Kind.MINE, 1, "Любое дерево;oak_log;#logs;дерев|бревн");
        for (String[] w : woods) {
            add(Kind.MINE, 1, w[0] + ";" + w[1] + "_log;#" + w[1] + "_logs;" + w[2]);
            add(Kind.MINE, 1, "Листва: " + w[0].toLowerCase() + ";" + w[1] + "_leaves;" + w[1] + "_leaves;");
        }
        add(Kind.MINE, 1, """
            Багровый стебель;crimson_stem;#crimson_stems;багров
            Искажённый стебель;warped_stem;#warped_stems;искажен
            """);
        add(Kind.MINE, 2, """
            Уголь;coal;#coal_ores;уголь|угля
            Железо;raw_iron;#iron_ores;желез
            Медь;raw_copper;#copper_ores;медь|меди
            Золото;raw_gold;#gold_ores;золот
            Редстоун;redstone;#redstone_ores;редстоун
            Лазурит;lapis_lazuli;#lapis_ores;лазурит
            Алмазы;diamond;#diamond_ores;алмаз
            Изумруды;emerald;#emerald_ores;изумруд
            Кварц;quartz;nether_quartz_ore;кварц
            Незерское золото;gold_nugget;nether_gold_ore;незерск золот
            Древние обломки;ancient_debris;ancient_debris;обломк|незерит
            Аметист;amethyst_shard;amethyst_cluster;аметист
            Светокамень;glowstone_dust;glowstone;светокам
            """);
        add(Kind.MINE, 3, """
            Камень;stone;stone;камень|камня
            Булыжник;cobblestone;cobblestone;булыжн
            Глубинный сланец;deepslate;deepslate;сланец|сланц
            Андезит;andesite;andesite;андезит
            Диорит;diorite;diorite;диорит
            Гранит;granite;granite;гранит
            Туф;tuff;tuff;туф
            Кальцит;calcite;calcite;кальцит
            Земля;dirt;#dirt;земл
            Песок;sand;sand;песок|песка
            Красный песок;red_sand;red_sand;красн песок
            Гравий;gravel;gravel;грави
            Глина;clay_ball;clay;глин
            Песчаник;sandstone;sandstone;песчаник
            Терракота;terracotta;#terracotta;терракот
            Снег;snow_block;snow_block;снег
            Лёд;ice;ice;лед|льда
            Плотный лёд;packed_ice;packed_ice;плотн лед
            Обсидиан;obsidian;obsidian;обсидиан
            Незерак;netherrack;netherrack;незерак
            Песок душ;soul_sand;soul_sand;песок душ
            Базальт;basalt;basalt;базальт
            Чернит;blackstone;blackstone;чернит
            Магма;magma_block;magma_block;магм
            Эндерняк;end_stone;end_stone;эндерняк
            Замшелый булыжник;mossy_cobblestone;mossy_cobblestone;замшел
            Мох;moss_block;moss_block;мох|мха
            Грязь;mud;mud;гряз
            """);
        add(Kind.MINE, 4, """
            Пшеница;wheat;wheat;пшениц|урожай
            Морковь;carrot;carrots;морков
            Картофель;potato;potatoes;картоф|картош
            Свёкла;beetroot;beetroots;свекл
            Сахарный тростник;sugar_cane;^sugar_cane;тростник
            Бамбук;bamboo;^bamboo;бамбук
            Кактус;cactus;^cactus;кактус
            Ламинария;kelp;^kelp_plant;ламинар
            Тыквы;pumpkin;pumpkin;тыкв
            Арбузы;melon_slice;melon;арбуз
            Все цветы;poppy;#flowers;цвет
            Одуванчики;dandelion;dandelion;одуванч
            Маки;poppy;poppy;маки|маков
            Васильки;cornflower;cornflower;васил
            Аллиумы;allium;allium;аллиум
            Тюльпаны;pink_tulip;pink_tulip;тюльпан
            Подсолнухи;sunflower;sunflower;подсолн
            Красные грибы;red_mushroom;red_mushroom;красн гриб
            Коричневые грибы;brown_mushroom;brown_mushroom;гриб
            Трава на семена;wheat_seeds;short_grass;семен|трав
            Папоротник;fern;fern;папорот
            Лианы;vine;vine;лиан
            Кувшинки;lily_pad;lily_pad;кувшин
            Мёртвые кусты;dead_bush;dead_bush;куст
            Паутина;cobweb;cobweb;паутин
            """);
        add(Kind.HUNT, 5, """
            Любая дичь;cooked_beef;;охот|мясо|еды
            Коровы;beef;cow;коров
            Свиньи;porkchop;pig;свин
            Овцы;mutton;sheep;овц|шерст
            Куры;chicken;chicken;кур
            Кролики;rabbit;rabbit;крол
            Треска;cod;cod;треск
            Лосось;salmon;salmon;лосос
            Кальмары;ink_sac;squid;кальмар
            """);
        add(Kind.KILL, 6, """
            Всех монстров;iron_sword;;моб|монстр|защити|атакуй
            Зомби;rotten_flesh;zombie;зомби
            Скелеты;bone;skeleton;скелет
            Пауки;string;spider;паук
            Пещерные пауки;spider_eye;cave_spider;пещерн паук
            Криперы;gunpowder;creeper;крипер
            Эндермены;ender_pearl;enderman;эндермен
            Ведьмы;glass_bottle;witch;ведьм
            Слизни;slime_ball;slime;слизн
            Утопленники;trident;drowned;утоплен
            Кадавры;sand;husk;кадавр
            Зимогоры;arrow;stray;зимогор
            Фантомы;phantom_membrane;phantom;фантом
            Разбойники;crossbow;pillager;разбойн
            Поборники;iron_axe;vindicator;поборн
            Всполохи;blaze_rod;blaze;всполох
            Гасты;ghast_tear;ghast;гаст
            Магмовые кубы;magma_cream;magma_cube;магмов
            Иссушители-скелеты;coal;wither_skeleton;иссушен
            Чешуйницы;stone_bricks;silverfish;чешуйн
            """);
        add(Kind.BUILD, 7, """
            Домик 5x5;oak_door;house,5,4,5;дом
            Дом 7x7;spruce_door;house,7,5,7;большой дом
            Особняк 9x9;dark_oak_door;house,9,6,9;особняк
            Будка 3x3;birch_door;house,3,3,3;будк
            Длинный дом;cherry_door;house,5,4,9;длинн дом
            Башня;stone_bricks;ring,3,5,3;башн
            Широкая башня;mossy_stone_bricks;ring,5,6,5;широк башн
            Забор 9x9;oak_fence;ring,9,1,9;забор
            Загон 7x7;spruce_fence;ring,7,2,7;загон
            Крепостная стена;cobblestone_wall;ring,13,3,13;крепост
            Стена;bricks;fill,7,3,1;стен
            Высокая стена;nether_bricks;fill,7,5,1;высок стен
            Длинная стена;sandstone_wall;fill,15,3,1;длинн стен
            Колонна;quartz_pillar;fill,1,5,1;колонн|столб
            Площадка 7x7;smooth_stone;floor,7,1,7;площадк
            Площадка 11x11;stone;floor,11,1,11;большая площадк
            Мост 12;oak_slab;floor,3,1,12;мост
            Мост 24;spruce_slab;floor,3,1,24;длинн мост
            Дорога;gravel;floor,3,1,20;дорог
            Лестница;oak_stairs;stairs,3,1,6;лестниц
            Высокая лестница;stone_stairs;stairs,3,1,12;высок лестниц
            Пирамида;sandstone;pyramid,9,5,9;пирамид
            Большая пирамида;chiseled_sandstone;pyramid,13,7,13;больш пирамид
            """);
        add(Kind.CHAIN, 8, """
            Стартовый набор;wooden_pickaxe;Любое дерево=6,@crafting_table=1,@wooden_pickaxe=1,Камень=14,@stone_pickaxe=1,@stone_axe=1,@stone_sword=1,@furnace=1;стартовый набор|начни игру
            Железный набор;iron_chestplate;Железо=26,Уголь=8,@iron_pickaxe=1,@iron_sword=1,@iron_helmet=1,@iron_chestplate=1,@iron_leggings=1,@iron_boots=1,@shield=1;железный набор|железн брон
            Алмазный набор;diamond_chestplate;Алмазы=29,@diamond_pickaxe=1,@diamond_sword=1,@diamond_helmet=1,@diamond_chestplate=1,@diamond_leggings=1,@diamond_boots=1;алмазный набор|алмазн брон
            Факелы;torch;Уголь=8,@torch=32;запас факел
            Запас еды;cooked_beef;Любая дичь=8,Собрать вещи=8;запас еды
            Кровать;red_bed;Овцы=3,Любое дерево=2,@white_bed=1;добудь кровать
            Сундуки;chest;Любое дерево=8,@chest=4;запас сундук
            Ведро;bucket;Железо=3,@bucket=1;добудь ведро
            Лук и стрелы;bow;Пауки=3,Гравий=8,Куры=4,@bow=1,@arrow=16;лук и стрел
            Портал в ад;flint_and_steel;Обсидиан=10,@flint_and_steel=1;портал
            Стол зачарований;enchanting_table;Алмазы=2,Обсидиан=4,Сахарный тростник=3,Коровы=2,@enchanting_table=1;зачарован
            """);
    }

    static Task byTitle(String title) {
        for (Task t : ALL) if (t.title.equals(title)) return t;
        return null;
    }

    // ids через запятую: крафтится первый, который получится
    static Task craft(String ids, int retries) {
        return new Task(-1, Kind.CRAFT, 0, "Крафт", "crafting_table", ids, "" + retries);
    }

    // дом или цепочка остаются задачей, даже если сказано "сделай"
    static boolean isPlan(String text) {
        Task t = parse(text);
        return t != null && (t.kind == Kind.BUILD || t.kind == Kind.CHAIN);
    }

    ItemStack stack() {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(icon)));
    }

    // побеждает задача с самым длинным совпадением; все слова фразы должны быть в тексте
    static Task parse(String text) {
        String t = " " + text.toLowerCase().replace('ё', 'е');
        Task best = null;
        int length = 0;
        for (Task task : ALL) {
            for (String phrase : task.stems.split("\\|")) {
                boolean all = !phrase.isEmpty();
                for (String word : phrase.split(" ")) all &= t.contains(" " + word);
                if (all && phrase.length() >= length) {
                    best = task;
                    length = phrase.length();
                }
            }
        }
        return best;
    }
}
