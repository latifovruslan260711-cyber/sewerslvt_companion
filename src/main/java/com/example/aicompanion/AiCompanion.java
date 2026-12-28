package com.example.aicompanion;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(AiCompanion.ID)
public class AiCompanion {
    public static final String ID = "aicompanion";
    static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(ID);
    static final DeferredHolder<EntityType<?>, EntityType<Companion>> COMPANION = ENTITIES.registerEntityType(
            "companion", Companion::new, MobCategory.MISC, b -> b.sized(0.6f, 1.8f));

    public AiCompanion(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(COMPANION.get(), Companion.attributes().build()));

        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (!(e.getTarget() instanceof Companion c)) return;
            if (e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p) c.openMenu(p);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 10 == 0 && !p.isSpectator()) {
                Companion c = find(p);
                if (c == null || c.stay || c.level() != p.level()) return;
                double d = c.distanceTo(p);
                if (d > 48 || (c.task == null && d > 16 && p.onGround())) bring(c, p);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Companion c = find(p);
                if (c != null && !c.stay) bring(c, p);
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("ai")
                .then(Commands.literal("spawn").executes(ctx -> {
                    spawn(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("dismiss").executes(ctx -> {
                    Companion c = find(ctx.getSource().getPlayerOrException());
                    if (c != null) {
                        c.dropAll();
                        c.discard();
                    }
                    return 1;
                }))));
    }

    static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("§d<sewerslvt>§r " + text));
    }

    static Companion find(ServerPlayer p) {
        for (ServerLevel level : p.level().getServer().getAllLevels()) {
            var list = level.getEntities(COMPANION.get(), x -> x.isAlive() && p.getUUID().equals(x.owner));
            if (!list.isEmpty()) return list.get(0);
        }
        return null;
    }

    private static void bring(Companion c, ServerPlayer p) {
        c.getNavigation().stop();
        if (c.level() == p.level()) c.teleportTo(p.getX(), p.getY(), p.getZ());
        else c.teleport(new TeleportTransition(p.level(), p.position(), Vec3.ZERO, p.getYRot(), 0,
                TeleportTransition.DO_NOTHING));
    }

    private static void spawn(ServerPlayer p) {
        Companion c = find(p);
        if (c != null) {
            c.stay = false;
            bring(c, p);
        } else {
            c = COMPANION.get().create(p.level(), EntitySpawnReason.COMMAND);
            c.owner = p.getUUID();
            c.snapTo(p.getX() + 1, p.getY(), p.getZ(), p.getYRot(), 0);
            p.level().addFreshEntity(c);
        }
        say(p, "Я тут. Нажми по мне правой кнопкой мыши.");
    }
}
