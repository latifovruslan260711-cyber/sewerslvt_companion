package com.example.aicompanion;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

record Task(int id, Kind kind, int category, String title, String icon, String arg, String stems) {
    enum Kind { CMD, MINE, HUNT, KILL, BUILD, CRAFT, DIG }

    static final String[] CATEGORIES = {"Команды", "Дерево", "Руды", "Блоки", "Природа", "Охота", "Бой", "Копать", "Стройка"};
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
            За мной;lead;follow;за мной|ко мне|следуй|пошли
            Стой тут;oak_fence;stay;стой|жди|останься
            Стоп;barrier;stop;стоп|хватит|отмена|прекрати|перестань
            Отдай всё;chest;give;отдай все|отдай вещи|выкинь все
            Собрать вещи;hopper;collect;собери вещи|подбери|собери лут
            Достроить;brick;resume;дострой|продолжи строить
            Подойди;ender_pearl;come;подойди|приди|сюда|телепорт|вылезай|выбирайся
            Прыгни;slime_ball;jump;прыгни|попрыгай
            Танцуй;jukebox;dance;танцуй|потанцуй|станцуй
            Поешь;bread;eat;поешь|покушай|перекуси
            Надень броню;iron_chestplate;armor_on;надень броню|оденься|надень доспех
            Сними броню;leather_chestplate;armor_off;сними броню|разденься|сними доспех
            Расставить факелы;torch;torches;освети|расставь факел|поставь факелы
            Посадить семена;wheat_seeds;plant;посади|засей|посей
            Сложить в сундук;barrel;store;сложи в сундук|убери в сундук|разгрузись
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
            Всех монстров;iron_sword;;моб|монстр|защити меня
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
        add(Kind.DIG, 7, """
            Туннель вперёд;rail;tunnel;туннел
            Лестница вниз;stone_stairs;stairs;копай вниз|спуск|вниз копай|прокопай вниз
            Яма 5x5;bucket;pit;яму|яма|котлован
            Комната в скале;iron_pickaxe;room;комнат|пещер
            Расчистить площадку;iron_shovel;flat;расчист|выровняй|разровняй
            """);
        for (Builds.Design d : Builds.DESIGNS) {
            for (int i = 0; i < (d.colored() ? Builds.PALETTES.length : 1); i++) {
                String title = d.colored() ? d.title() + ": " + Builds.PALETTES[i].name() : d.title();
                ALL.add(new Task(ALL.size(), Kind.BUILD, 8, title, d.icon(), d.key() + "," + i, ""));
            }
        }
    }

    static Task byTitle(String title) {
        for (Task t : ALL) if (t.title.equals(title)) return t;
        return null;
    }

    // ids через запятую: крафтится первый, который получится
    static Task craft(String ids, int retries) {
        return new Task(-1, Kind.CRAFT, 0, "Крафт", "crafting_table", ids, "" + retries);
    }

    ItemStack stack() {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(icon)));
    }

    static String norm(String text) {
        return text.toLowerCase().replace('ё', 'е').replaceAll("[^a-zа-я0-9]+", " ")
                .replaceAll("([a-zа-я])\\1{2,}", "$1").trim();
    }

    // число правок между словами (для опечаток)
    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int next = Math.min(Math.min(row[j], row[j - 1]) + 1, diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonal = row[j];
                row[j] = next;
            }
        }
        return row[b.length()];
    }

    // 2 балла за букву при точном начале слова, 1 при опечатке
    static int like(String word, String stem) {
        if (word.startsWith(stem)) return stem.length() * 2;
        if (stem.length() < 5 || word.length() < stem.length() - 1 || word.charAt(0) != stem.charAt(0)) return 0;
        String head = word.substring(0, Math.min(word.length(), stem.length()));
        return distance(head, stem) <= (stem.length() >= 8 ? 2 : 1) ? stem.length() : 0;
    }

    static int score(String[] words, String phrases) {
        int best = 0;
        for (String phrase : phrases.split("\\|")) {
            if (phrase.isEmpty()) continue;
            int sum = 0;
            for (String stem : phrase.split(" ")) {
                int found = 0;
                for (String word : words) found = Math.max(found, like(word, stem));
                if (found == 0) {
                    sum = 0;
                    break;
                }
                sum += found;
            }
            best = Math.max(best, sum);
        }
        return best;
    }

    static Task parse(String text) {
        String[] words = norm(text).split(" ");
        Task best = null;
        int top = 0;
        for (Task task : ALL) {
            int value = score(words, task.stems);
            if (value > 0 && value >= top) {
                best = task;
                top = value;
            }
        }
        return best;
    }
}
