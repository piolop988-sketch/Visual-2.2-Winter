package pro.pulsevisual.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.*;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;

import java.util.*;

public final class CombatEffects {
    private static final Random RANDOM = new Random();
    private static final int[] FIREWORK_COLORS = {0xFF4D6D, 0xFFD166, 0x7AD7FF, 0x3EF5A2, 0xFFFFFF};

    public static LivingEntity lastTarget = null;
    public static long lastTargetTimeMs = 0L;
    private static float lastTargetHealth = -1f;

    // HitColor state tracking (1.21.11 uses getId() instead of getEntityId())
    private static final Map<Integer, Float> ENTITY_LAST_HP = new HashMap<>();
    public static final Map<Integer, Long> ENTITY_HIT_TIMES = new HashMap<>();

    // AttackVignette cooldown flash state
    public static float readyFlashAnim = 0f;
    private static boolean wasAttackReady = false;

    public static long lastHitmarkerMs = 0L;
    public static int comboHits = 0;
    public static long lastComboMs = 0L;

    private static boolean wasOnGround = true;

    private static final class JumpCircle {
        final double x, y, z;
        final long createdAt;
        int lastRingTick = -1;
        JumpCircle(double x, double y, double z) {
            this.x = x; this.y = y; this.z = z;
            this.createdAt = System.currentTimeMillis();
        }
    }

    private static final List<JumpCircle> JUMP_CIRCLES = new ArrayList<>();
    private static final Deque<Long> LMB_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RMB_CLICKS = new ArrayDeque<>();
    private static boolean wasLmbDown = false;
    private static boolean wasRmbDown = false;

    public static final class DamagePopup {
        public final String text;
        public final int color;
        public final long createdAt;
        public final float offsetX, driftX;
        public final long lifetimeMs;
        public DamagePopup(String text, int color, float offsetX, float driftX, long lifetimeMs) {
            this.text = text; this.color = color;
            this.createdAt = System.currentTimeMillis();
            this.offsetX = offsetX; this.driftX = driftX;
            this.lifetimeMs = lifetimeMs;
        }
    }

    public static final List<DamagePopup> POPUPS = new ArrayList<>();

    private CombatEffects() {}

    public static int getLmbCps() { trimClicks(LMB_CLICKS); return LMB_CLICKS.size(); }
    public static int getRmbCps() { trimClicks(RMB_CLICKS); return RMB_CLICKS.size(); }

    private static void trimClicks(Deque<Long> deque) {
        long cutoff = System.currentTimeMillis() - 1000L;
        while (!deque.isEmpty() && deque.peekFirst() < cutoff) deque.pollFirst();
    }

    public static void onPlayerAttack(MinecraftClient client, Entity target) {
        if (client.player == null || client.world == null || !(target instanceof LivingEntity living)) return;
        long now = System.currentTimeMillis();
        lastTarget = living;
        lastTargetTimeMs = now;
        lastTargetHealth = living.getHealth();
        lastHitmarkerMs = now;
        ENTITY_HIT_TIMES.put(living.getId(), now);

        comboHits = (now - lastComboMs < 3500L) ? comboHits + 1 : 1;
        lastComboMs = now;

        boolean isCrit = client.player.fallDistance > 0.0f
                && !client.player.isOnGround()
                && !client.player.isClimbing()
                && !client.player.isTouchingWater()
                && !client.player.isSprinting();

        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        if (cfg.hitParticles) spawnHitBurst(client.world, living, theme, isCrit, cfg.winterMode);
        if (cfg.swordSlash) spawnSwordSlash(client.world, client.player, theme, cfg.winterMode);
        if (cfg.hitSounds) playHitSound(client, cfg.getHitSoundName(), comboHits, cfg.winterMode);
        if (cfg.damagePopups) {
            String label = isCrit ? (cfg.winterMode ? "* CRIT *" : "CRIT") : "HIT";
            int color = isCrit ? 0xFFFFD166 : theme.secondary;
            POPUPS.add(new DamagePopup(label, color, (RANDOM.nextFloat() - 0.5f) * 32f, (RANDOM.nextFloat() - 0.5f) * 14f, 920L));
        }
    }

    private static void playHitSound(MinecraftClient client, String mode, int combo, boolean winter) {
        if (client.player == null) return;
        float pitch = (winter ? 1.15f : 1.0f) + Math.min(6, combo - 1) * 0.08f;
        SoundEvent event;
        switch (mode) {
            case "Bell", "Ding" -> event = SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case "Skeet" -> { event = SoundEvents.UI_BUTTON_CLICK.value(); pitch = 1.8f; }
            case "Pop" -> event = SoundEvents.ENTITY_ITEM_PICKUP;
            case "Crit" -> event = SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
            case "Anvil" -> { event = SoundEvents.BLOCK_ANVIL_LAND; pitch = 1.5f; }
            default -> event = SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
        }
        client.player.playSound(event, 0.55f, Math.min(2.0f, pitch));
    }

    public static void onClientTick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            lastTarget = null;
            POPUPS.clear();
            JUMP_CIRCLES.clear();
            ENTITY_LAST_HP.clear();
            return;
        }

        long now = System.currentTimeMillis();
        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        // Ambience: Custom Winter Night time
        if (cfg.customNight) {
            client.world.getLevelProperties().setTimeOfDay(18000L);
        }

        // AttackVignette cooldown readiness flash
        float cd = client.player.getAttackCooldownProgress(0f);
        boolean isReady = cd >= 0.99f;
        if (isReady && !wasAttackReady) readyFlashAnim = 1.0f;
        wasAttackReady = isReady;
        readyFlashAnim += (0.0f - readyFlashAnim) * 0.14f;

        // CPS tracking
        boolean lmbDown = client.options.attackKey.isPressed();
        boolean rmbDown = client.options.useKey.isPressed();
        if (lmbDown && !wasLmbDown) LMB_CLICKS.addLast(now);
        if (rmbDown && !wasRmbDown) RMB_CLICKS.addLast(now);
        wasLmbDown = lmbDown;
        wasRmbDown = rmbDown;

        // World Snowfall
        if (cfg.winterMode && cfg.worldSnow) {
            for (int i = 0; i < 5; i++) {
                double sx = client.player.getX() + (RANDOM.nextDouble() - 0.5) * 20.0;
                double sy = client.player.getY() + 2.5 + RANDOM.nextDouble() * 7.5;
                double sz = client.player.getZ() + (RANDOM.nextDouble() - 0.5) * 20.0;
                client.world.addParticleClient(ParticleTypes.SNOWFLAKE, sx, sy, sz,
                        (RANDOM.nextDouble() - 0.5) * 0.03, -0.05 - RANDOM.nextDouble() * 0.04, (RANDOM.nextDouble() - 0.5) * 0.03);
            }
        }

        // Smart Sprint
        if (cfg.smartSprint && client.options.forwardKey.isPressed() && !client.player.isSneaking()
                && !client.player.isUsingItem() && !client.player.horizontalCollision
                && client.player.getHungerManager().getFoodLevel() > 6) {
            client.player.setSprinting(true);
        }

        // JumpCircles v2: spawn on JUMP and on LANDING!
        boolean onGround = client.player.isOnGround();
        if (wasOnGround && !onGround && client.player.getVelocity().y > 0.08) {
            if (cfg.jumpCircles) JUMP_CIRCLES.add(new JumpCircle(client.player.getX(), client.player.getY() + 0.05, client.player.getZ()));
            if (cfg.jumpParticles) spawnJumpBurst(client.world, new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ()), theme, cfg.getJumpParticleStyle(), cfg.winterMode);
        } else if (!wasOnGround && onGround && client.player.fallDistance > 0.6f) {
            if (cfg.jumpCircles) JUMP_CIRCLES.add(new JumpCircle(client.player.getX(), client.player.getY() + 0.05, client.player.getZ()));
        }
        wasOnGround = onGround;

        // Render expanding JumpCircles with sin easing + optional DoubleWave
        Iterator<JumpCircle> circleIt = JUMP_CIRCLES.iterator();
        while (circleIt.hasNext()) {
            JumpCircle c = circleIt.next();
            long elapsed = now - c.createdAt;
            if (elapsed > 800L) { circleIt.remove(); continue; }
            int step = (int) (elapsed / 55L);
            if (step != c.lastRingTick) {
                c.lastRingTick = step;
                double progress = elapsed / 800.0;
                double radius = 2.0 * Math.sin(Math.min(1.0, progress) * Math.PI * 0.5);
                spawnRing(client.world, c.x, c.y, c.z, radius, theme, cfg.winterMode, step);
                if (cfg.jumpDoubleWave && progress > 0.35) {
                    spawnRing(client.world, c.x, c.y + 0.03, c.z, radius * 0.58, theme, cfg.winterMode, step + 1);
                }
            }
        }

        // TrajectoryPreview (every 2 ticks for crisp performance)
        if (cfg.trajectoryPreview && client.player.age % 2 == 0) {
            renderTrajectoryPreview(client, theme, cfg.winterMode);
        }

        // Trails
        if (cfg.trails && client.player.getVelocity().horizontalLengthSquared() > 0.008) {
            int col = (client.player.age % 2 == 0 ? theme.primary : theme.secondary) & 0x00FFFFFF;
            double px = client.player.getX() + (RANDOM.nextDouble() - 0.5) * 0.24;
            double py = client.player.getY() + 0.16 + RANDOM.nextDouble() * 0.2;
            double pz = client.player.getZ() + (RANDOM.nextDouble() - 0.5) * 0.24;
            client.world.addParticleClient(new DustParticleEffect(col, 0.8f), px, py, pz, 0.0, 0.01, 0.0);
            if (cfg.winterMode && client.player.age % 2 == 0) {
                client.world.addParticleClient(ParticleTypes.SNOWFLAKE, px, py + 0.05, pz, 0.0, 0.015, 0.0);
            }
        }

        // Body Glow
        if (cfg.bodyGlow && client.player.age % 4 == 0) {
            double angle = RANDOM.nextDouble() * Math.PI * 2.0;
            double r = 0.55 + RANDOM.nextDouble() * 0.25;
            double px = client.player.getX() + Math.cos(angle) * r;
            double py = client.player.getY() + 0.35 + RANDOM.nextDouble() * 1.4;
            double pz = client.player.getZ() + Math.sin(angle) * r;
            int dustColor = cfg.winterMode
                    ? FIREWORK_COLORS[RANDOM.nextInt(FIREWORK_COLORS.length)]
                    : ((RANDOM.nextBoolean() ? theme.primary : theme.secondary) & 0x00FFFFFF);
            client.world.addParticleClient(new DustParticleEffect(dustColor, 0.82f), px, py, pz, 0.0, 0.02, 0.0);
            if (cfg.winterMode && RANDOM.nextInt(3) == 0) {
                client.world.addParticleClient(ParticleTypes.SNOWFLAKE, px, py, pz, 0.0, -0.015, 0.0);
            }
        }

        // HitColor tracking on target damage
        if (cfg.hitColorFlash && lastTarget != null && lastTarget.isAlive()) {
            int id = lastTarget.getId();
            float hp = lastTarget.getHealth() + lastTarget.getAbsorptionAmount();
            Float prev = ENTITY_LAST_HP.get(id);
            if (prev != null && hp < prev - 0.05f) {
                ENTITY_HIT_TIMES.put(id, now);
                int flashCol = cfg.winterMode ? 0xFF4D6D : (theme.primary & 0x00FFFFFF);
                Vec3d p = new Vec3d(lastTarget.getX(), lastTarget.getY() + lastTarget.getHeight() * 0.6, lastTarget.getZ());
                client.world.addParticleClient(new DustParticleEffect(flashCol, 1.5f), p.x, p.y, p.z, 0, 0.04, 0);
            }
            ENTITY_LAST_HP.put(id, hp);
        }

        // Damage popups & Kill Firework
        if (lastTarget != null) {
            if (!lastTarget.isAlive() || lastTarget.isRemoved()) {
                if (cfg.killEffect) spawnKillEffect(client, lastTarget, theme, cfg.winterMode);
                if (cfg.damagePopups) POPUPS.add(new DamagePopup(cfg.winterMode ? "HAPPY KILL *" : "KILL", 0xFFFFD166, 0f, 0f, 1250L));
                lastTarget = null;
                lastTargetHealth = -1f;
            } else {
                float curHp = lastTarget.getHealth();
                if (lastTargetHealth > 0f && curHp < lastTargetHealth - 0.05f && cfg.damagePopups) {
                    float dmg = lastTargetHealth - curHp;
                    int color = dmg >= 6.0f ? 0xFFFF4D6D : 0xFFFFD166;
                    POPUPS.add(new DamagePopup(String.format("-%.1f", dmg), color,
                            (RANDOM.nextFloat() - 0.5f) * 34f, (RANDOM.nextFloat() - 0.5f) * 16f, 1000L));
                } else if (lastTargetHealth > 0f && curHp > lastTargetHealth + 0.1f && cfg.damagePopups) {
                    POPUPS.add(new DamagePopup(String.format("+%.1f", curHp - lastTargetHealth), 0xFF3EF5A2, 0f, 0f, 950L));
                }
                lastTargetHealth = curHp;
            }
        }

        if (now - lastComboMs > 3500L) comboHits = 0;
        POPUPS.removeIf(p -> now - p.createdAt > 1350L);
    }

    private static void spawnRing(ClientWorld world, double cx, double cy, double cz, double radius, Theme theme, boolean winter, int step) {
        int points = 16;
        int col = ((step % 2 == 0) ? theme.primary : theme.secondary) & 0x00FFFFFF;
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i) / points;
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            world.addParticleClient(new DustParticleEffect(col, 0.9f), px, cy, pz, 0.0, 0.01, 0.0);
            if (winter && i % 4 == 0) {
                world.addParticleClient(ParticleTypes.SNOWFLAKE, px, cy + 0.08, pz, 0.0, 0.02, 0.0);
            }
        }
    }

    private static void spawnJumpBurst(ClientWorld world, Vec3d pos, Theme theme, String style, boolean winter) {
        int c1 = theme.primary & 0x00FFFFFF;
        int c2 = theme.secondary & 0x00FFFFFF;
        int n = 16;
        float spd = 0.14f;
        for (int i = 0; i < n; i++) {
            Vec3d vel;
            if ("SpiralVortex".equals(style)) {
                double angle = (2 * Math.PI * i / n) + (RANDOM.nextDouble() * 0.25);
                vel = new Vec3d(Math.cos(angle) * spd, 0.06 + RANDOM.nextDouble() * 0.08, Math.sin(angle) * spd);
            } else if ("RingBurst".equals(style)) {
                double angle = 2 * Math.PI * i / n;
                vel = new Vec3d(Math.cos(angle) * spd * 1.45, 0.02, Math.sin(angle) * spd * 1.45);
            } else {
                double theta = RANDOM.nextDouble() * 2 * Math.PI;
                double phi = RANDOM.nextDouble() * Math.PI * 0.5;
                vel = new Vec3d(Math.cos(theta) * Math.sin(phi) * spd, Math.cos(phi) * spd * 0.9 + 0.04, Math.sin(theta) * Math.sin(phi) * spd);
            }
            world.addParticleClient(new DustParticleEffect(i % 2 == 0 ? c1 : c2, 1.0f), pos.x, pos.y + 0.1, pos.z, vel.x, vel.y, vel.z);
            if (winter && i % 2 == 0) {
                world.addParticleClient(ParticleTypes.SNOWFLAKE, pos.x, pos.y + 0.12, pos.z, vel.x * 0.85, vel.y + 0.02, vel.z * 0.85);
            }
        }
    }

    private static boolean isThrowable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof EnderPearlItem || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem || item instanceof SplashPotionItem
                || item instanceof LingeringPotionItem || item instanceof SnowballItem || item instanceof EggItem;
    }

    /**
     * Ported from NexusPVP TrajectoryPreview (1.21.11 safe particle projection).
     */
    private static void renderTrajectoryPreview(MinecraftClient client, Theme theme, boolean winter) {
        ItemStack stack = client.player.getMainHandStack();
        if (!isThrowable(stack)) {
            stack = client.player.getOffHandStack();
            if (!isThrowable(stack)) return;
        }

        Item item = stack.getItem();
        float yawRad = (float) Math.toRadians(client.player.getYaw());
        float pitchRad = (float) Math.toRadians(client.player.getPitch());

        double mx = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad);
        double my = -MathHelper.sin(pitchRad);
        double mz = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);
        double len = Math.sqrt(mx * mx + my * my + mz * mz);
        mx /= len; my /= len; mz /= len;

        float power = 1.5f, gravity = 0.03f, drag = 0.99f;
        if (item instanceof BowItem) {
            float pull = BowItem.getPullProgress(client.player.getItemUseTime());
            power = (pull <= 0.1f ? 1.0f : pull) * 3.0f;
            gravity = 0.05f;
        } else if (item instanceof CrossbowItem) {
            power = 3.15f; gravity = 0.05f;
        } else if (item instanceof TridentItem) {
            power = 2.5f; gravity = 0.05f;
        } else if (item instanceof SplashPotionItem || item instanceof LingeringPotionItem) {
            power = 0.5f; gravity = 0.05f; my += 0.1;
        }

        mx *= power; my *= power; mz *= power;
        Vec3d cur = client.player.getEyePos();
        HitResult hit = null;
        int col = (winter ? 0x7AD7FF : theme.secondary) & 0x00FFFFFF;

        for (int step = 0; step < 50; step++) {
            Vec3d next = cur.add(mx, my, mz);
            BlockHitResult blockHit = client.world.raycast(new RaycastContext(cur, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
            if (blockHit.getType() != HitResult.Type.MISS) { hit = blockHit; break; }

            Box box = new Box(cur, next).expand(1.0);
            EntityHitResult entityHit = ProjectileUtil.raycast(client.player, cur, next, box, e -> !e.isSpectator() && e.isAlive() && e != client.player, 0.5);
            if (entityHit != null && entityHit.getType() != HitResult.Type.MISS) { hit = entityHit; break; }

            if (step >= 2 && step % 2 == 0) {
                client.world.addParticleClient(new DustParticleEffect(col, 0.65f), next.x, next.y, next.z, 0, 0, 0);
            }
            cur = next;
            mx *= drag; my *= drag; mz *= drag;
            my -= gravity;
        }

        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            Vec3d hp = hit.getPos();
            client.world.addParticleClient(winter ? ParticleTypes.SNOWFLAKE : ParticleTypes.END_ROD, hp.x, hp.y + 0.08, hp.z, 0, 0.02, 0);
        }
    }

    private static void spawnSwordSlash(ClientWorld world, Entity player, Theme theme, boolean winter) {
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0)).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(1.35)).subtract(0, 0.25, 0);
        int c1 = theme.primary & 0x00FFFFFF, c2 = theme.secondary & 0x00FFFFFF;
        for (int i = -6; i <= 6; i++) {
            double t = i / 6.0;
            Vec3d p = origin.add(right.multiply(t * 0.85)).add(0, Math.cos(t * Math.PI * 0.5) * 0.28 - 0.1, 0);
            world.addParticleClient(new DustParticleEffect(i % 2 == 0 ? c1 : c2, 1.1f), p.x, p.y, p.z, 0, 0.02, 0);
            if (winter && Math.abs(i) % 2 == 0) world.addParticleClient(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 0, 0.015, 0);
        }
    }

    private static void spawnHitBurst(ClientWorld world, LivingEntity target, Theme theme, boolean isCrit, boolean winter) {
        Vec3d center = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.55, target.getZ());
        int count = isCrit && PulseConfig.INSTANCE.critBurst ? 20 : 12;
        int primaryRgb = theme.primary & 0x00FFFFFF, secondaryRgb = theme.secondary & 0x00FFFFFF;
        for (int i = 0; i < count; i++) {
            double theta = RANDOM.nextDouble() * Math.PI * 2.0;
            double speed = 0.12 + RANDOM.nextDouble() * 0.19;
            double vx = Math.cos(theta) * speed, vy = (RANDOM.nextDouble() - 0.22) * 0.25, vz = Math.sin(theta) * speed;
            int col = (winter && isCrit) ? FIREWORK_COLORS[i % FIREWORK_COLORS.length] : (i % 2 == 0 ? primaryRgb : secondaryRgb);
            world.addParticleClient(new DustParticleEffect(col, isCrit ? 1.25f : 1.0f), center.x, center.y, center.z, vx, vy, vz);
            if (winter && i % 2 == 0) world.addParticleClient(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z, vx * 0.75, vy * 0.75, vz * 0.75);
        }
        if (isCrit && PulseConfig.INSTANCE.critBurst) world.addParticleClient(ParticleTypes.GLOW, center.x, center.y, center.z, 0, 0.05, 0);
    }

    private static void spawnKillEffect(MinecraftClient client, LivingEntity target, Theme theme, boolean winter) {
        ClientWorld world = client.world;
        if (world == null) return;
        Vec3d center = new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.65, target.getZ());
        int primaryRgb = theme.primary & 0x00FFFFFF, secondaryRgb = theme.secondary & 0x00FFFFFF;
        int total = winter ? 48 : 36;
        for (int i = 0; i < total; i++) {
            double phi = Math.acos(2.0 * RANDOM.nextDouble() - 1.0);
            double theta = RANDOM.nextDouble() * Math.PI * 2.0;
            double speed = 0.18 + RANDOM.nextDouble() * 0.30;
            double vx = Math.sin(phi) * Math.cos(theta) * speed, vy = Math.cos(phi) * speed + 0.10, vz = Math.sin(phi) * Math.sin(theta) * speed;
            int col = winter ? FIREWORK_COLORS[i % FIREWORK_COLORS.length] : ((i % 3 == 0) ? 0xFFFFFF : ((i % 2 == 0) ? primaryRgb : secondaryRgb));
            world.addParticleClient(new DustParticleEffect(col, 1.4f), center.x, center.y, center.z, vx * 0.9, vy * 0.9, vz * 0.9);
            if (i % 2 == 0) world.addParticleClient(winter ? ParticleTypes.SNOWFLAKE : ParticleTypes.END_ROD, center.x, center.y, center.z, vx, vy, vz);
            if (winter && i % 4 == 0) world.addParticleClient(ParticleTypes.END_ROD, center.x, center.y, center.z, vx * 1.1, vy * 1.1, vz * 1.1);
        }
        world.addParticleClient(ParticleTypes.GLOW, center.x, center.y, center.z, 0, 0, 0);
        if (winter && client.player != null) client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.55f, 1.65f);
    }
}
