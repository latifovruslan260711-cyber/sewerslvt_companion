package com.example.aicompanion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;

// планирует крафт на копии инвентаря, включая промежуточные предметы и переплавку
class Crafting {
    List<ItemStack> items = new ArrayList<>();
    Item missing;
    boolean table, furnace, ok;
    private int budget = 3000, fuel;
    private final ServerLevel level;
    private final Set<Item> chain = new HashSet<>();

    private Crafting(ServerLevel level) {
        this.level = level;
    }

    static Crafting plan(ServerLevel level, List<ItemStack> inventory, Item target, int count, boolean tableNear, boolean furnaceNear) {
        Crafting c = new Crafting(level);
        for (ItemStack s : inventory) if (!s.isEmpty()) c.items.add(s.copy());
        int made = 0;
        while (made < count) {
            int n = c.make(target, 0);
            if (n == 0) return c;
            made += n;
        }
        if (c.table && !tableNear && !c.station(Items.CRAFTING_TABLE)) return c;
        if (c.furnace && !furnaceNear && !c.station(Items.FURNACE)) return c;
        c.table &= !tableNear;
        c.furnace &= !furnaceNear;
        c.ok = true;
        return c;
    }

    // берёт из копии станок (или крафтит его), чтобы потом поставить
    private boolean station(Item item) {
        Ingredient one = Ingredient.of(item);
        if (take(items, one)) return true;
        return make(item, 0) > 0 && take(items, one);
    }

    private static boolean take(List<ItemStack> list, Ingredient ingredient) {
        for (ItemStack s : list) {
            if (!s.isEmpty() && ingredient.test(s)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    private boolean obtain(Ingredient ingredient, int depth) {
        if (take(items, ingredient)) return true;
        for (ItemStack option : ingredient.getItems()) {
            if (make(option.getItem(), depth + 1) > 0 && take(items, ingredient)) return true;
        }
        return false;
    }

    private List<ItemStack> snapshot() {
        return new ArrayList<>(items.stream().map(ItemStack::copy).toList());
    }

    private int make(Item item, int depth) {
        if (depth > 6 || --budget < 0 || !chain.add(item)) return 0;
        boolean hasRecipe = false;
        try {
            for (RecipeHolder<?> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .filter(h -> h.value().getResultItem(level.registryAccess()).is(item)).toList()) {
                var recipe = level.getRecipeManager().byKey(holder.id()).orElseThrow().value();
                hasRecipe = true;
                List<ItemStack> before = snapshot();
                boolean all = true;
                for (Ingredient in : recipe.getIngredients()) {
                    if (!in.isEmpty() && !obtain(in, depth)) {
                        all = false;
                        break;
                    }
                }
                if (all) {
                    ItemStack result = recipe.getResultItem(level.registryAccess()).copy();
                    items.add(result);
                    table |= !recipe.canCraftInDimensions(2, 2);
                    return result.getCount();
                }
                items = before;
            }
            for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
                ItemStack result = holder.value().getResultItem(level.registryAccess());
                if (!result.is(item)) continue;
                hasRecipe = true;
                List<ItemStack> before = snapshot();
                int oldFuel = fuel;
                if (obtain(holder.value().getIngredients().get(0), depth) && burn()) {
                    items.add(result.copy());
                    furnace = true;
                    return result.getCount();
                }
                items = before;
                fuel = oldFuel;
            }
            if (!hasRecipe && missing == null) missing = item;
            return 0;
        } finally {
            chain.remove(item);
        }
    }

    private boolean burn() {
        if (fuel > 0) {
            fuel--;
            return true;
        }
        if (take(items, Ingredient.of(Items.COAL, Items.CHARCOAL))) {
            fuel = 7;
            return true;
        }
        if (take(items, Ingredient.of(Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.BIRCH_PLANKS, Items.OAK_LOG,
                Items.SPRUCE_LOG, Items.BIRCH_LOG))) return true;
        if (missing == null) missing = Items.COAL;
        return false;
    }

    static boolean hasRecipe(ServerLevel level, Item item) {
        return level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .anyMatch(h -> h.value().getResultItem(level.registryAccess()).is(item))
                || level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING).stream()
                .anyMatch(h -> h.value().getResultItem(level.registryAccess()).is(item));
    }

    private static Task mineTask(String title, String arg) {
        return new Task(-1, Task.Kind.MINE, 3, title, "stone", arg, "");
    }

    // какой задачей можно добыть сырьё
    static Task gatherFor(Item item) {
        if (item == null) return null;
        String id = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (id.endsWith("_log") || id.endsWith("_stem")) return mineTask("Дерево", "#" + id + "s");
        if (id.equals("cobblestone")) return mineTask("Булыжник", "stone");
        if (id.equals("sand") || id.equals("obsidian") || id.equals("gravel")) return mineTask(id.equals("sand") ? "Песок" : id.equals("gravel") ? "Гравий" : "Обсидиан", id);
        if (id.equals("dirt")) return mineTask("Земля", "#dirt");
        String[][] sources = {{"coal", "Уголь"}, {"iron", "Железо"}, {"gold", "Золото"}, {"diamond", "Алмазы"},
                {"redstone", "Редстоун"}, {"lapis", "Лазурит"}, {"copper", "Медь"}, {"sugar_cane", "Сахарный тростник"},
                {"wheat", "Пшеница"}, {"flint", "Гравий"}, {"string", "Пауки"}, {"bone", "Скелеты"},
                {"gunpowder", "Криперы"}, {"leather", "Коровы"}, {"wool", "Овцы"}, {"feather", "Куры"}};
        for (String[] s : sources) if (id.contains(s[0])) return Task.byTitle(s[1]);
        return null;
    }
}
