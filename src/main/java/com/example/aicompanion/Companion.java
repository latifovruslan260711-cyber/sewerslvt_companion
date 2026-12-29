package com.example.aicompanion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.minecraft.world.entity.monster.Enemy;

import java.util.*;

public class Companion extends PathfinderMob {
    private static final EntityDataAccessor<String> STATUS =
            SynchedEntityData.defineId(Companion.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<Integer> FOOD =
            SynchedEntityData.defineId(Companion.class, EntityDataSerializers.INT);

    UUID owner;
    boolean stay;
    Task task;
    record Step(Task task, int count) {}

    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(Companion.class, EntityDataSerializers.INT);
    final Deque<Step> queue = new ArrayDeque<>();
    private int action;
    private boolean toolTried;
    int amount = 16;
    private float exhaustion;
    private final Deque<BlockPos> plan = new ArrayDeque<>();
    final SimpleContainer inv = new SimpleContainer(27);
    private final Set<BlockPos> skipped = new HashSet<>();
    private BlockPos target;
    private int done, timer;
    private float progress;
    private boolean needTool;
    private LivingEntity prey;

    public Companion(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.literal("sewerslvt"));
        setCustomNameVisible(true);
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATUS, "Иду за тобой");
        builder.define(FOOD, 20);
        builder.define(ACTION, 0);
    }

    String status() {
        return entityData.get(STATUS);
    }

    // 1 добывает, 2 дерётся, 3 крафтит или строит
    int action() {
        return entityData.get(ACTION);
    }

    int food() {
        return entityData.get(FOOD);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && p.getUUID().equals(owner)) AiCompanion.open(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    void assign(ServerPlayer p, Task t) {
        queue.clear();
        toolTried = false;
        start(p, new Step(t, amount));
    }

    private void start(ServerPlayer p, Step step) {
        reset();
        Task t = step.task();
        amount = step.count();
        stay = t.arg().equals("stay");
        switch (t.arg()) {
            case "follow" -> AiCompanion.say(p, "ok", "Уже иду!");
            case "stay" -> AiCompanion.say(p, "ok", "Хорошо, жду тебя здесь.");
            case "stop" -> {
                queue.clear();
                AiCompanion.say(p, "ok", "Всё, остановилась.");
            }
            default -> {
                if (t.kind() == Task.Kind.CHAIN) {
                    String[] parts = t.arg().split(",");
                    for (int i = parts.length - 1; i >= 0; i--) {
                        String[] f = parts[i].split("=");
                        Task next = f[0].startsWith("@") ? Task.craft("minecraft:" + f[0].substring(1), 3) : Task.byTitle(f[0]);
                        queue.addFirst(new Step(next, Integer.parseInt(f[1])));
                    }
                    start(p, queue.poll());
                    return;
                }
                task = t;
                if (t.kind() == Task.Kind.BUILD) blueprint(p, t);
                AiCompanion.say(p, "ok", "Уже делаю: " + t.title() + ".");
            }
        }
    }

    private void reset() {
        clearTarget();
        task = null;
        done = 0;
        skipped.clear();
        plan.clear();
        needTool = false;
        getNavigation().stop();
    }

    private void clearTarget() {
        if (target != null) level().destroyBlockProgress(getId(), target, -1);
        target = null;
        prey = null;
        progress = 0;
        timer = 0;
    }

    private void finish(ServerPlayer p, String text) {
        reset();
        if (!text.isEmpty()) AiCompanion.say(p, "done", text);
        Step next = queue.poll();
        if (next != null) start(p, next);
    }

    private void go(Entity e) {
        if (tickCount % 10 == 0) getNavigation().moveTo(e, 1.2);
    }

    @Override
    protected void customServerAiStep() {
        action = 0;
        think();
        entityData.set(ACTION, action);
    }

    private void think() {
        if (tickCount % 20 == 0) survive();
        entityData.set(STATUS, task != null ? task.title() + ": " + done : stay ? "Жду на месте" : "Иду за тобой");
        if (owner == null) return;
        ServerPlayer p = getServer().getPlayerList().getPlayer(owner);
        if (p == null || p.level() != level()) return;
        if (p.containerMenu instanceof CompanionMenu) {
            getNavigation().stop();
            getLookControl().setLookAt(p);
            return;
        }
        setSprinting(food() > 6 && task == null && distanceTo(p) > 8);
        boolean hunting = task != null && task.kind() == Task.Kind.KILL;
        LivingEntity enemy = hunting ? victim() : null;
        if (enemy == null) enemy = nearestEnemy(6, false);
        if (enemy != null) {
            if (fight(enemy) && hunting && ++done >= amount) finish(p, "Всех победила!");
            return;
        }
        if (task == null) {
            if (!stay && distanceTo(p) > 3) go(p);
            else {
                getNavigation().stop();
                if (distanceTo(p) < 8) getLookControl().setLookAt(p);
            }
            return;
        }
        if (!task.arg().equals("give") && tickCount % 10 == 0) pickUp(1.5);
        switch (task.kind()) {
            case BUILD -> build(p);
            case KILL -> finish(p, "Таких врагов рядом нет.");
            case HUNT -> hunt(p);
            case MINE -> mine(p);
            case CRAFT -> craft(p);
            case CMD -> {
                if (task.arg().equals("collect")) collect(p);
                else give(p);
            }
        }
    }

    private LivingEntity victim() {
        return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(20), m -> m.isAlive() && m != this
                        && m instanceof Enemy && hasLineOfSight(m) && isType(m, task.arg()))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private static boolean isType(Entity e, String id) {
        return id.isEmpty() || BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(id);
    }

    // голод, еда и регенерация как у игрока
    private void survive() {
        if (!getNavigation().isDone()) exhaustion += isSprinting() ? 0.4f : 0.02f;
        int food = food();
        if (tickCount % 80 == 0) {
            if (food >= 18 && getHealth() < getMaxHealth()) {
                heal(1);
                exhaustion += 6;
            } else if (food == 0 && getHealth() > 1) {
                hurt(damageSources().starve(), 1);
            }
        }
        while (exhaustion >= 4) {
            exhaustion -= 4;
            food = Math.max(0, food - 1);
        }
        if (food <= 16) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                FoodProperties props = s.get(DataComponents.FOOD);
                if (props != null) {
                    food = Math.min(20, food + props.nutrition());
                    s.shrink(1);
                    break;
                }
            }
        }
        entityData.set(FOOD, food);
        for (Monster m : level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(10))) {
            if (!(m instanceof NeutralMob) && m.getTarget() == null && m.hasLineOfSight(this)) m.setTarget(this);
        }
    }

    private LivingEntity nearestEnemy(double range, boolean ordered) {
        return level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(range), m -> m.isAlive()
                        && hasLineOfSight(m) && (ordered || (!(m instanceof NeutralMob) && !(m instanceof Creeper))))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean fight(LivingEntity enemy) {
        getLookControl().setLookAt(enemy);
        if (distanceTo(enemy) <= 3) action = 2;
        if (distanceTo(enemy) > 3 || !hasLineOfSight(enemy)) {
            go(enemy);
        } else if (tickCount % 13 == 0) {
            equip(s -> s.getItem() instanceof SwordItem ? 2f : s.getItem() instanceof AxeItem ? 1f : 0f);
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(enemy);
            exhaustion += 0.1f;
            getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
            return !enemy.isAlive();
        }
        return false;
    }

    // кладёт в руку лучший по оценке предмет
    private void equip(java.util.function.Function<ItemStack, Float> score) {
        float best = score.apply(getMainHandItem());
        int slot = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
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

    private boolean wanted(BlockPos pos, Task t) {
        BlockState state = level().getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity()) return false;
        if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) return false;
        String id = t.arg();
        if (id.startsWith("^")) {
            if (!level().getBlockState(pos.below()).is(state.getBlock())) return false;
            id = id.substring(1);
        }
        if (id.startsWith("#"))
            return state.is(TagKey.create(Registries.BLOCK, ResourceLocation.parse(id.substring(1))));
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals(id);
    }

    // только открытые блоки, чтобы не копать сквозь стены
    private boolean exposed(BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level().getBlockState(n).getCollisionShape(level(), n).isEmpty()) return true;
        }
        return false;
    }

    private void mine(ServerPlayer p) {
        ServerLevel level = (ServerLevel) level();
        if (done >= amount) {
            finish(p, "Готово! " + task.title() + ": " + done + ".");
            return;
        }
        if (target == null) {
            if (tickCount % 10 != 0) return;
            BlockPos c = blockPosition();
            target = BlockPos.findClosestMatch(c, 20, 10, pos -> !pos.equals(c.below()) && !skipped.contains(pos)
                    && wanted(pos, task) && exposed(pos)).map(BlockPos::immutable).orElse(null);
            if (target == null) {
                if (needTool && !toolTried) {
                    // сначала делает кирку, потом возвращается к добыче
                    toolTried = true;
                    queue.addFirst(new Step(task, amount - done));
                    queue.addFirst(new Step(Task.craft("minecraft:iron_pickaxe,minecraft:stone_pickaxe,minecraft:wooden_pickaxe", 2), 1));
                    finish(p, "Сначала добуду материалы, подожди немножко.");
                } else {
                    finish(p, needTool ? "Мне нужен инструмент получше." : "Больше не вижу такого рядом.");
                }
            }
            return;
        }
        if (!wanted(target, task)) {
            clearTarget();
            return;
        }
        // рука достаёт на 4.5 блока и не проходит сквозь стены
        BlockPos dig = target;
        var hit = level.clip(new ClipContext(getEyePosition(), Vec3.atCenterOf(target),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(target)) dig = hit.getBlockPos();
        BlockState state = level.getBlockState(dig);
        if (getEyePosition().distanceTo(Vec3.atCenterOf(dig)) > 4.5
                || (!dig.equals(target) && !state.is(BlockTags.LEAVES))) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.15);
            if (++timer > 200) {
                skipped.add(target);
                clearTarget();
            }
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(dig));
        equip(s -> (s.isCorrectToolForDrops(state) ? 100 : 0) + s.getDestroySpeed(state));
        ItemStack tool = getMainHandItem();
        float hardness = state.getDestroySpeed(level, dig);
        if (hardness < 0 || (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state))) {
            needTool = true;
            skipped.add(target);
            clearTarget();
            return;
        }
        action = 1;
        if (tickCount % 5 == 0) swing(InteractionHand.MAIN_HAND);
        progress += hardness == 0 ? 1 : tool.getDestroySpeed(state) / hardness / 30;
        level.destroyBlockProgress(getId(), dig, (int) Math.min(9, progress * 10));
        if (progress < 1) return;

        List<ItemStack> drops = Block.getDrops(state, level, dig, null, this, tool);
        if (state.getBlock() instanceof CropBlock crop) {
            for (ItemStack drop : drops) {
                if (drop.is(crop.asItem())) {
                    drop.shrink(1);
                    break;
                }
            }
            level.setBlockAndUpdate(dig, crop.getStateForAge(0));
        } else {
            level.destroyBlock(dig, false, this);
        }
        for (ItemStack drop : drops) {
            ItemStack rest = inv.addItem(drop);
            if (!rest.isEmpty()) spawnAtLocation(rest);
        }
        if (hardness > 0) tool.hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
        exhaustion += 0.005f;
        level.destroyBlockProgress(getId(), dig, -1);
        progress = 0;
        if (dig.equals(target)) {
            done++;
            clearTarget();
        }
    }

    private void blueprint(ServerPlayer p, Task t) {
        Direction forward = p.getDirection(), right = forward.getClockWise();
        BlockPos start = p.blockPosition().relative(forward, 2);
        String[] f = t.arg().split(",");
        String shape = f[0];
        int width = Integer.parseInt(f[1]), height = Integer.parseInt(f[2]), depth = Integer.parseInt(f[3]);
        int half = width / 2;
        for (int y = 0; y < (shape.equals("stairs") ? depth : height); y++) {
            for (int z = 0; z < depth; z++) {
                for (int x = -half; x <= half; x++) {
                    boolean edge = Math.abs(x) == half || z == 0 || z == depth - 1;
                    boolean door = (shape.equals("house") || (shape.equals("ring") && height > 1)) && x == 0 && z == 0 && y < 2;
                    boolean place = switch (shape) {
                        case "house" -> !door && (edge || y == height - 1);
                        case "ring" -> !door && edge;
                        case "stairs" -> y == z;
                        case "pyramid" -> Math.abs(x) <= half - y && z >= y && z < depth - y;
                        default -> true;
                    };
                    if (place) plan.add(start.relative(forward, z).relative(right, x)
                            .above(shape.equals("floor") ? -1 : y));
                }
            }
        }
    }

    private void build(ServerPlayer p) {
        BlockPos pos = plan.peek();
        if (pos == null) {
            finish(p, "Я всё построила! Тебе нравится?");
            return;
        }
        if (!level().getBlockState(pos).canBeReplaced()) {
            plan.poll();
            return;
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 4.5 && ++timer < 100) {
            if (tickCount % 10 == 0) getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.15);
            return;
        }
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        action = 3;
        if (tickCount % 6 != 0) return;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof BlockItem item) {
                BlockState state = item.getBlock().defaultBlockState();
                if (!state.hasBlockEntity() && state.isCollisionShapeFullBlock(level(), pos)) {
                    swing(InteractionHand.MAIN_HAND);
                    level().setBlockAndUpdate(pos, state);
                    s.shrink(1);
                    plan.poll();
                    timer = 0;
                    done++;
                    return;
                }
            }
        }
        finish(p, "У меня кончились блоки.");
    }

    private void hunt(ServerPlayer p) {
        if (prey == null || !prey.isAlive()) {
            Set<String> food = Set.of("cow", "pig", "sheep", "chicken", "rabbit");
            prey = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24), a -> a.isAlive() && a != this
                            && !a.isBaby() && !a.hasCustomName()
                            && (task.arg().isEmpty() ? food.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath())
                            : isType(a, task.arg())))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            timer = 0;
        }
        if (done >= amount || prey == null || ++timer > 600) finish(p, "Охота окончена.");
        else if (fight(prey)) done++;
    }

    @Override
    protected void hurtArmor(DamageSource source, float damage) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            getItemBySlot(slot).hurtAndBreak(Math.max(1, (int) damage / 4), this, slot);
        }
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

    private void give(ServerPlayer p) {
        if (distanceTo(p) > 3) {
            go(p);
            return;
        }
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.removeItemNoUpdate(i);
            if (!stack.isEmpty()) spawnAtLocation(stack);
        }
        finish(p, "Держи.");
    }

    Component inventoryText() {
        var out = Component.empty();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) out.append(s.getHoverName()).append(" x" + s.getCount() + "  ");
        }
        return out;
    }

    private boolean near(Block block) {
        return BlockPos.findClosestMatch(blockPosition(), 4, 2, pos -> level().getBlockState(pos).is(block)).isPresent();
    }

    private void place(Block block) {
        BlockPos pos = BlockPos.findClosestMatch(blockPosition(), 3, 1, p -> !p.equals(blockPosition())
                && level().getBlockState(p).canBeReplaced() && level().getBlockState(p.below()).isSolid()).orElse(null);
        if (pos != null) level().setBlockAndUpdate(pos, block.defaultBlockState());
        else spawnAtLocation(new ItemStack(block));
    }

    private void craft(ServerPlayer p) {
        action = 3;
        if (tickCount % 6 == 0) swing(InteractionHand.MAIN_HAND);
        if (++timer < 30) return;
        List<ItemStack> have = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) have.add(inv.getItem(i));
        net.minecraft.world.item.Item missing = null, made = null;
        Crafting plan = null;
        for (String id : task.arg().split(",")) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            Crafting attempt = Crafting.plan((ServerLevel) level(), have, item, amount,
                    near(Blocks.CRAFTING_TABLE), near(Blocks.FURNACE));
            if (attempt.ok) {
                plan = attempt;
                made = item;
                break;
            }
            if (missing == null) missing = attempt.missing;
        }
        if (plan != null) {
            inv.clearContent();
            for (ItemStack stack : plan.items) {
                if (stack.isEmpty()) continue;
                ItemStack rest = inv.addItem(stack);
                if (!rest.isEmpty()) spawnAtLocation(rest);
            }
            if (plan.table) place(Blocks.CRAFTING_TABLE);
            if (plan.furnace) place(Blocks.FURNACE);
            AiCompanion.say(p, "done", "Скрафтила!", made.getDescription());
            finish(p, "");
            return;
        }
        Task gather = Crafting.gatherFor(missing);
        int retries = Integer.parseInt(task.stems());
        if (gather != null && retries > 0) {
            queue.addFirst(new Step(Task.craft(task.arg(), retries - 1), amount));
            queue.addFirst(new Step(gather, 12));
            finish(p, "Сначала добуду материалы, подожди немножко.");
        } else {
            if (missing != null) AiCompanion.say(p, "fail", "Мне не хватает материалов:", missing.getDescription());
            else AiCompanion.say(p, "fail", "Мне не хватает материалов:");
            queue.clear();
            finish(p, "");
        }
    }

    void dropAll() {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.removeItemNoUpdate(i);
            if (!stack.isEmpty()) spawnAtLocation(stack);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = getItemBySlot(slot);
            if (!stack.isEmpty()) spawnAtLocation(stack);
            setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        dropAll();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && owner != null) {
            ServerPlayer p = getServer().getPlayerList().getPlayer(owner);
            if (p != null) AiCompanion.say(p, "Я погибла на " + blockPosition().toShortString() + ". Вернуть: /ai spawn");
        }
        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Stay", stay);
        tag.putInt("Food", food());
        tag.put("Inv", inv.createTag(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        stay = tag.getBoolean("Stay");
        if (tag.contains("Food")) entityData.set(FOOD, tag.getInt("Food"));
        inv.fromTag(tag.getList("Inv", 10), registryAccess());
        setCustomName(Component.literal("sewerslvt"));
    }
}
