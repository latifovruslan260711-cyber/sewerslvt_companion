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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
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
    private final Set<String> tried = new HashSet<>();
    List<Step> lastSteps = List.of();
    private BlockPos home;
    int amount = 16;
    private float exhaustion;
    private final Deque<BlockPos> spots = new ArrayDeque<>(); // что копать или куда идти
    private final Deque<Builds.Part> site = new ArrayDeque<>();
    private final List<Builds.Part> unfinished = new ArrayList<>();
    private List<Builds.Part> saved;
    private Task savedTask;
    private boolean prepared, supplied, stalled, armorOff, cleared;
    private BlockPos lastPos, breaking;
    private LivingEntity focus;
    private int draw, dancing, cooldown;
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
        run(p, List.of(new Step(t, amount)));
    }

    void run(ServerPlayer p, List<Step> steps) {
        queue.clear();
        tried.clear();
        supplied = false;
        queue.addAll(steps);
        lastSteps = List.copyOf(steps);
        start(p, queue.poll());
    }

    void rememberHome(ServerPlayer p) {
        home = p.blockPosition();
        AiCompanion.say(p, "ok", "Запомнила это место.");
    }

    void goHome(ServerPlayer p) {
        if (home == null) {
            AiCompanion.say(p, "ok", "Я ещё не знаю, где дом. Скажи: запомни это место.");
            return;
        }
        queue.clear();
        reset();
        stay = true;
        teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        AiCompanion.say(p, "ok", "Иду домой.");
    }

    int count(String ids) {
        int total = 0;
        for (String id : ids.split(",")) total += inv.countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
        return total;
    }

    private void done(ServerPlayer p, String text) {
        AiCompanion.say(p, "ok", text);
        finish(p, "");
    }

    private void start(ServerPlayer p, Step step) {
        reset();
        Task t = step.task();
        amount = step.count();
        stay = t.arg().equals("stay");
        switch (t.arg()) {
            case "follow" -> done(p, AiCompanion.pick("Уже иду!", "Бегу за тобой!", "Иду-иду!", "Я рядом, пошли!"));
            case "stay" -> AiCompanion.say(p, "ok", AiCompanion.pick("Хорошо, жду тебя здесь.", "Стою и жду.", "Ладно, никуда не ухожу."));
            case "stop" -> {
                queue.clear();
                AiCompanion.say(p, "ok", "Всё, остановилась.");
            }
            case "come" -> {
                teleportTo(p.getX(), p.getY(), p.getZ());
                done(p, "Бегу к тебе!");
            }
            case "jump" -> {
                getJumpControl().jump();
                done(p, "Оп!");
            }
            case "dance" -> {
                dancing = 100;
                done(p, "Танцую!");
            }
            case "eat" -> done(p, snack() ? "Вкусно!" : "У меня нет еды.");
            case "armor_on" -> {
                armorOff = false;
                wearArmor();
                done(p, "Надела броню.");
            }
            case "armor_off" -> {
                armorOff = true;
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (slot.isArmor() && !getItemBySlot(slot).isEmpty()) {
                        store(getItemBySlot(slot).copy());
                        setItemSlot(slot, ItemStack.EMPTY);
                    }
                }
                done(p, "Сняла броню.");
            }
            case "resume" -> {
                if (saved == null) {
                    done(p, "Нечего достраивать.");
                    return;
                }
                task = savedTask;
                cleared = true;
                site.addAll(saved);
                saved = null;
            }
            default -> {
                task = t;
                if (t.kind() == Task.Kind.BUILD) {
                    Direction f = p.getDirection();
                    site.addAll(Builds.parts(t.arg(), p.blockPosition().relative(f, 5), f));
                    cleared = false;
                }
                if (t.kind() == Task.Kind.DIG) planDig(p, t.arg());
                if (t.kind() == Task.Kind.CRAFT) {
                    var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(t.arg().split(",")[0]));
                    AiCompanion.say(p, "ok", "Крафчу:", item.getDescription());
                } else if (t.kind() != Task.Kind.CMD) AiCompanion.say(p, "ok", AiCompanion.pick("Уже делаю: ", "Хорошо, занимаюсь: ", "Сейчас всё будет: ", "Поняла, берусь: ") + t.title() + ".");
            }
        }
    }

    private void reset() {
        clearTarget();
        task = null;
        done = 0;
        skipped.clear();
        spots.clear();
        site.clear();
        unfinished.clear();
        needTool = false;
        prepared = false;
        focus = null;
        getNavigation().stop();
    }

    private void clearProgress() {
        if (breaking != null) level().destroyBlockProgress(getId(), breaking, -1);
        breaking = null;
        progress = 0;
    }

    private void clearTarget() {
        clearProgress();
        target = null;
        prey = null;
        timer = 0;
    }

    private void finish(ServerPlayer p, String text) {
        // после добычи выбирается из ямы обратно к хозяину
        if (queue.isEmpty() && task != null && (task.kind() == Task.Kind.MINE || task.kind() == Task.Kind.DIG)
                && p.level() == level() && (p.getY() - getY() > 2 || distanceTo(p) > 10)) {
            teleportTo(p.getX(), p.getY(), p.getZ());
        }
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
        if (tickCount % 100 == 0) care(p);
        if (dancing > 0) {
            dancing--;
            action = 5;
            setYRot(getYRot() + 18);
            setYBodyRot(getYRot());
            if (dancing % 20 == 0) getJumpControl().jump();
            return;
        }
        setSprinting(food() > 6 && task == null && distanceTo(p) > 8);
        boolean hunting = task != null && task.kind() == Task.Kind.KILL;
        if (focus != null && !focus.isAlive()) {
            focus = null;
            if (hunting && ++done >= amount) {
                finish(p, "Всех победила!");
                return;
            }
        }
        LivingEntity enemy = hunting ? victim() : null;
        if (enemy == null) enemy = nearestEnemy(hasBow() ? 16 : 7, false);
        LivingEntity attacker = p.getLastHurtByMob();
        if (enemy == null && attacker != null && attacker != this && attacker.isAlive()
                && !(attacker instanceof Player) && distanceTo(attacker) < 16) enemy = attacker;
        if (enemy != null) {
            focus = enemy;
            fight(enemy);
            return;
        }
        draw = 0;
        if (task == null) {
            if (!stay && distanceTo(p) > 3) {
                go(p);
                // застряла в яме или за стеной — переносится к хозяину
                if (tickCount % 60 == 0) {
                    if (blockPosition().equals(lastPos) && distanceTo(p) > 7 && p.onGround()) teleportTo(p.getX(), p.getY(), p.getZ());
                    lastPos = blockPosition();
                }
            } else {
                getNavigation().stop();
                if (distanceTo(p) < 8) getLookControl().setLookAt(p);
            }
            return;
        }
        if (!task.arg().startsWith("give") && tickCount % 10 == 0) pickUp(1.5);
        switch (task.kind()) {
            case BUILD -> build(p);
            case KILL -> finish(p, "Таких врагов рядом нет.");
            case HUNT -> hunt(p);
            case MINE -> mine(p);
            case CRAFT -> craft(p);
            case DIG -> digging(p);
            case CMD -> command(p);
        }
    }

    // заботится о хозяине
    private void care(ServerPlayer p) {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        long time = level().getDayTime() % 24000;
        if (time > 12500 && time < 12700) {
            cooldown = 20;
            AiCompanion.say(p, "ok", "Уже темнеет, будь осторожен.");
        } else if (p.getHealth() < 8 && distanceTo(p) < 8) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).has(DataComponents.FOOD)) {
                    spawnAtLocation(inv.removeItem(i, 1));
                    cooldown = 8;
                    AiCompanion.say(p, "ok", "Держи, поешь!");
                    return;
                }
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

    private static int rank(ItemStack s) {
        if (s.isEmpty()) return 0;
        String id = path(s);
        String[] order = {"leather", "golden", "chainmail", "iron", "diamond", "netherite"};
        for (int i = 0; i < order.length; i++) if (id.startsWith(order[i])) return i + 1;
        return 1;
    }

    private static String path(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
    }

    private void wearArmor() {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof ArmorItem armor && rank(s) > rank(getItemBySlot(armor.getEquipmentSlot()))) {
                ItemStack old = getItemBySlot(armor.getEquipmentSlot());
                setItemSlot(armor.getEquipmentSlot(), s);
                inv.setItem(i, old);
            }
        }
    }

    private boolean snack() {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            FoodProperties props = s.get(DataComponents.FOOD);
            if (props != null && (food() < 20 || getHealth() < getMaxHealth())) {
                entityData.set(FOOD, Math.min(20, food() + props.nutrition()));
                heal(props.nutrition() / 2f);
                s.shrink(1);
                return true;
            }
        }
        return false;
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
        entityData.set(FOOD, food);
        if (food <= 16 || getHealth() < 12) snack();
        if (!armorOff) wearArmor();
        for (Monster m : level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(10))) {
            if (!(m instanceof NeutralMob) && m.getTarget() == null && m.hasLineOfSight(this)) m.setTarget(this);
        }
    }

    private LivingEntity nearestEnemy(double range, boolean ordered) {
        return level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(range), m -> m.isAlive()
                        && hasLineOfSight(m) && (ordered || (!(m instanceof NeutralMob) && (hasBow() || !(m instanceof Creeper)))))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean has(java.util.function.Predicate<ItemStack> test) {
        if (test.test(getMainHandItem())) return true;
        for (int i = 0; i < inv.getContainerSize(); i++) if (test.test(inv.getItem(i))) return true;
        return false;
    }

    private boolean hasBow() {
        return has(s -> s.is(Items.BOW)) && inv.countItem(Items.ARROW) > 0;
    }

    private void fight(LivingEntity enemy) {
        getLookControl().setLookAt(enemy, 30, 30);
        double distance = distanceTo(enemy);
        if (hasBow() && (distance > 5 || enemy instanceof Creeper) && hasLineOfSight(enemy)) {
            getNavigation().stop();
            equip(s -> s.is(Items.BOW) ? 100f : 0f);
            action = 4;
            if (++draw >= 22) {
                draw = 0;
                Arrow arrow = new Arrow(level(), this, new ItemStack(Items.ARROW), getMainHandItem().copy());
                double dx = enemy.getX() - getX(), dz = enemy.getZ() - getZ();
                double dy = enemy.getY(0.33) - arrow.getY();
                arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.8f, 2);
                level().addFreshEntity(arrow);
                inv.removeItemType(Items.ARROW, 1);
            }
            return;
        }
        draw = 0;
        if (distance <= 3) action = 2;
        if (distance > 3 || !hasLineOfSight(enemy)) {
            go(enemy);
        } else if (tickCount % 13 == 0) {
            equip(s -> path(s).endsWith("_sword") ? 20f + rank(s) : path(s).endsWith("_axe") ? 10f + rank(s) : 0f);
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(enemy);
            exhaustion += 0.1f;
            getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
        }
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

    private boolean solid(BlockPos pos) {
        return !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty();
    }

    // природные блоки можно убирать, чужие постройки нельзя
    private boolean natural(BlockPos pos) {
        BlockState s = level().getBlockState(pos);
        if (s.hasBlockEntity() || s.getDestroySpeed(level(), pos) < 0) return false;
        for (Direction d : Direction.values()) {
            if (level().getFluidState(pos.relative(d)).is(FluidTags.LAVA)) return false;
        }
        return s.is(BlockTags.STONE_ORE_REPLACEABLES) || s.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)
                || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.LEAVES) || s.is(BlockTags.BASE_STONE_NETHER)
                || s.is(Tags.Blocks.ORES) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SANDSTONE)
                || s.is(Blocks.END_STONE) || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.canBeReplaced();
    }

    // один шаг прокопа к цели: возвращает мешающий блок или идёт вперёд
    private BlockPos tunnel(BlockPos goal) {
        BlockPos feet = blockPosition();
        int dx = goal.getX() - feet.getX(), dz = goal.getZ() - feet.getZ(), dy = goal.getY() - feet.getY();
        if (dx == 0 && dz == 0) {
            BlockPos pos = dy < 0 ? feet.below() : feet.above(2);
            return solid(pos) ? pos : null;
        }
        Direction d = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos front = feet.relative(d);
        List<BlockPos> need = dy < 0 ? List.of(front.above(), front, front.below())
                : dy > 1 ? List.of(feet.above(2), front.above(2), front.above()) : List.of(front.above(), front);
        for (BlockPos pos : need) if (solid(pos)) return pos;
        BlockPos next = dy < 0 ? front.below() : dy > 1 ? front.above() : front;
        getMoveControl().setWantedPosition(next.getX() + 0.5, next.getY(), next.getZ() + 0.5, 1);
        return null;
    }

    // подходит к блоку; возвращает то, что сейчас нужно ломать
    private BlockPos approach(BlockPos goal) {
        var hit = level().clip(new ClipContext(getEyePosition(), Vec3.atCenterOf(goal),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        BlockPos dig = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : goal;
        if (getEyePosition().distanceTo(Vec3.atCenterOf(dig)) <= 4.5 && (dig.equals(goal) || natural(dig))) {
            getNavigation().stop();
            return dig;
        }
        if (tickCount % 20 == 0) {
            stalled = blockPosition().equals(lastPos);
            lastPos = blockPosition();
        }
        if (!stalled) {
            if (tickCount % 10 == 0) getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.15);
            return null;
        }
        getNavigation().stop();
        BlockPos obstacle = tunnel(goal);
        return obstacle != null && natural(obstacle) ? obstacle : null;
    }

    // 1 блок сломан, 0 ещё ломает, -1 нечем
    private int breakStep(BlockPos pos) {
        ServerLevel level = (ServerLevel) level();
        if (!pos.equals(breaking)) {
            clearProgress();
            breaking = pos;
        }
        BlockState state = level.getBlockState(pos);
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        equip(s -> (s.isCorrectToolForDrops(state) ? 100 : 0) + s.getDestroySpeed(state));
        ItemStack tool = getMainHandItem();
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state))) return -1;
        action = 1;
        if (tickCount % 5 == 0) swing(InteractionHand.MAIN_HAND);
        progress += hardness == 0 ? 1 : tool.getDestroySpeed(state) / hardness / 30;
        level.destroyBlockProgress(getId(), pos, (int) Math.min(9, progress * 10));
        if (progress < 1) return 0;

        List<ItemStack> drops = Block.getDrops(state, level, pos, null, this, tool);
        if (state.getBlock() instanceof CropBlock crop) {
            for (ItemStack drop : drops) {
                if (drop.is(crop.asItem())) {
                    drop.shrink(1);
                    break;
                }
            }
            level.setBlockAndUpdate(pos, crop.getStateForAge(0));
        } else {
            level.destroyBlock(pos, false, this);
        }
        for (ItemStack drop : drops) store(drop);
        if (hardness > 0) tool.hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
        exhaustion += 0.005f;
        clearProgress();
        return 1;
    }

    private void store(ItemStack stack) {
        ItemStack rest = inv.addItem(stack);
        if (!rest.isEmpty()) spawnAtLocation(rest);
    }

    private static String toolFor(String arg) {
        if (arg.contains("log") || arg.contains("stem")) return "axe";
        if (arg.contains("ore") || arg.contains("debris") || Set.of("stone", "cobblestone", "deepslate", "andesite", "diorite",
                "granite", "tuff", "calcite", "sandstone", "#terracotta", "obsidian", "netherrack", "basalt", "blackstone",
                "end_stone", "mossy_cobblestone", "amethyst_cluster", "tunnel", "stairs", "room").contains(arg)) return "pickaxe";
        if (arg.contains("dirt") || arg.contains("sand") || arg.equals("gravel") || arg.equals("clay")
                || arg.equals("pit") || arg.equals("flat")) return "shovel";
        return null;
    }

    // делает инструмент перед работой; false — сначала пошла за материалами
    private boolean ensureTool(ServerPlayer p) {
        String tool = toolFor(task.arg());
        if (tool == null || has(s -> path(s).endsWith("_" + tool))) return true;
        for (String tier : new String[]{"diamond", "iron", "stone", "wooden"}) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(tier + "_" + tool));
            if (tryCraft(item, 1)) {
                AiCompanion.say(p, "ok", "Сделала инструмент.", item.getDescription());
                return true;
            }
        }
        if (!tried.add(tool)) return true;
        queue.addFirst(new Step(task, amount));
        queue.addFirst(new Step(Task.craft("minecraft:stone_" + tool + ",minecraft:wooden_" + tool, 3), 1));
        queue.addFirst(new Step(Task.byTitle("Любое дерево"), 4));
        finish(p, "Сначала сделаю инструмент.");
        return false;
    }

    private BlockPos search(boolean onlyOpen) {
        BlockPos c = blockPosition();
        return BlockPos.findClosestMatch(c, onlyOpen ? 24 : 16, 12, pos -> !pos.equals(c.below()) && !skipped.contains(pos)
                && wanted(pos, task) && (onlyOpen ? exposed(pos) : natural(pos)) && !nearHouse(pos)).map(BlockPos::immutable).orElse(null);
    }

    private void mine(ServerPlayer p) {
        if (done >= amount) {
            finish(p, AiCompanion.pick("Готово! ", "Сделано! ", "Всё, закончила! ") + task.title() + ": " + done + ".");
            return;
        }
        if (!prepared) {
            prepared = true;
            if (!ensureTool(p)) return;
        }
        if (target == null) {
            if (tickCount % 10 != 0) return;
            target = search(true);
            // открытых нет — копает к скрытым
            if (target == null && ("pickaxe".equals(toolFor(task.arg())) || "shovel".equals(toolFor(task.arg()))))
                target = search(false);
            if (target == null) {
                if (needTool && tried.add("upgrade")) {
                    queue.addFirst(new Step(task, amount - done));
                    queue.addFirst(new Step(Task.craft("minecraft:iron_pickaxe,minecraft:stone_pickaxe", 3), 1));
                    finish(p, "Сначала сделаю инструмент.");
                } else {
                    finish(p, needTool ? "Мне нужен инструмент получше." : "Больше не вижу такого рядом.");
                }
            }
            return;
        }
        if (!wanted(target, task) || ++timer > 700) {
            skipped.add(target);
            clearTarget();
            return;
        }
        BlockPos dig = approach(target);
        if (dig == null) return;
        int result = breakStep(dig);
        if (result == -1) {
            needTool = true;
            skipped.add(target);
            clearTarget();
        } else if (result == 1 && dig.equals(target)) {
            done++;
            clearTarget();
        }
    }

    private void planDig(ServerPlayer p, String shape) {
        Direction f = p.getDirection(), r = f.getClockWise();
        BlockPos o = p.blockPosition();
        switch (shape) {
            case "tunnel" -> {
                for (int z = 1; z <= 20; z++) for (int y = 1; y >= 0; y--) spots.add(o.relative(f, z).above(y));
            }
            case "stairs" -> {
                for (int z = 1; z <= 16; z++) for (int y = 2; y >= 0; y--) spots.add(o.relative(f, z).above(y - z));
            }
            case "pit", "room", "flat" -> {
                int half = shape.equals("flat") ? 4 : 2, depth = shape.equals("flat") ? 9 : 5;
                int top = shape.equals("pit") ? -1 : shape.equals("room") ? 2 : 3, bottom = shape.equals("pit") ? -4 : 0;
                for (int y = top; y >= bottom; y--)
                    for (int z = 1; z <= depth; z++)
                        for (int x = -half; x <= half; x++) spots.add(o.relative(f, z).relative(r, x).above(y));
            }
            default -> {}
        }
    }

    private void digging(ServerPlayer p) {
        if (!prepared) {
            prepared = true;
            var keep = new ArrayList<>(spots);
            if (!ensureTool(p)) return;
            if (spots.isEmpty()) spots.addAll(keep);
        }
        BlockPos pos = spots.peek();
        for (int i = 0; i < 40 && pos != null && (!solid(pos) || !natural(pos)); i++) {
            spots.poll();
            pos = spots.peek();
            timer = 0;
        }
        if (pos == null) {
            finish(p, "Выкопала!");
            return;
        }
        if (++timer > 500) {
            spots.poll();
            timer = 0;
            return;
        }
        BlockPos dig = approach(pos);
        if (dig == null) return;
        int result = breakStep(dig);
        if (result == -1 || (result == 1 && dig.equals(pos))) {
            spots.poll();
            if (result == 1) done++;
            timer = 0;
        }
    }

    // растения, земля, камень и настоящие деревья; чужие постройки не трогаются
    private boolean nature(BlockPos pos) {
        BlockState s = level().getBlockState(pos);
        if (s.isAir() || s.hasBlockEntity() || !s.getFluidState().isEmpty()) return false;
        if (s.is(BlockTags.LEAVES))
            return !s.hasProperty(BlockStateProperties.PERSISTENT) || !s.getValue(BlockStateProperties.PERSISTENT);
        return natural(pos) || s.is(BlockTags.FLOWERS) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON)
                || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.VINE) || s.is(Blocks.SNOW);
    }

    // всё дерево целиком: стволы и крона, если у стволов есть природная листва
    private void addTree(BlockPos start, Set<BlockPos> out) {
        Set<BlockPos> tree = new LinkedHashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>(List.of(start));
        boolean leaves = false;
        while (!open.isEmpty() && tree.size() < 500) {
            BlockPos pos = open.poll();
            BlockState s = level().getBlockState(pos);
            boolean log = s.is(BlockTags.LOGS);
            boolean leaf = s.is(BlockTags.LEAVES) && nature(pos);
            if ((!log && !leaf) || !tree.add(pos)) continue;
            leaves |= leaf;
            if (log) {
                for (BlockPos n : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) open.add(n.immutable());
            } else if (pos.distSqr(start) < 100) {
                for (Direction d : Direction.values()) open.add(pos.relative(d));
            }
        }
        if (leaves) out.addAll(tree);
    }

    // что мешает стройке: только сам участок (с краем в 1 блок) и деревья на нём
    private void survey() {
        int minX = Integer.MAX_VALUE, minY = minX, minZ = minX, maxX = Integer.MIN_VALUE, maxY = maxX, maxZ = maxX;
        for (Builds.Part part : site) {
            BlockPos b = part.pos();
            minX = Math.min(minX, b.getX());
            maxX = Math.max(maxX, b.getX());
            minY = Math.min(minY, b.getY());
            maxY = Math.max(maxY, b.getY());
            minZ = Math.min(minZ, b.getZ());
            maxZ = Math.max(maxZ, b.getZ());
        }
        Set<BlockPos> found = new LinkedHashSet<>();
        for (int y = maxY + 1; y > minY; y--) {
            for (int x = minX - 1; x <= maxX + 1; x++) {
                for (int z = minZ - 1; z <= maxZ + 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level().getBlockState(pos).is(BlockTags.LOGS)) addTree(pos, found);
                    else if (nature(pos)) found.add(pos);
                }
            }
        }
        // сверху вниз
        found.stream().sorted(Comparator.comparingInt((BlockPos b) -> -b.getY())).forEach(spots::add);
    }

    // ломает по одному блоку, как игрок
    private void clearSite(ServerPlayer p) {
        ServerLevel level = (ServerLevel) level();
        if (spots.isEmpty()) {
            survey();
            if (spots.isEmpty()) {
                cleared = true;
                return;
            }
            AiCompanion.say(p, "ok", "Расчищаю площадку!");
        }
        BlockPos pos = spots.peek();
        while (pos != null && level.getBlockState(pos).isAir()) {
            spots.poll();
            pos = spots.peek();
            timer = 0;
        }
        if (pos == null) {
            cleared = true;
            return;
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 4.8 && timer < 80) {
            timer++;
            if (tickCount % 10 == 0) getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.2);
            return;
        }
        getNavigation().stop();
        int result = breakStep(pos);
        if (result == 0) return;
        if (result == -1) {
            // без кирки камень ломается долго
            action = 1;
            if (tickCount % 5 == 0) swing(InteractionHand.MAIN_HAND);
            if (++timer < 140) return;
            level.destroyBlock(pos, false, this);
        }
        spots.poll();
        timer = 0;
        if (spots.isEmpty()) cleared = true;
    }

    // не копает вплотную к постройкам игрока
    private boolean nearHouse(BlockPos pos) {
        for (BlockPos n : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2))) {
            BlockState s = level().getBlockState(n);
            if (s.is(BlockTags.PLANKS) || s.is(BlockTags.DOORS) || s.is(BlockTags.STAIRS) || s.is(Blocks.GLASS_PANE)
                    || s.is(Blocks.COBBLESTONE) && task.arg().contains("dirt")) return true;
        }
        return false;
    }

    // перед стройкой добывает и крафтит всё, чего не хватает
    private boolean supply() {
        ServerLevel level = (ServerLevel) level();
        List<Step> steps = new ArrayList<>();
        Builds.materials(site).forEach((item, need) -> {
            int lack = need - inv.countItem(item);
            if (lack <= 0 || item == Items.WATER_BUCKET) return;
            if (Crafting.hasRecipe(level, item)) {
                steps.add(new Step(Task.craft(BuiltInRegistries.ITEM.getKey(item).toString(), 6), lack));
            } else {
                Task gather = Crafting.gatherFor(item);
                if (gather != null) steps.add(new Step(gather, lack));
            }
        });
        if (steps.isEmpty()) return false;
        steps.add(new Step(Task.byTitle("Достроить"), 1));
        saved = new ArrayList<>(site);
        savedTask = task;
        for (int i = steps.size() - 1; i >= 0; i--) queue.addFirst(steps.get(i));
        return true;
    }

    private void build(ServerPlayer p) {
        ServerLevel level = (ServerLevel) level();
        boolean free = p.isCreative();
        if (!cleared) {
            clearSite(p);
            return;
        }
        if (!prepared) {
            prepared = true;
            if (!free && !supplied) {
                supplied = true;
                if (supply()) {
                    finish(p, "Сначала добуду материалы, подожди немножко.");
                    return;
                }
            }
        }
        for (int n = 0; n < 60; n++) {
            Builds.Part part = site.peek();
            if (part == null) {
                if (unfinished.isEmpty()) {
                    finish(p, "Готово! Я всё построила.");
                } else {
                    saved = new ArrayList<>(unfinished);
                    savedTask = task;
                    finish(p, "Построила, что смогла. Не хватило материалов, скажи достроить.");
                }
                return;
            }
            BlockPos pos = part.pos();
            BlockState want = part.state(), now = level.getBlockState(pos);
            boolean blocked = !now.canBeReplaced() && !natural(pos);
            if (now.getBlock() == want.getBlock() || blocked || (want.isAir() && now.isAir())) {
                site.poll();
                continue;
            }
            if (getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 4.5 && ++timer < 50) {
                if (tickCount % 10 == 0) getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.2);
                return;
            }
            getLookControl().setLookAt(Vec3.atCenterOf(pos));
            action = 3;
            if (tickCount % 3 != 0) return;
            swing(InteractionHand.MAIN_HAND);
            if (!now.isAir() && !now.canBeReplaced()) {
                for (ItemStack drop : Block.getDrops(now, level, pos, null, this, getMainHandItem())) store(drop);
                level.destroyBlock(pos, false, this);
            }
            var item = Builds.item(want);
            if (want.isAir()) {
                level.setBlockAndUpdate(pos, want);
            } else {
                if (!free && item != null) {
                    if (inv.countItem(item) == 0 && !tryCraft(item, 1)) {
                        unfinished.add(part);
                        site.poll();
                        continue;
                    }
                    if (item != Items.WATER_BUCKET && item != Items.FLINT_AND_STEEL) inv.removeItemType(item, 1);
                }
                putBlock(pos, want);
                done++;
            }
            site.poll();
            timer = 0;
            return;
        }
    }

    // двери и кровати ставятся сразу обеими половинами
    private void putBlock(BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof IronBarsBlock || block instanceof FenceBlock || block instanceof StairBlock)
            state = Block.updateFromNeighbourShapes(state, level(), pos);
        if (block instanceof DoorBlock && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
            level().setBlock(pos, state, 18);
            level().setBlock(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 3);
        } else if (block instanceof BedBlock && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT) {
            level().setBlock(pos, state, 18);
            level().setBlock(pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)),
                    state.setValue(BlockStateProperties.BED_PART, BedPart.HEAD), 3);
        } else {
            level().setBlock(pos, state, 3);
        }
    }

    private void command(ServerPlayer p) {
        String arg = task.arg();
        if (arg.equals("collect")) collect(p);
        else if (arg.equals("give")) give(p);
        else if (arg.startsWith("give:") || arg.startsWith("equip:") || arg.startsWith("place:")) useItem(p, arg);
        else if (arg.equals("torches") || arg.equals("plant")) visit(p, arg.equals("torches"));
        else if (arg.equals("store")) unload(p);
        else if (arg.startsWith("break:")) smash(p, arg.substring(6));
        else finish(p, "");
    }

    // "сломай верстак" или блок, на который смотрит игрок
    private void smash(ServerPlayer p, String what) {
        if (target == null) {
            if (what.equals("look")) {
                if (p.pick(8, 0, false) instanceof BlockHitResult hit && !level().getBlockState(hit.getBlockPos()).isAir())
                    target = hit.getBlockPos();
            } else {
                Set<String> ids = Set.of(what.split(","));
                target = BlockPos.findClosestMatch(p.blockPosition(), 10, 5, pos -> !level().getBlockState(pos).isAir()
                        && ids.contains(BuiltInRegistries.ITEM.getKey(level().getBlockState(pos).getBlock().asItem()).toString()))
                        .map(BlockPos::immutable).orElse(null);
            }
            if (target == null || level().getBlockState(target).getDestroySpeed(level(), target) < 0) {
                finish(p, "Не вижу такого рядом.");
                return;
            }
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(target)) > 4.5 && ++timer < 160) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.2);
            return;
        }
        int result = breakStep(target);
        if (result == -1) level().destroyBlock(target, true, this);
        if (result != 0) finish(p, "Сломала!");
    }

    // "дай", "возьми", "поставь": первый подходящий предмет из списка
    private void useItem(ServerPlayer p, String arg) {
        String[] ids = arg.substring(arg.indexOf(':') + 1).split(",");
        net.minecraft.world.item.Item item = null;
        for (String id : ids) {
            var candidate = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            if (has(s -> s.is(candidate))) {
                item = candidate;
                break;
            }
        }
        for (int i = 0; item == null && i < ids.length; i++) {
            var candidate = BuiltInRegistries.ITEM.get(ResourceLocation.parse(ids[i]));
            if (tryCraft(candidate, 1)) item = candidate;
        }
        if (item == null) {
            finish(p, "У меня этого нет.");
            return;
        }
        var found = item;
        if (arg.startsWith("equip:")) {
            if (found instanceof ArmorItem armor) {
                ItemStack old = getItemBySlot(armor.getEquipmentSlot());
                setItemSlot(armor.getEquipmentSlot(), inv.removeItemType(found, 1));
                store(old);
            } else {
                equip(s -> s.is(found) ? 1000f : 0f);
            }
            finish(p, "Готово!");
            return;
        }
        if (distanceTo(p) > 4) {
            go(p);
            return;
        }
        if (arg.startsWith("give:")) {
            ItemStack out = inv.removeItemType(found, amount);
            if (out.isEmpty() && getMainHandItem().is(found)) out = getMainHandItem().split(amount);
            spawnAtLocation(out);
            finish(p, "Держи.");
            return;
        }
        if (found instanceof BlockItem blockItem) {
            BlockPos front = p.pick(6, 0, false) instanceof BlockHitResult hit
                    && !level().getBlockState(hit.getBlockPos()).isAir()
                    ? hit.getBlockPos().relative(hit.getDirection()) : p.blockPosition().relative(p.getDirection(), 2);
            BlockPos pos = BlockPos.findClosestMatch(front, 3, 2, at -> !at.equals(p.blockPosition())
                    && !at.equals(blockPosition()) && level().getBlockState(at).canBeReplaced() && solid(at.below())).orElse(null);
            if (pos != null) {
                swing(InteractionHand.MAIN_HAND);
                putBlock(pos, blockItem.getBlock().defaultBlockState());
                inv.removeItemType(found, 1);
                finish(p, "Поставила!");
                return;
            }
        }
        finish(p, "У меня этого нет.");
    }

    // расставляет факелы или сажает семена по точкам вокруг
    private void visit(ServerPlayer p, boolean torches) {
        if (!prepared) {
            prepared = true;
            BlockPos c = blockPosition();
            if (torches) {
                if (inv.countItem(Items.TORCH) < 8) tryCraft(Items.TORCH, 16);
                for (int x = -10; x <= 10; x += 5) {
                    for (int z = -10; z <= 10; z += 5) {
                        for (int y = 4; y >= -4; y--) {
                            BlockPos at = c.offset(x, y, z);
                            if (level().getBlockState(at).isAir() && solid(at.below())) {
                                spots.add(at);
                                break;
                            }
                        }
                    }
                }
            } else {
                for (BlockPos at : BlockPos.betweenClosed(c.offset(-8, -3, -8), c.offset(8, 3, 8))) {
                    if (level().getBlockState(at).is(Blocks.FARMLAND) && level().getBlockState(at.above()).isAir())
                        spots.add(at.above().immutable());
                }
            }
        }
        int slot = -1;
        for (int i = 0; i < inv.getContainerSize() && slot < 0; i++) {
            ItemStack s = inv.getItem(i);
            boolean fits = torches ? s.is(Items.TORCH) : s.getItem() instanceof BlockItem b && b.getBlock() instanceof CropBlock;
            if (fits) slot = i;
        }
        BlockPos pos = spots.peek();
        if (pos == null || slot < 0) {
            finish(p, done == 0 ? "У меня этого нет." : torches ? "Расставила факелы!" : "Посадила!");
            return;
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 4.5 && ++timer < 60) {
            if (tickCount % 10 == 0) getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.15);
            return;
        }
        if (tickCount % 5 != 0) return;
        action = 3;
        ItemStack stack = inv.getItem(slot);
        if (level().getBlockState(pos).isAir() && stack.getItem() instanceof BlockItem item) {
            swing(InteractionHand.MAIN_HAND);
            level().setBlockAndUpdate(pos, item.getBlock().defaultBlockState());
            stack.shrink(1);
            done++;
        }
        spots.poll();
        timer = 0;
    }

    private void unload(ServerPlayer p) {
        if (target == null) {
            target = BlockPos.findClosestMatch(blockPosition(), 12, 5,
                    pos -> level().getBlockEntity(pos) instanceof Container).map(BlockPos::immutable).orElse(null);
            if (target == null) {
                finish(p, "Не вижу рядом сундука.");
                return;
            }
        }
        if (getEyePosition().distanceTo(Vec3.atCenterOf(target)) > 4.5 && ++timer < 200) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.15);
            return;
        }
        if (level().getBlockEntity(target) instanceof Container box) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack rest = HopperBlockEntity.addItem(null, box, inv.removeItemNoUpdate(i), null);
                inv.setItem(i, rest);
            }
        }
        finish(p, "Сложила всё в сундук.");
    }

    private void hunt(ServerPlayer p) {
        if (prey != null && !prey.isAlive()) {
            done++;
            prey = null;
        }
        if (prey == null) {
            Set<String> food = Set.of("cow", "pig", "sheep", "chicken", "rabbit");
            prey = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(32), a -> a.isAlive() && a != this
                            && !a.isBaby() && !a.hasCustomName()
                            && (task.arg().isEmpty() ? food.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath())
                            : isType(a, task.arg())))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            timer = 0;
        }
        if (done >= amount || prey == null || ++timer > 600) finish(p, "Охота окончена.");
        else {
            pickUp(3);
            fight(prey);
        }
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
        BlockPos pos = BlockPos.findClosestMatch(blockPosition(), 3, 1, at -> !at.equals(blockPosition())
                && level().getBlockState(at).canBeReplaced() && solid(at.below())).orElse(null);
        if (pos != null) level().setBlockAndUpdate(pos, block.defaultBlockState());
        else spawnAtLocation(new ItemStack(block));
    }

    private Crafting plan(net.minecraft.world.item.Item item, int count) {
        List<ItemStack> have = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) have.add(inv.getItem(i));
        return Crafting.plan((ServerLevel) level(), have, item, count, near(Blocks.CRAFTING_TABLE), near(Blocks.FURNACE));
    }

    private void apply(Crafting plan) {
        inv.clearContent();
        for (ItemStack stack : plan.items) if (!stack.isEmpty()) store(stack);
        if (plan.table) place(Blocks.CRAFTING_TABLE);
        if (plan.furnace) place(Blocks.FURNACE);
    }

    private boolean tryCraft(net.minecraft.world.item.Item item, int count) {
        Crafting attempt = plan(item, count);
        if (attempt.ok) apply(attempt);
        return attempt.ok;
    }

    private void craft(ServerPlayer p) {
        action = 3;
        if (tickCount % 6 == 0) swing(InteractionHand.MAIN_HAND);
        if (++timer < 25) return;
        net.minecraft.world.item.Item missing = null;
        for (String id : task.arg().split(",")) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            Crafting attempt = plan(item, amount);
            if (attempt.ok) {
                apply(attempt);
                AiCompanion.say(p, "done", "Скрафтила!", item.getDescription());
                finish(p, "");
                return;
            }
            if (missing == null) missing = attempt.missing;
        }
        Task gather = Crafting.gatherFor(missing);
        int retries = Integer.parseInt(task.stems());
        if (gather != null && retries > 0) {
            int count = gather.arg().contains("log") ? amount / 4 + 3 : Math.min(64, amount + 3);
            queue.addFirst(new Step(Task.craft(task.arg(), retries - 1), amount));
            queue.addFirst(new Step(gather, count));
            finish(p, "Сначала добуду материалы, подожди немножко.");
        } else {
            if (missing != null) AiCompanion.say(p, "fail", "Мне не хватает материалов:", missing.getDescription());
            else AiCompanion.say(p, "fail", "Мне не хватает материалов:");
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
        if (home != null) tag.putLong("Home", home.asLong());
        tag.put("Inv", inv.createTag(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        stay = tag.getBoolean("Stay");
        if (tag.contains("Home")) home = BlockPos.of(tag.getLong("Home"));
        if (tag.contains("Food")) entityData.set(FOOD, tag.getInt("Food"));
        inv.fromTag(tag.getList("Inv", 10), registryAccess());
        setCustomName(Component.literal("sewerslvt"));
    }
}
