package com.example.aicompanion;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

// понимает фразы из чата: команды, стройки, предметы и разговор
class Chat {
    private record Intent(String key, String phrases, String[] answers) {}

    private static List<Intent> intents;

    private static List<Intent> intents() {
        if (intents == null) {
            intents = new ArrayList<>();
            try (var reader = new BufferedReader(new InputStreamReader(
                    Chat.class.getResourceAsStream("/assets/aicompanion/chat.txt"), StandardCharsets.UTF_8))) {
                reader.lines().forEach(line -> {
                    int first = line.indexOf('|'), last = line.lastIndexOf('|');
                    if (first < last)
                        intents.add(new Intent(line.substring(0, first), line.substring(first + 1, last),
                                line.substring(last + 1).split("\\^")));
                    else if (first >= 0)
                        intents.add(new Intent(line.substring(0, first), "", line.substring(first + 1).split("\\^")));
                });
            } catch (Exception ignored) {
            }
        }
        return intents;
    }

    // разговорные слова приводятся к тем, что понимает разбор задач
    private static final String[][] SYNONYMS = {
            {"(наруб|наколи|свали|повали|спили|срубить)[а-я]*", "сруби"},
            {"(накоп|нарой|достан|добыт|раздобуд|нафарм)[а-я]*", "добудь"},
            {"(накрафт|скрафть|крафтан|изготов|сваргань)[а-я]*", "скрафти"},
            {"(сооруд|возвед|отстро|выстро|забацай)[а-я]*", "построй"},
            {"(гони|кинь|дайте|одолжи)", "дай"},
            {"(пошли|пойдем|догоняй|сопровождай|не отставай|ходи со мной)[а-я]*", "за мной"},
            {"(замри|тормози|стоять|не двигайся|не ходи)", "стой"},
            {"(мочи|убей|прибей|замочи|защищай|дерись|сражайся|нападай)[а-я]*", "атакуй"},
            {"(деревяшк|древесин|бревнышк|полен)[а-я]*", "дерево"},
            {"(камешк|булыг)[а-я]*", "камень"},
            {"(хату|хата|избушк|жилищ|домищ)[а-я]*", "домик"},
            {"(похавай|перекуси|подкрепись)", "поешь"},
            {"(пожалуйста|плиз|пжл|пж|быстренько|можешь|сможешь|будь добра|ну|ка)", ""},
            {"(пол стака|полстака)", "32"}, {"стак[а-я]?", "64"}, {"(пару|пара|два|две)", "2"},
            {"(несколько|пять)", "5"}, {"(десяток|десять)", "10"}, {"(двадцать)", "20"}, {"(много|побольше)", "32"},
            {"(один|одну|одно)", "1"}, {"три", "3"}, {"четыре", "4"}};

    private static String simplify(String text) {
        for (String[] s : SYNONYMS) text = text.replaceAll("(?<![а-я])" + s[0] + "(?![а-я])", s[1]);
        return text.replaceAll(" +", " ").trim();
    }

    // фраза, набранная в английской раскладке
    static String layout(String raw) {
        if (!raw.matches("(?i)[a-z\\[\\];',.` 0-9!?]+") || raw.matches("(?i)(hi|hello|ok|gg)\\b.*")) return raw;
        String en = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`", ru = "йцукенгшщзхъфывапролджэячсмитьбюё";
        StringBuilder out = new StringBuilder();
        for (char ch : raw.toLowerCase().toCharArray()) {
            int i = en.indexOf(ch);
            out.append(i < 0 ? ch : ru.charAt(i));
        }
        return out.toString();
    }

    static void handle(ServerPlayer p, String raw, String ids) {
        raw = layout(raw);
        String text = Task.norm(raw);
        if (text.isEmpty()) return;
        Companion c = AiCompanion.find(p);
        if (c == null) {
            if (has(text, "где ты|приди|сева|sewer|вернись|появись")) AiCompanion.spawn(p);
            return;
        }
        var math = Pattern.compile("(\\d{1,6})\\s*([+\\-*/xх])\\s*(\\d{1,6})").matcher(raw);
        if (math.find()) {
            long a = Long.parseLong(math.group(1)), b = Long.parseLong(math.group(3));
            String op = math.group(2);
            String result = op.equals("+") ? "" + (a + b) : op.equals("-") ? "" + (a - b)
                    : op.equals("/") ? (b == 0 ? "на ноль делить нельзя" : "" + (double) a / b) : "" + a * b;
            AiCompanion.say(p, "ok", "Получается: " + result);
            return;
        }
        String simple = simplify(text);
        if (has(simple, "открой (свое )?(меню|инвентарь)|покажи меню")) {
            AiCompanion.open(p);
            return;
        }
        if (has(simple, "запомни (это )?место|запомни дом|тут (мой )?дом|здесь (мой )?дом")) {
            c.rememberHome(p);
            return;
        }
        if (has(simple, "домой")) {
            c.goHome(p);
            return;
        }
        if (!ids.isEmpty() && has(simple, "сколько|есть ли|у тебя есть")) {
            AiCompanion.say(p, "ok", "У меня такого: " + c.count(ids));
            return;
        }
        var number = Pattern.compile("\\d{1,3}").matcher(simple);
        int asked = number.find() ? Math.max(1, Math.min(128, Integer.parseInt(number.group()))) : 0;
        if (!c.lastSteps.isEmpty() && simple.matches("(еще|повтори|снова|опять)( раз| столько же)?( \\d+)?")) {
            AiCompanion.say(p, "ok", "Повторяю!");
            c.run(p, c.lastSteps.stream().map(s -> new Companion.Step(s.task(), asked > 0 ? asked : s.count())).toList());
            return;
        }
        List<Companion.Step> steps = new ArrayList<>();
        for (String part : raw.toLowerCase().split(" и |,| потом | затем | а также | после этого ")) {
            add(steps, simplify(Task.norm(part)), ids, asked);
        }
        if (!steps.isEmpty()) {
            c.run(p, steps);
        } else if (!talk(p, c, text)) {
            if (!ids.isEmpty()) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(ids.split(",")[0]));
                AiCompanion.say(p, "ok", "Скажи, что с этим сделать: скрафтить, дать, поставить или взять?", item.getDescription());
            } else {
                reply(p, c, intents().stream().filter(i -> i.key().equals("unknown")).findFirst().orElse(null));
            }
        }
    }

    private static boolean has(String text, String regex) {
        return Pattern.compile("(^| )(" + regex + ")").matcher(text).find();
    }

    private static void add(List<Companion.Step> steps, String part, String ids, int asked) {
        Task parsed = Task.parse(part);
        int count = asked > 0 ? asked : parsed != null && parsed.kind() == Task.Kind.MINE ? 16 : 8;
        int one = Math.max(1, asked);
        // вопросы не считаются приказами
        if (has(part, "где|как |что|кто|сколько|почему|зачем|когда") && !has(part, "сделай|построй|добудь|скрафти|дай|сруби")) return;
        boolean making = has(part, "сделай|скрафт|крафт|создай|смастери|нужн|надо|хочу");
        boolean tools = part.contains("инструмент"), weapon = has(part, "оружи|вооружись");
        if (weapon) {
            steps.add(craftBest(null, "sword", new String[]{"diamond", "iron", "stone", "wooden"}));
            return;
        }
        boolean armor = part.contains("брон") || part.contains("доспех");
        if (making && (tools || armor) && !has(part, "надень|сними")) {
            String tier = part.contains("дерев") ? "wooden" : part.contains("камен") ? "stone"
                    : part.contains("желез") ? "iron" : part.contains("алмаз") ? "diamond" : null;
            if (tools) {
                for (String kind : new String[]{"pickaxe", "axe", "shovel", "sword"}) steps.add(craftBest(tier, kind,
                        new String[]{"diamond", "iron", "stone", "wooden"}));
            }
            if (armor) {
                for (String kind : new String[]{"helmet", "chestplate", "leggings", "boots"}) steps.add(craftBest(
                        "wooden".equals(tier) || "stone".equals(tier) ? null : tier, kind,
                        new String[]{"diamond", "iron", "leather"}));
            }
            return;
        }
        if (has(part, "сломай|разбей|разрушь|убери|забери|снеси|выломай") && !part.contains("сундук") && !has(part, "брон")) {
            String what = ids.isEmpty() ? "look" : ids;
            steps.add(new Companion.Step(new Task(-1, Task.Kind.CMD, 0, "Ломаю", "iron_pickaxe", "break:" + what, ""), 1));
            return;
        }
        if (has(part, "постро|построй|строй|сделай|возведи")) {
            Task build = Builds.parse(part);
            if (build != null) {
                steps.add(new Companion.Step(build, 1));
                return;
            }
        }
        if (!ids.isEmpty() && has(part, "скрафт|крафт|сделай|создай|смастери")) {
            steps.add(new Companion.Step(Task.craft(ids, 5), one));
            return;
        }
        if (parsed != null && parsed.kind() == Task.Kind.CMD && !parsed.arg().equals("give")) {
            steps.add(new Companion.Step(parsed, count));
            return;
        }
        boolean give = has(part, "дай|скинь|выкинь|выброс|отдай|подай|поделись");
        boolean fetch = has(part, "принес|притащ");
        if (fetch && parsed != null && (parsed.kind() == Task.Kind.MINE || parsed.kind() == Task.Kind.HUNT)) {
            steps.add(new Companion.Step(parsed, count));
            steps.add(new Companion.Step(Task.byTitle("Отдай всё"), 1));
            return;
        }
        String use = give || fetch ? "give:" : has(part, "постав|положи|установи") ? "place:"
                : has(part, "возьми|экипируй|надень|держи в руке|вооружись") ? "equip:" : null;
        if (use != null && !ids.isEmpty()) {
            steps.add(new Companion.Step(new Task(-1, Task.Kind.CMD, 0, "Предмет", "chest", use + ids, ""),
                    asked > 0 ? asked : use.equals("give:") ? 64 : 1));
            return;
        }
        if (parsed != null) {
            steps.add(new Companion.Step(parsed, count));
            return;
        }
        if (has(part, "сруби|руби|сруб")) {
            steps.add(new Companion.Step(Task.byTitle("Любое дерево"), count));
        } else if (has(part, "атакуй|защити|бей|помоги в бою|спаси")) {
            steps.add(new Companion.Step(Task.byTitle("Всех монстров"), count));
        } else if (!ids.isEmpty() && has(part, "нужен|нужна|нужно|нужны|надо|хочу|добудь")) {
            steps.add(new Companion.Step(Task.craft(ids, 5), one));
            steps.add(new Companion.Step(new Task(-1, Task.Kind.CMD, 0, "Предмет", "chest", "give:" + ids, ""), one));
        }
    }

    private static Companion.Step craftBest(String tier, String kind, String[] tiers) {
        StringJoiner ids = new StringJoiner(",");
        for (String t : tier == null ? tiers : new String[]{tier}) ids.add("minecraft:" + t + "_" + kind);
        return new Companion.Step(Task.craft(ids.toString(), 5), 1);
    }

    private static boolean talk(ServerPlayer p, Companion c, String text) {
        String[] words = text.split(" ");
        Intent best = null;
        int top = 0;
        for (Intent intent : intents()) {
            int value = 0;
            for (String phrase : intent.phrases().split("\\|")) {
                String[] stems = phrase.split(" ");
                // короткие слова вроде "да" и "ку" должны совпадать целиком
                if (phrase.length() <= 3) {
                    if (Arrays.asList(words).contains(phrase)) value = Math.max(value, phrase.length() * 2);
                } else {
                    int score = Task.score(words, phrase);
                    if (score > 0 && stems.length > 1) score += stems.length * 2;
                    value = Math.max(value, score);
                }
            }
            if (value >= 4 && value > top) {
                top = value;
                best = intent;
            }
        }
        if (best == null) return false;
        reply(p, c, best);
        return true;
    }

    private static void reply(ServerPlayer p, Companion c, Intent intent) {
        if (intent == null) return;
        String answer = intent.answers()[ThreadLocalRandom.current().nextInt(intent.answers().length)];
        if (answer.contains("{biome}")) {
            var biome = p.level().getBiome(p.blockPosition()).unwrapKey();
            AiCompanion.say(p, "ok", answer.replace("{biome}", "").trim(), biome.isPresent()
                    ? Component.translatable("biome." + biome.get().location().getNamespace() + "." + biome.get().location().getPath())
                    : Component.empty());
            return;
        }
        if (answer.contains("{inv}")) {
            AiCompanion.say(p, "ok", answer.replace("{inv}", "").trim(), c.inventoryText());
            return;
        }
        long time = p.level().getDayTime() % 24000;
        AiCompanion.say(p, "ok", answer.replace("{hp}", "" + (int) c.getHealth()).replace("{food}", "" + c.food())
                .replace("{pos}", c.blockPosition().toShortString())
                .replace("{mypos}", p.blockPosition().toShortString())
                .replace("{weather}", p.level().isThundering() ? "гроза." : p.level().isRaining() ? "идёт дождь." : "ясно.").replace("{task}", c.status())
                .replace("{time}", time > 12500 ? "уже ночь." : time > 6000 ? "день в разгаре." : "сейчас утро."));
    }
}
