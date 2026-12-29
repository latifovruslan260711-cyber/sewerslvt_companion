package com.example.aicompanion;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// поиск предметов по названию на языке игры
class ItemSearch {
    private static List<ItemStack> cache = List.of();
    private static Object cacheLevel;

    static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String name(Item item) {
        return item.getDescription().getString().toLowerCase().replace('ё', 'е');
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

    // "скрафти 4 железные кирки" -> отправляет серверу подходящие предметы
    static void chat(String message) {
        String text = message.toLowerCase().replace('ё', 'е');
        var verb = Pattern.compile("(скрафти|сделай|создай)\\s+(.+)").matcher(text);
        if (!verb.find()) return;
        if (!verb.group(1).equals("скрафти") && Task.isPlan(text)) return;
        int count = 1;
        List<String> stems = new ArrayList<>();
        for (String word : verb.group(2).split("[^a-zа-я0-9]+")) {
            if (word.matches("\\d{1,3}")) count = Integer.parseInt(word);
            else if (word.equals("печку") || word.equals("печка")) stems.add("печь");
            else if (word.length() > 1 && !word.equals("мне") && !word.equals("пожалуйста"))
                stems.add(word.substring(0, word.length() <= 3 ? word.length() : word.length() - (word.length() < 6 ? 1 : 2)));
        }
        if (stems.isEmpty()) return;
        String ids = craftable("").stream().map(ItemStack::getItem).filter(item -> {
                    String[] words = name(item).split("[^a-zа-я0-9]+");
                    return stems.stream().allMatch(s -> Arrays.stream(words).anyMatch(w -> w.startsWith(s)));
                })
                .sorted(Comparator.<Item>comparingInt(i -> name(i).split(" ").length).thenComparingInt(i -> name(i).length()))
                .limit(12).map(i -> BuiltInRegistries.ITEM.getKey(i).toString()).collect(Collectors.joining(","));
        if (!ids.isEmpty()) PacketDistributor.sendToServer(new Net.Craft(ids, count));
    }
}
