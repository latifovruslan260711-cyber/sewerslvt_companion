package com.example.aicompanion;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// клиентская часть чата: только клиент знает русские названия предметов
class ItemSearch {
    private static List<ItemStack> cache = List.of();
    private static Object cacheLevel;
    private static final Pattern SKIP = Pattern.compile("(скрафт|крафт|сдела|созда|смастер|дай|скинь|выкин|выброс|отдай|"
            + "подай|принес|притащ|постав|положи|установи|возьми|экипир|надень|держи|мне|пожалуйста|как|рецепт|"
            + "свой|свои|штук|быстр|можешь|плиз|все$|всю|рядом|сюда|тут|нужен|нужна|нужно|нужны|надо|хочу|сколько|есть|"
            + "слома|разби|разруш|убери|забери|снеси|себе|накрафт|изготов|сваргань|гони|кинь|одолжи|тебя|стак|пару|несколько|много).*|\\d+|я|а|и|в|на|из|у|ли|руке?");

    static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static List<ItemStack> craftable(String query) {
        var level = Minecraft.getInstance().level;
        if (cacheLevel != level) {
            cacheLevel = level;
            Set<Item> items = new LinkedHashSet<>();
            var recipes = level.getRecipeManager();
            recipes.getAllRecipesFor(RecipeType.CRAFTING)
                    .forEach(r -> items.add(r.value().getResultItem(level.registryAccess()).getItem()));
            recipes.getAllRecipesFor(RecipeType.SMELTING)
                    .forEach(r -> items.add(r.value().getResultItem(level.registryAccess()).getItem()));
            items.remove(Items.AIR);
            cache = items.stream().sorted(Comparator.comparingInt(Item::getId)).map(i -> new ItemStack(i)).toList();
        }
        String q = query.toLowerCase().replace('ё', 'е');
        return cache.stream().filter(s -> name(s.getItem()).contains(q)).toList();
    }

    // 0 инструменты, 1 бой, 2 блоки, 3 еда, 4 разное
    static int group(ItemStack s) {
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        if (id.matches(".*(_pickaxe|_axe|_shovel|_hoe|shears|flint_and_steel|bucket|fishing_rod|compass|clock|spyglass)")) return 0;
        if (id.matches(".*(_sword|bow|arrow|shield|_helmet|_chestplate|_leggings|_boots)")) return 1;
        if (s.has(DataComponents.FOOD)) return 3;
        return s.getItem() instanceof BlockItem ? 2 : 4;
    }

    private static String name(Item item) {
        return item.getDescription().getString().toLowerCase().replace('ё', 'е');
    }

    private static String search(String text) {
        List<String> stems = new ArrayList<>();
        for (String word : text.split(" ")) {
            if (word.isEmpty() || SKIP.matcher(word).matches()) continue;
            if (word.startsWith("печк") || word.startsWith("печь")) stems.add("печь");
            else stems.add(word.substring(0, word.length() <= 3 ? word.length() : word.length() - (word.length() < 6 ? 1 : 2)));
        }
        while (!stems.isEmpty()) {
            String found = BuiltInRegistries.ITEM.stream().filter(item -> {
                        if (item == Items.AIR) return false;
                        String[] words = name(item).split("[^a-zа-я0-9]+");
                        return stems.stream().allMatch(stem -> Arrays.stream(words).anyMatch(w -> Task.like(w, stem) > 0));
                    })
                    .sorted(Comparator.<Item>comparingInt(i -> name(i).split(" ").length).thenComparingInt(i -> name(i).length()))
                    .limit(10).map(i -> BuiltInRegistries.ITEM.getKey(i).toString()).collect(Collectors.joining(","));
            if (!found.isEmpty()) return found;
            stems.remove(0);
        }
        return "";
    }

    private static void local(String text) {
        var player = Minecraft.getInstance().player;
        player.displayClientMessage(Component.literal("§d♡ sewerslvt:§f " + text), false);
        Voice.speak("ok", text);
    }

    // музыка управляется прямо на клиенте
    private static boolean music(String text) {
        if (!text.matches(".*(музык|песн|трек|плеер).*")) return false;
        if (text.matches(".*(выключ|стоп|останови|хватит).*")) {
            Music.stop();
            local("Выключила.");
        } else if (text.contains("пауз")) Music.audio.toggle();
        else if (text.matches(".*(следующ|дальше|другую).*")) Music.skip(1);
        else if (text.contains("предыдущ")) Music.skip(-1);
        else if (text.matches(".*(включи|поставь|играй|вруби).*")) {
            if (Music.tracks.isEmpty()) local("Песен пока нет.");
            else {
                List<Music.Track> list = Music.tracks.stream().filter(t -> Arrays.stream(text.split(" "))
                        .anyMatch(w -> w.length() > 3 && t.title().toLowerCase().contains(w))).toList();
                if (list.isEmpty()) list = Music.tracks;
                Music.play(list.get(new Random().nextInt(list.size())), Music.tracks);
                local("Включаю музыку!");
            }
        } else return false;
        return true;
    }

    // состав рецепта на верстаке, пусто если его нет
    static String ingredients(Item item) {
        var level = Minecraft.getInstance().level;
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!holder.value().getResultItem(level.registryAccess()).is(item)) continue;
            Map<String, Integer> need = new LinkedHashMap<>();
            for (Ingredient in : holder.value().getIngredients()) {
                if (!in.isEmpty()) need.merge(in.getItems()[0].getHoverName().getString(), 1, Integer::sum);
            }
            return need.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).collect(Collectors.joining(", "));
        }
        return "";
    }

    private static void recipe(String id) {
        var level = Minecraft.getInstance().level;
        Item item = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!holder.value().getResultItem(level.registryAccess()).is(item)) continue;
            Map<String, Integer> need = new LinkedHashMap<>();
            for (Ingredient in : holder.value().getIngredients()) {
                if (!in.isEmpty()) need.merge(in.getItems()[0].getHoverName().getString(), 1, Integer::sum);
            }
            local("Для «" + item.getDescription().getString() + "» нужно: " + need.entrySet().stream()
                    .map(e -> e.getKey() + " x" + e.getValue()).collect(Collectors.joining(", ")));
            return;
        }
        local("Такого рецепта на верстаке нет.");
    }

    static void chat(String message) {
        message = Chat.layout(message);
        String text = Task.norm(message);
        if (text.isEmpty() || music(text)) return;
        String ids = search(text);
        if (!ids.isEmpty() && text.matches(".*(рецепт|как скрафт|как сделать|из чего).*")) {
            recipe(ids.split(",")[0]);
            return;
        }
        PacketDistributor.sendToServer(new Net.Talk(message, ids));
    }
}
