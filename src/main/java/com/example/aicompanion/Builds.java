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
            new Design("villa", "Вилла с пристройкой", "painting", "вилл|коттедж|пристройк", true),
            new Design("manor", "Особняк", "diamond", "особняк", true),
            new Design("japan", "Японский дом", "cherry_sapling", "японск", true),
            new Design("pagoda", "Пагода", "bell", "пагод", true),
            new Design("castle", "Замок", "iron_bars", "замок|замк", true),
            new Design("barn", "Амбар", "hay_block", "амбар|сарай", true),
            new Design("modern", "Современный", "glass", "современ|модерн", true),
            new Design("light", "Маяк", "lantern", "маяк", true),
            new Design("chapel", "Часовня", "golden_apple", "часовн|церк", true),
            new Design("stilts", "Дом на сваях", "bamboo", "свая|сваях|на дереве", true),
            new Design("family", "Семейный дом", "red_bed", "семейн", true),
            new Design("big", "Большой дом", "bookshelf", "больш дом", true),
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
    private int shiftX, shiftZ;
    private final Direction forward, right;
    private final Palette p;

    private Builds(BlockPos origin, Direction forward, Palette p) {
        this.origin = origin;
        this.forward = forward;
        this.right = forward.getClockWise();
        this.p = p;
    }

    private void set(int x, int y, int z, BlockState state) {
        map.put(origin.relative(forward, z + shiftZ).relative(right, x + shiftX).above(y), state);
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

    private BlockState beam(Direction along) {
        BlockState log = p.frame().defaultBlockState();
        return log.hasProperty(BlockStateProperties.AXIS)
                ? log.setValue(BlockStateProperties.AXIS, along.getAxis()) : log;
    }

    private void walls(int hw, int depth, int height) {
        for (int x = -hw; x <= hw; x++) {
            for (int z = 0; z < depth; z++) {
                set(x, -1, z, p.floor());
                boolean sideX = Math.abs(x) == hw, sideZ = z == 0 || z == depth - 1;
                for (int y = 0; y < height; y++) {
                    boolean row = y % 4 == 1 || (height % 4 == 0 && y % 4 == 2);
                    boolean window = row && (sideX ? z % 4 == 2 || z % 4 == 3 : Math.abs(x) == Math.max(1, hw - 1));
                    if (sideX && sideZ) set(x, y, z, p.frame());
                    else if (y == height - 1 && (sideX || sideZ)) set(x, y, z, beam(sideX ? forward : right));
                    else if (sideX || sideZ) set(x, y, z, window ? Blocks.GLASS_PANE : y == 0 ? p.base() : p.wall());
                    else set(x, y, z, Blocks.AIR);
                }
            }
        }
        // каменный фундамент вокруг дома
        for (int x = -hw - 1; x <= hw + 1; x++) {
            set(x, -1, -1, p.base());
            set(x, -1, depth, p.base());
        }
        for (int z = 0; z < depth; z++) {
            set(-hw - 1, -1, z, p.base());
            set(hw + 1, -1, z, p.base());
        }
    }

    private void roof(int hw, int depth, int height) {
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
                set(x, y, 0, x == 0 && i == 2 ? Blocks.GLASS_PANE : p.wall());
                set(x, y, depth - 1, p.wall());
            }
        }
    }

    private void porch() {
        for (int x = -2; x <= 2; x++) {
            set(x, -1, -1, p.floor());
            set(x, -1, -2, p.floor());
            set(x, 2, -1, p.slab());
            set(x, 2, -2, p.slab());
        }
        for (int x = -2; x <= 2; x += 4) {
            set(x, 0, -2, p.fence());
            set(x, 1, -2, p.fence());
            set(x, 3, -2, Blocks.TORCH);
        }
    }

    private void furniture(int hw, int depth) {
        set(-hw + 1, 0, depth - 3, facing(Blocks.RED_BED, forward));
        set(-hw + 1, 0, depth - 2, facing(Blocks.RED_BED, forward).setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        set(hw - 1, 0, depth - 2, Blocks.CRAFTING_TABLE);
        set(hw - 1, 0, depth - 3, facing(Blocks.FURNACE, right.getOpposite()));
        if (depth > 6) {
            set(hw - 1, 0, depth - 4, facing(Blocks.CHEST, right.getOpposite()));
            set(-hw + 1, 0, 1, p.fence());
            set(-hw + 1, 1, 1, Blocks.TORCH);
        } else {
            set(-hw + 1, 0, 1, Blocks.TORCH);
        }
        set(hw - 1, 0, 1, Blocks.TORCH);
    }

    private void house(int w, int depth, int height) {
        int hw = w / 2;
        walls(hw, depth, height);
        roof(hw, depth, height);
        if (hw >= 3) {
            porch();
            // дымоход над печью
            for (int y = 0; y <= height + 2; y++) set(hw, y, depth - 3, Blocks.COBBLESTONE);
        }
        door(0, 0, p.door());
        furniture(hw, depth);
    }

    // ярус пагоды: стены и широкая плоская крыша
    private void tier(int hw, int base, int walls) {
        int depth = hw * 2 + 1, z0 = 4 - hw;
        for (int x = -hw; x <= hw; x++) {
            for (int z = z0; z < z0 + depth; z++) {
                boolean sideX = Math.abs(x) == hw, sideZ = z == z0 || z == z0 + depth - 1;
                for (int y = base; y < base + walls; y++) {
                    if (sideX && sideZ) set(x, y, z, p.frame());
                    else if (sideX || sideZ) set(x, y, z, y == base + 1 && (x + z) % 2 == 0 ? Blocks.GLASS_PANE : p.wall());
                    else set(x, y, z, Blocks.AIR);
                }
            }
        }
        int top = base + walls;
        for (int x = -hw - 2; x <= hw + 2; x++) {
            for (int z = z0 - 2; z < z0 + depth + 2; z++) {
                boolean rim = Math.abs(x) == hw + 2 || z == z0 - 2 || z == z0 + depth + 1;
                boolean corner = Math.abs(x) == hw + 2 && (z == z0 - 2 || z == z0 + depth + 1);
                set(x, top, z, rim ? p.slab().defaultBlockState() : p.floor().defaultBlockState());
                if (corner) set(x, top + 1, z, Blocks.TORCH);
            }
        }
    }

    private void extra(String key) {
        switch (key) {
            case "villa" -> {
                house(9, 9, 4);
                shiftX = 6;
                walls(2, 7, 3);
                roof(2, 7, 3);
                shiftX = 0;
                set(4, 0, 3, Blocks.AIR);
                set(4, 1, 3, Blocks.AIR);
                set(6, 0, 5, Blocks.BOOKSHELF);
                set(7, 0, 5, Blocks.BOOKSHELF);
            }
            case "manor" -> {
                house(13, 11, 8);
                for (int x = -5; x <= 5; x++) for (int z = 1; z <= 9; z++) set(x, 3, z, p.floor());
                for (int y = 0; y <= 3; y++) set(0, y, 9, facing(Blocks.LADDER, forward.getOpposite()));
                for (int x = -4; x <= 4; x += 2) set(x, 4, 9, Blocks.BOOKSHELF);
                set(-5, 4, 1, Blocks.TORCH);
                set(5, 4, 1, Blocks.TORCH);
            }
            case "japan" -> {
                for (int x = -6; x <= 6; x++) for (int z = -2; z <= 10; z++) set(x, -1, z, p.base());
                tier(4, 0, 3);
                door(0, 0, p.door());
                set(-3, 0, 6, facing(Blocks.RED_BED, forward));
                set(-3, 0, 7, facing(Blocks.RED_BED, forward).setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
                set(3, 0, 7, Blocks.CRAFTING_TABLE);
                set(3, 0, 1, Blocks.TORCH);
            }
            case "pagoda" -> {
                tier(4, 0, 4);
                tier(3, 5, 3);
                tier(2, 9, 3);
                set(0, 13, 4, p.fence());
                set(0, 14, 4, Blocks.TORCH);
                door(0, 0, p.door());
                for (int y = 0; y <= 11; y++) set(0, y, 5, facing(Blocks.LADDER, forward.getOpposite()));
                for (int y = 0; y <= 11; y++) set(0, y, 6, p.frame());
            }
            case "castle" -> {
                for (int x = -8; x <= 8; x++) {
                    for (int z = 0; z <= 16; z++) {
                        boolean edge = Math.abs(x) == 8 || z == 0 || z == 16;
                        set(x, -1, z, p.base());
                        for (int y = 0; y < 6; y++) set(x, y, z, edge && y < 5 ? (y < 2 ? p.base() : p.wall()).defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
                        if (edge && (x + z) % 2 == 0) set(x, 5, z, p.base());
                    }
                }
                for (int cx = -8; cx <= 8; cx += 16) {
                    for (int cz = 0; cz <= 16; cz += 16) {
                        for (int x = -2; x <= 2; x++) {
                            for (int z = -2; z <= 2; z++) {
                                boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                                for (int y = 0; y < 9; y++) {
                                    if (corner) set(cx + x, y, cz + z, p.frame());
                                    else if (edge) set(cx + x, y, cz + z, y == 6 && (x == 0 || z == 0) ? Blocks.GLASS_PANE : p.base());
                                }
                                set(cx + x, 9, cz + z, p.floor());
                                if (edge && (x + z) % 2 == 0) set(cx + x, 10, cz + z, p.base());
                            }
                        }
                        set(cx, 10, cz, Blocks.TORCH);
                    }
                }
                for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) set(x, y, 0, Blocks.AIR);
                set(-2, 3, -1, Blocks.AIR);
                set(-3, 0, -1, Blocks.TORCH);
                set(3, 0, -1, Blocks.TORCH);
            }
            case "barn" -> {
                walls(4, 11, 5);
                roof(4, 11, 5);
                for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) set(x, y, 0, Blocks.AIR);
                for (int x = -3; x <= 3; x += 6) {
                    for (int z = 2; z <= 8; z++) set(x, 0, z, p.fence());
                    set(x, 1, 5, Blocks.TORCH);
                }
                set(-2, 2, -1, Blocks.TORCH);
                set(2, 2, -1, Blocks.TORCH);
            }
            case "modern" -> {
                walls(5, 9, 4);
                for (int x = -3; x <= 3; x++) if (x != 0) for (int y = 0; y < 3; y++) set(x, y, 0, Blocks.GLASS_PANE);
                for (int x = -6; x <= 6; x++) for (int z = -2; z <= 9; z++) set(x, 4, z, p.slab());
                for (int x = -5; x <= 1; x++) {
                    for (int z = 3; z < 9; z++) {
                        boolean edge = x == -5 || x == 1 || z == 3 || z == 8;
                        for (int y = 4; y < 7; y++) if (edge) set(x, y, z, y == 5 ? Blocks.GLASS_PANE : p.wall());
                        set(x, 7, z, p.slab());
                    }
                }
                door(0, 0, p.door());
                furniture(5, 9);
            }
            case "light" -> {
                for (int x = -3; x <= 3; x++) {
                    for (int z = 0; z <= 6; z++) {
                        int d = Math.abs(x) + Math.abs(z - 3);
                        boolean edge = (Math.abs(x) == 3 || Math.abs(z - 3) == 3 || d == 4) && d <= 4;
                        if (d <= 4) set(x, -1, z, p.base());
                        for (int y = 0; y < 16; y++) if (edge) set(x, y, z, (y / 3) % 2 == 0 ? p.base() : p.wall());
                        if (d <= 4) set(x, 16, z, p.floor());
                        if (edge) for (int y = 17; y < 20; y++) set(x, y, z, Blocks.GLASS);
                        if (d <= 4) set(x, 20, z, p.slab());
                    }
                }
                for (int x = -1; x <= 1; x++) for (int z = 2; z <= 4; z++) set(x, 17, z, Blocks.TORCH);
                for (int y = 0; y <= 16; y++) set(0, y, 5, facing(Blocks.LADDER, forward.getOpposite()));
                door(0, 0, p.door());
            }
            case "chapel" -> {
                walls(3, 13, 5);
                roof(3, 13, 5);
                for (int x = -1; x <= 1; x++) {
                    for (int z = 0; z <= 2; z++) {
                        for (int y = 5; y < 12; y++) if (x != 0 || z != 1) set(x, y, z, y == 10 ? Blocks.GLASS_PANE : p.wall());
                        set(x, 12, z, p.slab());
                    }
                }
                set(0, 12, 1, p.frame());
                set(0, 13, 1, p.frame());
                set(0, 14, 1, Blocks.TORCH);
                door(0, 0, p.door());
                for (int z = 3; z <= 9; z += 2) for (int x = -2; x <= 2; x++) if (x != 0) set(x, 0, z, facing(p.roof(), forward.getOpposite()));
                set(-1, 0, 11, Blocks.TORCH);
                set(1, 0, 11, Blocks.TORCH);
            }
            case "stilts" -> {
                for (int x = -3; x <= 3; x += 6) for (int z = 0; z <= 6; z += 6) for (int y = 0; y < 5; y++) set(x, y, z, p.frame());
                shiftZ = 0;
                for (int x = -4; x <= 4; x++) for (int z = -1; z <= 7; z++) set(x, 4, z, p.floor());
                for (int x = -3; x <= 3; x++) {
                    for (int z = 0; z <= 6; z++) {
                        boolean sideX = Math.abs(x) == 3, sideZ = z == 0 || z == 6;
                        for (int y = 5; y < 8; y++) {
                            if (sideX && sideZ) set(x, y, z, p.frame());
                            else if (sideX || sideZ) set(x, y, z, y == 6 && (x + z) % 2 == 0 ? Blocks.GLASS_PANE : p.wall());
                        }
                        set(x, 8, z, p.slab());
                    }
                }
                set(0, 5, 0, facing(p.door(), forward));
                set(0, 6, 0, facing(p.door(), forward).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                for (int y = 0; y < 5; y++) {
                    set(0, y, -1, p.frame());
                    set(0, y, -2, facing(Blocks.LADDER, forward.getOpposite()));
                }
                set(2, 5, 5, Blocks.CRAFTING_TABLE);
                set(-2, 5, 5, Blocks.TORCH);
            }
            default -> {}
        }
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
            default -> b.extra(f[0]);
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
