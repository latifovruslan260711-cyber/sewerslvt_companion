package com.example.aicompanion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class Companion extends PathfinderMob {
    private static final int[] COUNTS = {8, 16, 32, 64};

    UUID owner;
    boolean stay;
    Task task;
    // 0-26 вещи, 27-53 кнопки меню
    private final SimpleContainer inv = new SimpleContainer(54);
    private final Set<BlockPos> skipped = new HashSet<>();
    private final Deque<BlockPos> plan = new ArrayDeque<>();
    private BlockPos target;
    private LivingEntity prey;
    private int count = 1, done, timer;
    private float progress;

    public Companion(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.literal("sewerslvt"));
        setCustomNameVisible(true);
        buttons();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ---------- меню ----------
    private void button(int slot, Item icon, String name) {
        ItemStack stack = new ItemStack(icon);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        inv.setItem(slot, stack);
    }

    private void buttons() {
        for (int i = 27; i < 36; i++) button(i, Items.STAINED_GLASS_PANE.purple(), " ");
        button(27, Items.PLAYER_HEAD, "§dЗдоровье " + (int) Math.ceil(getHealth()) + "/20, броня " + getArmorValue()
                + ", " + (task != null ? task.title + " " + done : stay ? "стою" : "иду за тобой"));
        button(29, Items.PAPER, "§eКоличество: " + COUNTS[count] + " (нажми)");
        button(31, Items.ARMOR_STAND, "§eСнять броню");
        for (Task t : Task.values()) button(t.slot, t.icon, "§b" + t.title);
    }

    void openMenu(ServerPlayer player) {
        if (!player.getUUID().equals(owner)) return;
        getNavigation().stop();
        buttons();
        player.openMenu(new SimpleMenuProvider((id, playerInv, p) ->
                new ChestMenu(MenuType.GENERIC_9x6, id, playerInv, inv, 6) {
                    @Override
                    public void clicked(int slot, int mouse, ContainerInput input, Player clicker) {
                        if (slot < 27 || slot >= 54) {
                            super.clicked(slot, mouse, input, clicker);
                            return;
                        }
                        if (input == ContainerInput.PICKUP && clicker instanceof ServerPlayer sp) press(sp, slot);
                        sendAllDataToRemote();
                    }

                    @Override
                    public boolean stillValid(Player p2) {
                        return isAlive() && p2.distanceToSqr(Companion.this) < 100;
                    }
                }, Component.literal("sewerslvt")));
    }

    private void press(ServerPlayer p, int slot) {
        if (slot == 29) count = (count + 1) % COUNTS.length;
        if (slot == 31) {
            for (EquipmentSlot s : EquipmentSlot.values()) {
                ItemStack worn = getItemBySlot(s);
                if (s.isArmor() && !worn.isEmpty()) {
                    ItemStack back = worn.copy();
                    if (!p.getInventory().add(back)) spawnAtLocation((ServerLevel) level(), back);
                    setItemSlot(s, ItemStack.EMPTY);
                }
            }
        }
        for (Task t : Task.values()) {
            if (t.slot == slot) {
                assign(p, t);
                p.closeContainer();
                return;
            }
        }
        buttons();
    }

    private void assign(ServerPlayer p, Task t) {
        reset();
        stay = t == Task.STAY;
        if (t == Task.STAY || t == Task.FOLLOW) return;
        task = t;
        if (t.builds()) blueprint(p, t);
        AiCompanion.say(p, "Делаю: " + t.title);
    }

    private void reset() {
        clearTarget();
        task = null;
        done = 0;
        skipped.clear();
        plan.clear();
        getNavigation().stop();
    }

    private void finish(ServerPlayer p, String text) {
        reset();
        AiCompanion.say(p, text);
    }

    // ---------- логика ----------
    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (tickCount % 20 == 0) survive(level);
        if (owner == null) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p == null || p.level() != level) return;
        if (p.containerMenu instanceof ChestMenu chest && chest.getContainer() == inv) {
            getNavigation().stop();
            return;
        }
        boolean hunting = task == Task.KILL;
        LivingEntity enemy = getHealth() < 6 && !hunting ? null : enemy(level, p, hunting ? 16 : 7, hunting);
        if (enemy != null) {
            if (fight(level, enemy) && hunting && ++done >= COUNTS[count]) finish(p, "Всех побила.");
            return;
        }
        if (task == null) {
            if (!stay && distanceTo(p) > 3) go(p);
            else getNavigation().stop();
            if (distanceTo(p) < 8) getLookControl().setLookAt(p);
            return;
        }
        if (tickCount % 10 == 0) pickUp(2);
        if (task.builds()) build(level, p);
        else if (task == Task.KILL) finish(p, "Врагов рядом нет.");
        else if (task == Task.HUNT) hunt(level, p);
        else if (task == Task.COLLECT) collect(p);
        else if (task == Task.GIVE) give(level, p);
        else mine(level, p);
    }

    private void go(Entity e) {
        if (tickCount % 10 == 0) getNavigation().moveTo(e, 1.2);
    }

    private void go(BlockPos pos) {
        if (tickCount % 10 == 0) getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.2);
    }

    // еда, регенерация, броня и внимание монстров
    private void survive(ServerLevel level) {
        if (tickCount % 80 == 0 && getHealth() < getMaxHealth()) heal(1);
        boolean ate = false;
        for (int i = 0; i < 27; i++) {
            ItemStack s = inv.getItem(i);
            var food = s.get(DataComponents.FOOD);
            if (!ate && food != null && getHealth() <= 14) {
                heal(food.nutrition());
                s.shrink(1);
                ate = true;
                continue;
            }
            var wear = s.get(DataComponents.EQUIPPABLE);
            if (wear != null && wear.slot().isArmor() && rank(s) > rank(getItemBySlot(wear.slot()))) {
                ItemStack old = getItemBySlot(wear.slot());
                setItemSlot(wear.slot(), s);
                inv.setItem(i, old);
            }
        }
        for (Monster m : level.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(10))) {
            if (!(m instanceof NeutralMob) && m.getTarget() == null && m.hasLineOfSight(this)) m.setTarget(this);
        }
    }

    private static int rank(ItemStack s) {
        if (s.isEmpty()) return 0;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        String[] order = {"leather", "golden", "chainmail", "copper", "iron", "diamond", "netherite"};
        for (int i = 0; i < order.length; i++) if (id.startsWith(order[i])) return i + 1;
        return id.startsWith("turtle") ? 4 : 0;
    }

    private LivingEntity enemy(ServerLevel level, ServerPlayer p, double range, boolean ordered) {
        LivingEntity attacker = p.getLastHurtByMob();
        if (attacker != null && attacker != this && attacker.isAlive() && !(attacker instanceof Player)
                && distanceTo(attacker) < 16) return attacker;
        return level.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(range), m -> m.isAlive()
                        && hasLineOfSight(m) && (ordered || (!(m instanceof NeutralMob) && !(m instanceof Creeper))))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean fight(ServerLevel level, LivingEntity enemy) {
        getLookControl().setLookAt(enemy);
        if (distanceTo(enemy) > 2.5) {
            go(enemy);
        } else if (tickCount % 15 == 0) {
            equip(s -> s.is(ItemTags.SWORDS) ? 2f : s.is(ItemTags.AXES) ? 1f : 0f);
            doHurtTarget(level, enemy);
            return !enemy.isAlive();
        }
        return false;
    }

    private void equip(java.util.function.Function<ItemStack, Float> score) {
        float best = score.apply(getMainHandItem());
        int slot = -1;
        for (int i = 0; i < 27; i++) {
            float s = score.apply(inv.getItem(i));
            if (s > best) {
                best = s;
                slot = i;
            }
        }
        if (slot >= 0) {
            ItemStack old = getMainHandItem();
            setItemSlot(EquipmentSlot.MAINHAND, inv.getItem(slot));
            inv.setItem(slot, old);
        }
    }

    // ---------- добыча ----------
    private boolean wanted(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity()) return false;
        if (task == Task.FARM) return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        boolean tag = task.target.startsWith("#");
        Identifier id = Identifier.parse(tag ? task.target.substring(1) : task.target);
        return tag ? state.is(TagKey.create(Registries.BLOCK, id))
                : BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    private boolean exposed(BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level().getBlockState(n).getCollisionShape(level(), n).isEmpty()) return true;
        }
        return false;
    }

    private void clearTarget() {
        if (target != null) level().destroyBlockProgress(getId(), target, -1);
        target = null;
        prey = null;
        progress = 0;
        timer = 0;
    }

    private void mine(ServerLevel level, ServerPlayer p) {
        if (done >= COUNTS[count]) {
            finish(p, "Готово: " + task.title + ", " + done);
            return;
        }
        if (target == null) {
            if (tickCount % 10 != 0) return;
            BlockPos c = blockPosition();
            double best = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(c.offset(-20, -8, -20), c.offset(20, 12, 20))) {
                double d = pos.distSqr(c);
                if (d < best && !pos.equals(c.below()) && !skipped.contains(pos) && wanted(pos) && exposed(pos)) {
                    best = d;
                    target = pos.immutable();
                }
            }
            if (target == null) finish(p, "Больше не могу найти или нет инструмента. Добыто: " + done);
            return;
        }
        BlockState state = level.getBlockState(target);
        float hardness = state.getDestroySpeed(level, target);
        if (!wanted(target) || hardness < 0) {
            clearTarget();
            return;
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(target)) > 4.8) {
            go(target);
            if (++timer > 200) {
                skipped.add(target);
                clearTarget();
            }
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(target));
        equip(s -> (s.isCorrectToolForDrops(state) ? 100 : 0) + s.getDestroySpeed(state));
        ItemStack tool = getMainHandItem();
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            skipped.add(target);
            clearTarget();
            return;
        }
        progress += hardness == 0 ? 1 : tool.getDestroySpeed(state) / hardness / 30;
        level.destroyBlockProgress(getId(), target, (int) Math.min(9, progress * 10));
        if (progress < 1) return;

        List<ItemStack> drops = Block.getDrops(state, level, target, null, this, tool);
        if (state.getBlock() instanceof CropBlock crop) {
            for (ItemStack drop : drops) {
                if (drop.is(crop.asItem())) {
                    drop.shrink(1);
                    break;
                }
            }
            level.setBlockAndUpdate(target, crop.getStateForAge(0));
        } else {
            level.destroyBlock(target, false, this);
        }
        for (ItemStack drop : drops) store(level, drop);
        if (hardness > 0) tool.hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
        done++;
        clearTarget();
    }

    private void store(ServerLevel level, ItemStack stack) {
        ItemStack rest = inv.addItem(stack);
        if (!rest.isEmpty()) spawnAtLocation(level, rest);
    }

    // ---------- строительство ----------
    private void blueprint(ServerPlayer p, Task t) {
        Direction forward = p.getDirection(), right = forward.getClockWise();
        BlockPos start = p.blockPosition().relative(forward, 2);
        int half = t == Task.TOWER || t == Task.BRIDGE ? 1 : t == Task.HOUSE ? 2 : 3;
        int depth = t == Task.BRIDGE ? 12 : t == Task.WALL ? 1 : t == Task.PLATFORM ? 7 : half * 2 + 1;
        int height = t == Task.TOWER ? 6 : t == Task.HOUSE ? 4 : t == Task.WALL ? 3 : 1;
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < depth; z++) {
                for (int x = -half; x <= half; x++) {
                    boolean edge = Math.abs(x) == half || z == 0 || z == depth - 1;
                    boolean door = x == 0 && z == 0 && y < 2 && (t == Task.HOUSE || t == Task.TOWER);
                    boolean roof = t == Task.HOUSE && y == 3;
                    if (door || ((t == Task.HOUSE || t == Task.TOWER) && !edge && !roof)) continue;
                    int up = t == Task.BRIDGE || t == Task.PLATFORM ? -1 : y;
                    plan.add(start.relative(forward, z).relative(right, x).above(up));
                }
            }
        }
    }

    private void build(ServerLevel level, ServerPlayer p) {
        BlockPos pos = plan.peek();
        if (pos == null) {
            finish(p, "Построила! Блоков: " + done);
            return;
        }
        if (!level.getBlockState(pos).canBeReplaced()) {
            plan.poll();
            return;
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 5 && ++timer < 100) {
            go(pos);
            return;
        }
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        if (tickCount % 6 != 0) return;
        for (int i = 0; i < 27; i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof BlockItem item) {
                BlockState state = item.getBlock().defaultBlockState();
                if (!state.hasBlockEntity() && state.isCollisionShapeFullBlock(level, pos)) {
                    level.setBlockAndUpdate(pos, state);
                    s.shrink(1);
                    plan.poll();
                    timer = 0;
                    done++;
                    return;
                }
            }
        }
        finish(p, "Кончились блоки. Положи мне ещё (доски, камень, земля) и нажми задачу снова.");
    }

    // ---------- охота и вещи ----------
    private void hunt(ServerLevel level, ServerPlayer p) {
        if (prey == null || !prey.isAlive()) {
            Set<String> food = Set.of("cow", "pig", "sheep", "chicken", "rabbit");
            prey = level.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(20), a -> a.isAlive()
                            && !a.isBaby() && !a.hasCustomName()
                            && food.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath()))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            timer = 0;
        }
        if (done >= COUNTS[count] || prey == null || ++timer > 600) finish(p, "Охота окончена: " + done);
        else if (fight(level, prey)) done++;
    }

    private ItemEntity pickUp(double range) {
        ItemEntity next = null;
        for (ItemEntity item : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(range),
                i -> i.isAlive() && !i.hasPickUpDelay() && inv.canAddItem(i.getItem()))) {
            if (distanceTo(item) <= 2) {
                ItemStack rest = inv.addItem(item.getItem().copy());
                if (rest.isEmpty()) item.discard();
                else item.setItem(rest);
            } else if (next == null || distanceTo(item) < distanceTo(next)) {
                next = item;
            }
        }
        return next;
    }

    private void collect(ServerPlayer p) {
        ItemEntity item = pickUp(12);
        if (item == null || ++timer > 600) finish(p, "Всё собрала.");
        else go(item);
    }

    private void give(ServerLevel level, ServerPlayer p) {
        if (distanceTo(p) > 3) {
            go(p);
            return;
        }
        for (int i = 0; i < 27; i++) {
            ItemStack stack = inv.removeItemNoUpdate(i);
            if (!stack.isEmpty()) spawnAtLocation(level, stack);
        }
        finish(p, "Держи.");
    }

    void dropAll() {
        if (!(level() instanceof ServerLevel level)) return;
        for (int i = 0; i < 27; i++) {
            ItemStack stack = inv.removeItemNoUpdate(i);
            if (!stack.isEmpty()) spawnAtLocation(level, stack);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = getItemBySlot(slot);
            if (!stack.isEmpty()) spawnAtLocation(level, stack);
            setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        dropAll();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("Owner", UUIDUtil.CODEC, owner);
        out.putBoolean("Stay", stay);
        NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int i = 0; i < 27; i++) items.set(i, inv.getItem(i));
        ContainerHelper.saveAllItems(out, items);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        owner = in.read("Owner", UUIDUtil.CODEC).orElse(null);
        stay = in.getBooleanOr("Stay", false);
        NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, items);
        for (int i = 0; i < 27; i++) inv.setItem(i, items.get(i));
    }
}
