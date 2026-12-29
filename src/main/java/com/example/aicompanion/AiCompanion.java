package com.example.aicompanion;

import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.*;
import java.util.regex.Pattern;

@Mod(AiCompanion.ID)
public class AiCompanion {
    public static final String ID = "aicompanion";
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final DeferredHolder<EntityType<?>, EntityType<Companion>> COMPANION = ENTITIES.register("companion",
            () -> EntityType.Builder.of(Companion::new, MobCategory.MISC).sized(0.6f, 1.8f).build("companion"));
    static final DeferredHolder<MenuType<?>, MenuType<CompanionMenu>> MENU = MENUS.register("companion",
            () -> IMenuTypeExtension.create((id, inv, buf) ->
                    new CompanionMenu(id, inv, (Companion) inv.player.level().getEntity(buf.readVarInt()))));

    // отложенные действия: спавн после входа, открытие окна, команда из чата
    private static final Map<UUID, Integer> spawnIn = new HashMap<>(), openIn = new HashMap<>();
    private static final Map<UUID, String> chat = new HashMap<>();

    public AiCompanion(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(COMPANION.get(), Companion.attributes().build()));
        bus.addListener(Net::register);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientSetup.init(bus, container);

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> spawnIn.put(e.getEntity().getUUID(), 30));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Companion c = find(p);
                if (c == null) return;
                CompoundTag tag = new CompoundTag();
                c.saveWithoutId(tag);
                p.getPersistentData().put("sewerslvt", tag);
                c.discard();
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerChatEvent e) -> chat.put(e.getPlayer().getUUID(), e.getRawText()));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) tick(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                ServerLevel from = p.server.getLevel(e.getFrom());
                if (from == null) return;
                for (Companion c : from.getEntities(COMPANION.get(), x -> x.isAlive() && p.getUUID().equals(x.owner))) {
                    if (!c.stay) bring(c, p);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("ai")
                .then(Commands.literal("spawn").executes(ctx -> {
                    spawn(ctx.getSource().getPlayerOrException());
                    return 1;
                }))));
    }

    private static boolean due(Map<UUID, Integer> map, UUID id) {
        Integer left = map.get(id);
        if (left == null) return false;
        if (left > 0) {
            map.put(id, left - 1);
            return false;
        }
        map.remove(id);
        return true;
    }

    private static void tick(ServerPlayer p) {
        UUID id = p.getUUID();
        if (due(spawnIn, id)) spawn(p);
        if (due(openIn, id)) open(p);
        String text = chat.remove(id);
        if (text != null) command(p, text.toLowerCase(Locale.ROOT));
        if (p.tickCount % 10 != 0 || p.isSpectator()) return;
        Companion c = find(p);
        if (c == null || c.stay || c.level() != p.level()) return;
        double d = c.distanceTo(p);
        if (d > 48 || (c.task == null && d > 20 && p.onGround())) bring(c, p);
    }

    private static void command(ServerPlayer p, String text) {
        Companion c = find(p);
        if (c == null) return;
        // крафт разбирает клиент: только он знает русские названия предметов
        if (text.contains("скрафт") || ((text.contains("сделай") || text.contains("создай")) && !Task.isPlan(text))) return;
        String answer = answer(p, c, text);
        if (answer != null) {
            if (answer.startsWith("Я тут")) say(p, "ok", answer, Component.literal(c.blockPosition().toShortString()));
            else say(p, "ok", answer);
            return;
        }
        List<Task> tasks = new ArrayList<>();
        for (String part : text.split(" и |,| потом | затем ")) {
            Task t = Task.parse(part);
            if (t != null) tasks.add(t);
        }
        if (tasks.isEmpty()) {
            if (text.contains("что у тебя")) say(p, "ok", "У меня:", c.inventoryText());
            else if (text.startsWith("sewer") || text.startsWith("сева")) say(p, "ok", "Я не совсем поняла, повтори по-другому.");
            return;
        }
        var number = Pattern.compile("\\d{1,3}").matcher(text);
        c.amount = number.find() ? Math.max(1, Math.min(64, Integer.parseInt(number.group()))) : 16;
        int count = c.amount;
        c.assign(p, tasks.get(0));
        for (Task t : tasks.subList(1, tasks.size())) c.queue.add(new Companion.Step(t, count));
    }

    private static String answer(ServerPlayer p, Companion c, String text) {
        if (text.contains("привет")) return "Привет! Я так рада тебя видеть.";
        if (text.contains("кто ты")) return "Я твоя помощница. Зови меня, когда нужно.";
        if (text.contains("что ты умеешь") || text.contains("помощь"))
            return "Я умею добывать, крафтить, строить, сражаться и включать музыку.";
        if (text.contains("спасибо")) return "Всегда пожалуйста!";
        if (text.contains("люблю") || text.contains("милая")) return "Ой, ты меня смущаешь. Ты мне тоже очень нравишься.";
        if (text.contains("как дела") || text.contains("как ты")) return "У меня всё хорошо, спасибо, что спросил.";
        if (text.contains("где ты")) return "Я тут, смотри:";
        if (text.contains("что дальше") || text.contains("что делать")) {
            var inv = p.getInventory();
            if (inv.contains(new ItemStack(Items.DIAMOND_PICKAXE))) return "Ты отлично готов. Можно строить портал.";
            if (inv.contains(new ItemStack(Items.IRON_PICKAXE))) return "Пора за алмазами. Напиши: алмазный набор.";
            if (inv.contains(new ItemStack(Items.STONE_PICKAXE))) return "Пора добыть железо. Напиши: железный набор.";
            return "Начни с дерева. Напиши мне: стартовый набор.";
        }
        if (text.contains("который час") || text.contains("время"))
            return p.level().getDayTime() % 24000 > 11500 ? "Уже темнеет, будь осторожен."
                    : "Сейчас день, самое время заняться делами.";
        return null;
    }

    static void say(ServerPlayer p, String text) {
        say(p, "ok", text);
    }

    static void say(ServerPlayer p, String voice, String text) {
        say(p, voice, text, Component.empty());
    }

    static void say(ServerPlayer p, String voice, String text, Component extra) {
        p.sendSystemMessage(Component.literal("§d♡ sewerslvt:§f " + text + " ").append(extra));
        PacketDistributor.sendToPlayer(p, new Net.Say(voice, text));
    }

    static Companion find(ServerPlayer p) {
        for (ServerLevel level : p.server.getAllLevels()) {
            var list = level.getEntities(COMPANION.get(), x -> x.isAlive() && p.getUUID().equals(x.owner));
            if (!list.isEmpty()) return list.get(0);
        }
        return null;
    }

    private static void bring(Companion c, ServerPlayer p) {
        c.getNavigation().stop();
        if (c.level() == p.level()) c.teleportTo(p.getX(), p.getY(), p.getZ());
        else c.changeDimension(new DimensionTransition(p.serverLevel(), p.position(), Vec3.ZERO,
                p.getYRot(), 0, DimensionTransition.DO_NOTHING));
    }

    private static void spawn(ServerPlayer p) {
        Companion c = find(p);
        if (c != null) {
            c.stay = false;
            bring(c, p);
        } else {
            c = COMPANION.get().create(p.serverLevel());
            CompoundTag data = p.getPersistentData();
            if (data.contains("sewerslvt")) {
                c.load(data.getCompound("sewerslvt"));
                data.remove("sewerslvt");
            }
            c.owner = p.getUUID();
            c.stay = false;
            Vec3 side = p.position().add(Vec3.directionFromRotation(0, p.getYRot() + 60).scale(1.5));
            c.moveTo(side.x, p.getY(), side.z, p.getYRot() + 180, 0);
            if (!p.serverLevel().noCollision(c)) c.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            p.serverLevel().addFreshEntity(c);
        }
        say(p, "hello", "Я рядом! Нажми С, чтобы открыть моё меню.");
    }

    static void open(ServerPlayer p) {
        Companion c = find(p);
        if (c == null || c.level() != p.level() || c.distanceTo(p) > 16) {
            spawn(p);
            openIn.put(p.getUUID(), 10);
            return;
        }
        c.getNavigation().stop();
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new CompanionMenu(id, inv, c),
                Component.literal("sewerslvt")), buf -> buf.writeVarInt(c.getId()));
    }
}
