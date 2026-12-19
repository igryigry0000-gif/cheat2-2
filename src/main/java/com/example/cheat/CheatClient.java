package com.example.cheat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

public class CheatClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static final Set<Integer> glowing = new HashSet<>();
    private static boolean warned = false, flyWas = false, godWas = false, fbWas = false;
    private static int ticks = 0;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Открыть меню", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Singleplayer Cheats"));
        ClientTickEvents.END_CLIENT_TICK.register(CheatClient::tick);
    }

    private static void tick(MinecraftClient mc) {
        ConfigSync.poll(mc.isInSingleplayer() && mc.world != null);
        while (menuKey.wasPressed()) mc.setScreen(new CheatScreen());

        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) {
            glowing.clear();
            return;
        }
        if (!mc.isInSingleplayer()) {
            clearGlow(mc);
            if (!warned && Modules.anyOn()) {
                p.sendMessage(Text.literal("§c[Cheats] Отключено: это не одиночный мир"), false);
                warned = true;
            }
            return;
        }
        warned = false;
        ticks++;

        if (Modules.get("AutoRespawn") && p.isDead()) {
            p.requestRespawn();
            return;
        }
        updateEsp(mc, p);
        server(mc, p);
        movement(mc, p);
        combat(mc, p);
    }

    // Модули, которым нужен серверный игрок (только встроенный сервер одиночной игры)
    private static void server(MinecraftClient mc, ClientPlayerEntity p) {
        boolean fly = Modules.get("Fly"), god = Modules.get("God"), nf = Modules.get("NoFall");
        boolean flyChanged = fly != flyWas, godChanged = god != godWas;
        if (!flyChanged && !godChanged && !nf) return;
        var srv = mc.getServer();
        if (srv == null) return;
        flyWas = fly;
        godWas = god;
        srv.execute(() -> {
            ServerPlayerEntity sp = srv.getPlayerManager().getPlayer(p.getUuid());
            if (sp == null) return;
            boolean keep = sp.isCreative() || sp.isSpectator();
            if (flyChanged) {
                sp.getAbilities().allowFlying = fly || keep;
                if (!fly && !keep) sp.getAbilities().flying = false;
                sp.sendAbilitiesUpdate();
            }
            if (godChanged) sp.setInvulnerable(god);
            if (nf) sp.fallDistance = 0;
        });
    }

    private static void movement(MinecraftClient mc, ClientPlayerEntity p) {
        boolean moving = p.input.movementForward != 0 || p.input.movementSideways != 0;
        Vec3d v = p.getVelocity();
        if (Modules.get("Sprint") && p.input.movementForward > 0 && !p.horizontalCollision && !p.isSneaking())
            p.setSprinting(true);
        if (Modules.get("Speed") && moving && p.isOnGround()) p.setVelocity(v.x * 1.35, v.y, v.z * 1.35);
        if (Modules.get("HighJump") && p.isOnGround() && mc.options.jumpKey.isPressed()) p.setVelocity(v.x, 0.85, v.z);

        boolean fb = Modules.get("Fullbright");
        if (fb && (!fbWas || ticks % 100 == 0))
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 1000, 0, false, false, false));
        if (!fb && fbWas) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        fbWas = fb;
    }

    private static void combat(MinecraftClient mc, ClientPlayerEntity p) {
        if (Settings.aim) {
            LivingEntity t = findTarget(mc, p, 8f);
            if (t != null) aimAt(p, t);
        }
        boolean ready = p.getAttackCooldownProgress(0.5f) >= 1.0f;
        if (!ready) return;
        if (Settings.aura) {
            LivingEntity t = findTarget(mc, p, Settings.range);
            if (t != null && (!Settings.aim || Settings.rotMode == 0 || lookError(p, t) <= 10f)) hit(mc, p, t);
        } else if (Modules.get("TriggerBot") && mc.targetedEntity instanceof LivingEntity le && validTarget(p, le)) {
            hit(mc, p, le);
        }
    }

    private static void hit(MinecraftClient mc, ClientPlayerEntity p, LivingEntity t) {
        mc.interactionManager.attackEntity(p, t);
        p.swingHand(Hand.MAIN_HAND);
    }

    private static boolean validTarget(ClientPlayerEntity p, Entity e) {
        if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || e instanceof ArmorStandEntity) return false;
        boolean isPlayer = e instanceof PlayerEntity;
        return switch (Settings.targetMode) {
            case 1 -> isPlayer;
            case 2 -> !isPlayer;
            default -> true;
        };
    }

    // Ближайшая видимая цель (не через стены)
    private static LivingEntity findTarget(MinecraftClient mc, ClientPlayerEntity p, float range) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : mc.world.getEntities()) {
            if (!validTarget(p, e)) continue;
            double d = p.distanceTo(e);
            if (d <= range && d < bestDist && p.canSee(e)) {
                bestDist = d;
                best = (LivingEntity) e;
            }
        }
        return best;
    }

    private static float[] angleDelta(ClientPlayerEntity p, LivingEntity t) {
        Vec3d d = t.getPos().add(0, t.getHeight() * 0.65, 0).subtract(p.getEyePos());
        float yaw = (float) (Math.atan2(d.z, d.x) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float) -(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return new float[]{MathHelper.wrapDegrees(yaw - p.getYaw()), pitch - p.getPitch()};
    }

    private static float lookError(ClientPlayerEntity p, LivingEntity t) {
        float[] a = angleDelta(p, t);
        return (float) Math.hypot(a[0], a[1]);
    }

    private static void aimAt(ClientPlayerEntity p, LivingEntity t) {
        float[] a = angleDelta(p, t);
        float dyaw = a[0], dpitch = a[1], dy, dp;
        if (Settings.rotMode == 0) {
            float k = MathHelper.clamp(Settings.aimSmooth, 0.05f, 1.0f);
            dy = dyaw * k;
            dp = dpitch * k;
        } else {
            float err = (float) Math.hypot(dyaw, dpitch);
            float k = Settings.rotMode == 2 ? MathHelper.clamp(err / 45f, 0.12f, 1f) : 1f;
            float step = Math.min(err, Settings.turnSpeed * k);
            dy = err > 0.001f ? dyaw / err * step : 0;
            dp = err > 0.001f ? dpitch / err * step : 0;
        }
        p.setYaw(p.getYaw() + dy);
        p.setPitch(MathHelper.clamp(p.getPitch() + dp, -90f, 90f));
    }

    private static void updateEsp(MinecraftClient mc, ClientPlayerEntity p) {
        Set<Integer> wanted = new HashSet<>();
        if (Settings.esp) {
            for (Entity e : mc.world.getEntities()) {
                if (validTarget(p, e) && p.distanceTo(e) <= Settings.espRange) {
                    e.setGlowing(true);
                    wanted.add(e.getId());
                }
            }
        }
        for (int id : glowing) {
            if (!wanted.contains(id)) {
                Entity e = mc.world.getEntityById(id);
                if (e != null) e.setGlowing(false);
            }
        }
        glowing.clear();
        glowing.addAll(wanted);
    }

    private static void clearGlow(MinecraftClient mc) {
        if (mc.world != null) {
            for (int id : glowing) {
                Entity e = mc.world.getEntityById(id);
                if (e != null) e.setGlowing(false);
            }
        }
        glowing.clear();
    }
}
