package com.example.aicompanion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.*;

// чертежи построек: x вправо, y вверх, z вперёд от игрока
class Builds {
    record Part(BlockPos pos, BlockState state) {}
    record Design(String key, String title, String icon, String words, boolean colored) {}
    record Palette(String name, String words, Block wall, Block frame, Block roof, Block slab, Block floor, Block base,
                   Block door, Block fence) {}

    static final Design[] DESIGNS = {
            new Design("cozy", "Уютный домик", "oak_door", "дом|домик", true),
            new Design("family", "Семейный дом", "red_bed", "семейн", true),
            new Design("big", "Большой дом", "bookshelf", "больш дом|особняк", true),
            new Design("two", "Двухэтажный", "ladder", "двухэтаж|этаж", true),
            new Design("hut", "Хижина", "campfire", "хижин|будк", true),
            new Design("long", "Длинный дом", "chest", "длинн дом", true),
            new Design("tower", "Башня", "spyglass", "башн", true),
            new Design("mage", "Башня мага", "enchanting_table", "мага|магическ", true),
            new Design("gazebo", "Беседка", "lantern", "беседк", true),
            new Design("bridge", "Мост", "lead", "мост", true),
            new Design("wall", "Крепость стена", "shield", "стен|крепост", true),
            new Design("farm", "Ферма с водой", "wheat", "ферм|грядк", false),
            new Design("pen", "Загон", "oak_fence_gate", "загон|забор", false),
            new Design("well", "Колодец", "water_bucket", "колодец|колодц", false),
            new Design("fountain", "Фонтан", "prismarine_shard", "фонтан", false),
            new Design("portal", "Портал в ад", "obsidian", "портал", false)};

    static final Palette[] PALETTES = {
            new Palette("Дуб", "дуб", Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB,
                    Blocks.OAK_PLANKS, Blocks.COBBLESTONE, Blocks.OAK_DOOR, Blocks.OAK_FENCE),
            new Palette("Ель", "ель|елов", Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
                    Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE),
            new Palette("Берёза", "берез", Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB,
                    Blocks.BIRCH_PLANKS, Blocks.COBBLESTONE, Blocks.BIRCH_DOOR, Blocks.BIRCH_FENCE),
            new Palette("Тёмный дуб", "темн", Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS,
                    Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_PLANKS, Blocks.COBBLESTONE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_FENCE),
            new Palette("Вишня", "вишн", Blocks.CHERRY_PLANKS, Blocks.CHERRY_LOG, Blocks.CHERRY_STAIRS, Blocks.CHERRY_SLAB,
                    Blocks.CHERRY_PLANKS, Blocks.COBBLESTONE, Blocks.CHERRY_DOOR, Blocks.CHERRY_FENCE),
            new Palette("Акация", "акац", Blocks.ACACIA_PLANKS, Blocks.ACACIA_LOG, Blocks.ACACIA_STAIRS, Blocks.ACACIA_SLAB,
                    Blocks.ACACIA_PLANKS, Blocks.COBBLESTONE, Blocks.ACACIA_DOOR, Blocks.ACACIA_FENCE),
            new Palette("Камень", "камен", Blocks.STONE_BRICKS, Blocks.OAK_LOG, Blocks.STONE_BRICK_STAIRS,
                    Blocks.STONE_BRICK_SLAB, Blocks.OAK_PLANKS, Blocks.COBBLESTONE, Blocks.OAK_DOOR, Blocks.OAK_FENCE),
            new Palette("Песчаник", "песчан", Blocks.SANDSTONE, Blocks.OAK_LOG, Blocks.SANDSTONE_STAIRS,
                    Blocks.SANDSTONE_SLAB, Blocks.OAK_PLANKS, Blocks.SANDSTONE, Blocks.OAK_DOOR, Blocks.OAK_FENCE)};

    private final Map<BlockPos, BlockState> map = new LinkedHashMap<>();
    private final BlockPos origin;
    private final Direction forward, right;
    private final Palette p;

    private Builds(BlockPos origin, Direction forward, Palette p) {
        this.origin = origin;
        this.forward = forward;
        this.right = forward.getClockWise();
        this.p = p;
    }

    private void set(int x, int y, int z, BlockState state) {
        map.put(origin.relative(forward, z).relative(right, x).above(y), state);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private BlockState facing(Block block, Direction direction) {
        return block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
    }

    private void door(int x, int z, Block door) {
        set(x, 0, z, facing(door, forward));
        set(x, 1, z, facing(door, forward).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    private void house(int w, int depth, int height) {
        int hw = w / 2;
        for (int x = -hw; x <= hw; x++) {
            for (int z = 0; z < depth; z++) {
                set(x, -1, z, p.floor());
                boolean sideX = Math.abs(x) == hw, sideZ = z == 0 || z == depth - 1;
                for (int y = 0; y < height; y++) {
                    boolean window = y % 4 == 1 && (sideX ? z % 3 == 2 : Math.abs(x) == Math.max(1, hw - 1));
                    if (sideX && sideZ) set(x, y, z, p.frame());
                    else if (sideX || sideZ) set(x, y, z, window ? Blocks.GLASS_PANE : y == 0 ? p.base() : p.wall());
                    else set(x, y, z, Blocks.AIR);
                }
            }
        }
        // двускатная крыша со свесом
        for (int i = 0; i <= hw + 1; i++) {
            int left = -hw - 1 + i, far = hw + 1 - i, y = height - 1 + i;
            for (int z = -1; z <= depth; z++) {
                if (left < far) {
                    set(left, y, z, facing(p.roof(), right));
                    set(far, y, z, facing(p.roof(), right.getOpposite()));
                } else {
                    set(left, y, z, p.slab());
                }
            }
            for (int x = left + 1; x < far; x++) {
                set(x, y, 0, p.wall());
                set(x, y, depth - 1, p.wall());
            }
        }
        door(0, 0, p.door());
        // обстановка: кровать, верстак, печь, сундук, свет
        set(-hw + 1, 0, depth - 3, facing(Blocks.RED_BED, forward));
        set(-hw + 1, 0, depth - 2, facing(Blocks.RED_BED, forward).setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        set(hw - 1, 0, depth - 2, Blocks.CRAFTING_TABLE);
        set(hw - 1, 0, depth - 3, facing(Blocks.FURNACE, right.getOpposite()));
        if (depth > 6) set(hw - 1, 0, depth - 4, facing(Blocks.CHEST, right.getOpposite()));
        set(-hw + 1, 0, 1, Blocks.TORCH);
        set(hw - 1, 0, 1, Blocks.TORCH);
        set(-1, 0, -1, Blocks.TORCH);
        set(1, 0, -1, Blocks.TORCH);
    }

    private void tower(int w, int height, Block window) {
        int hw = w / 2;
        for (int x = -hw; x <= hw; x++) {
            for (int z = 0; z < w; z++) {
                set(x, -1, z, p.floor());
                boolean sideX = Math.abs(x) == hw, sideZ = z == 0 || z == w - 1;
                for (int y = 0; y < height; y++) {
                    if (sideX && sideZ) set(x, y, z, p.frame());
                    else if (sideX || sideZ)
                        set(x, y, z, y % 4 == 2 && (x == 0 || z == hw) ? window : y < 2 ? p.base() : p.wall());
                    else set(x, y, z, y % 4 == 3 ? p.floor() : Blocks.AIR);
                }
                set(x, height, z, sideX || sideZ ? p.base() : p.floor());
                if ((sideX || sideZ) && (x + z) % 2 == 0) set(x, height + 1, z, p.base());
            }
        }
        for (int y = 0; y <= height; y++) set(0, y, w - 2, facing(Blocks.LADDER, forward.getOpposite()));
        door(0, 0, p.door());
        set(-hw + 1, 0, 1, Blocks.TORCH);
        set(hw - 1, height + 1, 1, Blocks.TORCH);
    }

    static List<Part> parts(String arg, BlockPos origin, Direction forward) {
        String[] f = arg.split(",");
        Builds b = new Builds(origin, forward, PALETTES[Integer.parseInt(f[1])]);
        switch (f[0]) {
            case "cozy" -> b.house(7, 7, 4);
            case "family" -> b.house(9, 11, 4);
            case "big" -> b.house(11, 11, 5);
            case "hut" -> b.house(5, 6, 3);
            case "long" -> b.house(7, 15, 4);
            case "two" -> {
                b.house(9, 9, 8);
                for (int x = -3; x <= 3; x++) for (int z = 1; z <= 7; z++) b.set(x, 3, z, b.p.floor());
                for (int y = 0; y <= 3; y++) b.set(0, y, 7, b.facing(Blocks.LADDER, forward.getOpposite()));
                b.set(-2, 4, 1, Blocks.TORCH);
                b.set(2, 4, 6, Blocks.BOOKSHELF);
            }
            case "tower" -> b.tower(5, 12, Blocks.GLASS_PANE);
            case "mage" -> {
                b.tower(7, 16, Blocks.GLASS);
                for (int x = -2; x <= 2; x += 4) for (int z = 2; z <= 4; z++) b.set(x, 12, z, Blocks.BOOKSHELF);
                b.set(0, 12, 3, Blocks.CRAFTING_TABLE);
            }
            case "gazebo" -> {
                for (int x = -2; x <= 2; x++) {
                    for (int z = 0; z < 5; z++) {
                        b.set(x, -1, z, b.p.floor());
                        boolean edge = Math.abs(x) == 2 || z == 0 || z == 4;
                        boolean corner = Math.abs(x) == 2 && (z == 0 || z == 4);
                        if (corner) for (int y = 0; y < 3; y++) b.set(x, y, z, b.p.frame());
                        else if (edge && !(x == 0 && z == 0)) b.set(x, 0, z, b.p.fence());
                        b.set(x, 3, z, b.p.slab());
                        if (!edge) b.set(x, 4, z, b.p.slab());
                    }
                }
                b.set(-1, 0, 2, Blocks.TORCH);
            }
            case "bridge" -> {
                for (int z = 0; z < 16; z++) {
                    for (int x = -1; x <= 1; x++) b.set(x, -1, z, b.p.floor());
                    b.set(-2, -1, z, b.p.frame());
                    b.set(2, -1, z, b.p.frame());
                    b.set(-2, 0, z, b.p.fence());
                    b.set(2, 0, z, b.p.fence());
                    if (z % 5 == 0) {
                        b.set(-2, 1, z, Blocks.TORCH);
                        b.set(2, 1, z, Blocks.TORCH);
                    }
                }
            }
            case "wall" -> {
                for (int x = -8; x <= 8; x++) {
                    for (int y = 0; y < 5; y++) b.set(x, y, 0, Math.abs(x) % 8 == 0 ? b.p.frame() : y < 2 ? b.p.base() : b.p.wall());
                    if (x % 2 == 0) b.set(x, 5, 0, b.p.base());
                }
            }
            case "farm" -> {
                for (int x = -4; x <= 4; x++) {
                    for (int z = 0; z < 9; z++) b.set(x, -1, z, x == 0 && z == 4 ? Blocks.WATER : Blocks.FARMLAND);
                    b.set(x, -1, -1, Blocks.OAK_LOG);
                    b.set(x, -1, 9, Blocks.OAK_LOG);
                }
                for (int x = -4; x <= 4; x += 8) for (int z = -1; z <= 9; z += 10) b.set(x, 0, z, Blocks.TORCH);
            }
            case "pen" -> {
                for (int x = -4; x <= 4; x++) {
                    for (int z = 0; z < 9; z++) {
                        if (Math.abs(x) == 4 || z == 0 || z == 8) b.set(x, 0, z, Blocks.OAK_FENCE);
                    }
                }
                b.set(0, 0, 0, b.facing(Blocks.OAK_FENCE_GATE, forward));
                b.set(-4, 1, 0, Blocks.TORCH);
                b.set(4, 1, 8, Blocks.TORCH);
            }
            case "well" -> {
                for (int x = -1; x <= 1; x++) {
                    for (int z = 0; z < 3; z++) {
                        boolean middle = x == 0 && z == 1;
                        b.set(x, -1, z, middle ? Blocks.WATER : Blocks.COBBLESTONE);
                        if (!middle) b.set(x, 0, z, Blocks.COBBLESTONE);
                        b.set(x, 3, z, Blocks.COBBLESTONE_SLAB);
                    }
                }
                for (int x = -1; x <= 1; x += 2) for (int z = 0; z <= 2; z += 2) for (int y = 1; y < 3; y++) b.set(x, y, z, Blocks.OAK_FENCE);
            }
            case "fountain" -> {
                for (int x = -3; x <= 3; x++) {
                    for (int z = 0; z < 7; z++) {
                        b.set(x, -1, z, Blocks.STONE_BRICKS);
                        if (Math.abs(x) == 3 || z == 0 || z == 6) b.set(x, 0, z, Blocks.STONE_BRICKS);
                    }
                }
                for (int y = 0; y < 3; y++) b.set(0, y, 3, Blocks.STONE_BRICKS);
                b.set(0, 3, 3, Blocks.WATER);
            }
            case "portal" -> {
                for (int x = -1; x <= 2; x++) {
                    for (int y = -1; y <= 3; y++) {
                        boolean sideX = x == -1 || x == 2, sideY = y == -1 || y == 3;
                        if (sideX != sideY) b.set(x, y, 0, Blocks.OBSIDIAN);
                        else if (!sideX) b.set(x, y, 0, Blocks.AIR);
                    }
                }
                b.set(0, 0, 0, Blocks.FIRE);
            }
            default -> {}
        }
        List<Part> list = new ArrayList<>();
        b.map.forEach((pos, state) -> list.add(new Part(pos, state)));
        // сначала расчистка, потом блоки снизу вверх, в конце двери, свет и вода
        list.sort(Comparator.<Part>comparingInt(part -> order(part.state())).thenComparingInt(part -> part.pos().getY()));
        return list;
    }

    private static int order(BlockState s) {
        if (s.isAir()) return 0;
        Block b = s.getBlock();
        if (b == Blocks.WATER || b == Blocks.FIRE) return 3;
        if (b == Blocks.TORCH || b == Blocks.LADDER || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || s.hasProperty(BlockStateProperties.BED_PART)) return 2;
        return 1;
    }

    // какой предмет нужен, чтобы поставить блок
    static Item item(BlockState s) {
        if (s.isAir()) return null;
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return null;
        if (s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return null;
        if (s.getBlock() == Blocks.FARMLAND) return Items.DIRT;
        if (s.getBlock() == Blocks.WATER) return Items.WATER_BUCKET;
        if (s.getBlock() == Blocks.FIRE) return Items.FLINT_AND_STEEL;
        return s.getBlock().asItem();
    }

    static Map<Item, Integer> materials(Collection<Part> parts) {
        Map<Item, Integer> need = new LinkedHashMap<>();
        for (Part part : parts) {
            Item item = item(part.state());
            if (item == null) continue;
            if (item == Items.WATER_BUCKET || item == Items.FLINT_AND_STEEL) need.put(item, 1);
            else need.merge(item, 1, Integer::sum);
        }
        return need;
    }

    static Task parse(String text) {
        String[] words = Task.norm(text).split(" ");
        int design = -1, best = 0, color = 0;
        for (int i = 0; i < DESIGNS.length; i++) {
            int score = Task.score(words, DESIGNS[i].words());
            if (score > best) {
                best = score;
                design = i;
            }
        }
        if (design < 0) return null;
        best = 0;
        for (int i = 0; i < PALETTES.length; i++) {
            int score = Task.score(words, PALETTES[i].words());
            if (score > best) {
                best = score;
                color = i;
            }
        }
        String arg = DESIGNS[design].key() + "," + (DESIGNS[design].colored() ? color : 0);
        return Task.ALL.stream().filter(t -> t.arg().equals(arg)).findFirst().orElse(null);
    }
}
