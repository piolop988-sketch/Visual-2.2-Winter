package pro.pulsevisual.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import pro.pulsevisual.combat.CombatEffects;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class HudRenderer {
    private static float smoothedHp = 20f;
    private static float targetAlpha = 0f;

    private static final Item[] TRACKED_COOLDOWNS = {Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT};

    private HudRenderer() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;

        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();
        TextRenderer tr = client.textRenderer;
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        if (cfg.attackVignette) renderAttackVignette(ctx, client, cfg, sw, sh);
        if (cfg.watermark) renderWatermark(ctx, client, tr, theme, cfg);
        if (cfg.targetHud) renderTargetHud(ctx, client, tr, theme, cfg, sw, sh);
        if (cfg.armorHud) renderArmorHud(ctx, client, theme, sw, sh);
        if (cfg.effectsHud) renderEffectsHud(ctx, client, tr, theme, cfg, sw);
        if (cfg.arrayList) renderArrayList(ctx, client, tr, theme, cfg, sw);
        if (cfg.keystrokes) renderKeystrokes(ctx, client, tr, theme, sh);
        if (cfg.cooldownsHud) renderCooldownsHud(ctx, client, theme);
        if (cfg.customCrosshair) renderCustomCrosshair(ctx, client, theme, cfg, sw, sh);
        if (cfg.damagePopups) renderDamagePopups(ctx, tr, theme, cfg, sw, sh);
    }

    /**
     * Ported from NexusPVP AttackVignette using native 1.21.11 DrawContext.fillGradient.
     */
    private static void renderAttackVignette(DrawContext ctx, MinecraftClient client, PulseConfig cfg, int sw, int sh) {
        float progress = client.player.getAttackCooldownProgress(0f);
        int cStart, cEnd;
        if (cfg.winterMode) {
            cStart = 0xFFFF4D6D; // Ruby Red
            cEnd = (progress < 0.5f) ? 0xFFFFD166 : 0xFF3EF5A2; // Gold -> Emerald
        } else {
            cStart = 0xFFFF3A3A;
            cEnd = (progress < 0.5f) ? 0xFFFFD700 : 0xFF32FF7E;
        }
        float localT = progress < 0.5f ? progress * 2f : (progress - 0.5f) * 2f;
        int baseColor = RenderUtil.lerpColor(progress < 0.5f ? cStart : (cfg.winterMode ? 0xFFFFD166 : 0xFFFFD700), cEnd, localT);

        float alpha = 0.22f * (0.55f + (1.0f - progress) * 0.45f) + CombatEffects.readyFlashAnim * 0.24f;
        int alphaInt = Math.max(0, Math.min(180, (int) (alpha * 255)));
        if (alphaInt <= 3) return;

        int edge = RenderUtil.withAlpha(baseColor, alphaInt);
        int zero = RenderUtil.withAlpha(baseColor, 0);
        int size = 28;
        ctx.fillGradient(0, 0, sw, size, edge, zero);
        ctx.fillGradient(0, sh - size, sw, sh, zero, edge);
        ctx.fill(0, 0, 2, sh, edge);
        ctx.fill(sw - 2, 0, sw, sh, edge);
    }

    private static void renderWatermark(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg) {
        String title = cfg.winterMode ? "PULSE * 2.2" : "PULSE 2.2";
        String fps = client.getCurrentFps() + " FPS";
        String ping = "";
        if (cfg.showPing && client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) ping = entry.getLatency() + " ms";
        }
        String coords = cfg.showCoords
                ? String.format("%d %d %d", (int) client.player.getX(), (int) client.player.getY(), (int) client.player.getZ())
                : "";

        StringBuilder sb = new StringBuilder(fps);
        if (!ping.isEmpty()) sb.append("  |  ").append(ping);
        if (!coords.isEmpty()) sb.append("  |  ").append(coords);
        String meta = sb.toString();

        int titleW = tr.getWidth(title);
        int metaW = tr.getWidth(meta);
        int x = 10, y = 10, w = 18 + titleW + 10 + metaW + 10, h = 20;

        RenderUtil.drawGlassCard(ctx, x, y, w, h, 7, theme.cardBg, theme.borderGlow, theme.primary);
        if (cfg.winterMode && cfg.garland) RenderUtil.drawGarland(ctx, x, y + h - 1, w, 16);

        int dotColor = cfg.rainbowHud ? RenderUtil.rainbow(0, cfg.winterMode) : theme.primary;
        RenderUtil.fillRoundedRect(ctx, x + 6, y + 7, 6, 6, 3, dotColor);
        RenderUtil.fillRoundedRect(ctx, x + 7, y + 8, 4, 4, 2, theme.secondary);
        ctx.drawText(tr, title, x + 16, y + 6, cfg.rainbowHud ? dotColor : 0xFFFFFFFF, false);
        ctx.fill(x + 16 + titleW + 5, y + 5, x + 16 + titleW + 6, y + h - 5, 0x44FFFFFF);
        ctx.drawText(tr, meta, x + 16 + titleW + 10, y + 6, 0xFFDDE6F5, false);
    }

    private static void renderTargetHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw, int sh) {
        LivingEntity active = null;
        if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity looked) {
            active = looked;
        } else if (CombatEffects.lastTarget != null && CombatEffects.lastTarget.isAlive()
                && (System.currentTimeMillis() - CombatEffects.lastTargetTimeMs) < 3500L) {
            active = CombatEffects.lastTarget;
        }

        targetAlpha = RenderUtil.lerp(targetAlpha, active != null ? 1f : 0f, 0.14f);
        if (targetAlpha < 0.04f || active == null) return;

        int a = (int) (targetAlpha * 255);
        int w = 152, h = 44, x = sw / 2 + 28, y = sh / 2 + 12;

        int bg = RenderUtil.withAlpha(theme.cardBg, (int) (((theme.cardBg >> 24) & 0xFF) * targetAlpha));
        int border = RenderUtil.withAlpha(theme.borderGlow, (int) (((theme.borderGlow >> 24) & 0xFF) * targetAlpha));
        int glow = RenderUtil.withAlpha(theme.primary, (int) (80 * targetAlpha));
        RenderUtil.drawGlassCard(ctx, x, y, w, h, 8, bg, border, glow);
        if (cfg.winterMode && cfg.garland && targetAlpha > 0.7f) RenderUtil.drawGarland(ctx, x, y, w, 18);

        String name = active.getName().getString();
        if (name.length() > 14) name = name.substring(0, 14) + "...";
        String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        RenderUtil.fillRoundedGradientH(ctx, x + 7, y + 7, 30, 30, 7,
                RenderUtil.withAlpha(theme.primary, (int) (195 * targetAlpha)),
                RenderUtil.withAlpha(theme.secondary, (int) (195 * targetAlpha)));
        ctx.drawText(tr, initial, x + 7 + (30 - tr.getWidth(initial)) / 2, y + 18, RenderUtil.withAlpha(0xFFFFFFFF, a), false);

        ctx.drawText(tr, name, x + 43, y + 8, RenderUtil.withAlpha(0xFFFFFFFF, a), false);
        String distText = String.format("%.1fm", client.player.distanceTo(active));
        ctx.drawText(tr, distText, x + w - 8 - tr.getWidth(distText), y + 8, RenderUtil.withAlpha(0xFFCCE0F5, a), false);

        float maxHp = Math.max(1f, active.getMaxHealth());
        float hp = Math.max(0f, Math.min(maxHp, active.getHealth()));
        smoothedHp = RenderUtil.lerp(smoothedHp, hp, 0.16f);
        float hpRatio = Math.max(0f, Math.min(1f, smoothedHp / maxHp));

        ctx.drawText(tr, String.format("%.1f HP", hp), x + 43, y + 19, RenderUtil.withAlpha(theme.secondary, a), false);
        int armor = active.getArmor();
        if (armor > 0) {
            String armorStr = "AP " + armor;
            ctx.drawText(tr, armorStr, x + w - 8 - tr.getWidth(armorStr), y + 19, RenderUtil.withAlpha(0xFF9AC8FF, a), false);
        }

        int barX = x + 43, barY = y + 31, barW = w - 51, barH = 6;
        RenderUtil.fillRoundedRect(ctx, barX, barY, barW, barH, 3, RenderUtil.withAlpha(0xFF0A0A12, (int) (170 * targetAlpha)));
        int fillW = Math.max(hpRatio > 0.01f ? 6 : 0, Math.round(barW * hpRatio));
        if (fillW > 0) {
            RenderUtil.fillRoundedGradientH(ctx, barX, barY, fillW, barH, 3,
                    RenderUtil.withAlpha(theme.primary, a), RenderUtil.withAlpha(theme.secondary, a));
        }
    }

    private static void renderArmorHud(DrawContext ctx, MinecraftClient client, Theme theme, int sw, int sh) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int count = 0;
        boolean lowDur = false;
        for (EquipmentSlot s : slots) {
            ItemStack st = client.player.getEquippedStack(s);
            if (!st.isEmpty()) {
                count++;
                if (st.isDamageable() && (1f - (float) st.getDamage() / Math.max(1, st.getMaxDamage())) < 0.25f) lowDur = true;
            }
        }
        if (count == 0) return;

        int slotW = 22, w = count * slotW + 8, h = 26, x = sw / 2 + 102, y = sh - 30;
        if (x + w > sw - 6) { x = sw / 2 - w / 2; y = sh - 66; }

        RenderUtil.drawGlassCard(ctx, x, y, w, h, 7, theme.cardBg, lowDur ? 0xCCFF4D6D : theme.borderGlow, lowDur ? 0xFFFF4D6D : theme.primary);
        int drawX = x + 4;
        for (EquipmentSlot s : slots) {
            ItemStack stack = client.player.getEquippedStack(s);
            if (stack.isEmpty()) continue;
            ctx.drawItem(stack, drawX + 3, y + 3);
            if (stack.isDamageable()) {
                float pct = 1f - ((float) stack.getDamage() / Math.max(1, stack.getMaxDamage()));
                int durColor = pct > 0.5f ? 0xFF7AD7FF : (pct > 0.25f ? 0xFFFFD166 : 0xFFFF4D6D);
                ctx.fill(drawX + 3, y + 20, drawX + 19, y + 22, 0x88000000);
                ctx.fill(drawX + 3, y + 20, drawX + 3 + Math.round(16 * Math.max(0f, Math.min(1f, pct))), y + 22, durColor);
            }
            drawX += slotW;
        }
    }

    private static void renderEffectsHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        if (effects.isEmpty()) return;

        int y = 10;
        for (StatusEffectInstance effect : effects) {
            String name = effect.getEffectType().value().getName().getString();
            int amp = effect.getAmplifier() + 1;
            if (amp > 1) name += " " + amp;
            int totalSec = Math.max(0, effect.getDuration() / 20);
            String time = effect.isInfinite() ? "inf" : String.format("%d:%02d", totalSec / 60, totalSec % 60);

            int w = tr.getWidth(name) + 8 + tr.getWidth(time) + 18, h = 18, x = sw - w - 10;
            RenderUtil.drawGlassCard(ctx, x, y, w, h, 6, theme.cardBg, theme.borderGlow, theme.primary);
            RenderUtil.fillRoundedRect(ctx, x + 5, y + 6, 4, 6, 2, cfg.winterMode ? 0xFFFFD166 : theme.primary);
            ctx.drawText(tr, name, x + 13, y + 5, 0xFFFFFFFF, false);
            ctx.drawText(tr, time, x + w - 7 - tr.getWidth(time), y + 5, theme.secondary, false);
            y += 22;
            if (y > 140) break;
        }
    }

    private static void renderArrayList(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw) {
        List<String> enabled = new ArrayList<>();
        if (cfg.winterMode) enabled.add("WinterMode");
        if (cfg.attackVignette) enabled.add("AttackVignette");
        if (cfg.trajectoryPreview) enabled.add("Trajectory");
        if (cfg.jumpCircles) enabled.add(cfg.jumpDoubleWave ? "JumpCircles++" : "JumpCircles");
        if (!"Off".equalsIgnoreCase(cfg.getSwingStyle())) enabled.add("Swing:" + cfg.getSwingStyle());
        if (cfg.hitParticles) enabled.add("HitParticles");
        if (cfg.killEffect) enabled.add("NewYearKill");
        if (cfg.trails) enabled.add("Trails");
        if (cfg.bodyGlow) enabled.add("BodyGlow");
        if (cfg.hitSounds) enabled.add("Hit:" + cfg.getHitSoundName());
        if (cfg.smartSprint) enabled.add("SmartSprint");
        if (cfg.customNight) enabled.add("WinterNight");
        if (cfg.fullbright) enabled.add("Fullbright");
        if (enabled.isEmpty()) return;

        enabled.sort((a, b) -> Integer.compare(tr.getWidth(b), tr.getWidth(a)));
        int y = client.player.getStatusEffects().isEmpty() ? 10 : 148;
        for (int i = 0; i < enabled.size(); i++) {
            String mod = enabled.get(i);
            int w = tr.getWidth(mod) + 10, x = sw - w - 10;
            float t = enabled.size() <= 1 ? 0f : (float) i / (enabled.size() - 1);
            int accent = cfg.rainbowHud ? RenderUtil.rainbow(i * 180L, cfg.winterMode) : RenderUtil.lerpColor(theme.primary, theme.secondary, t);
            ctx.fill(x, y, x + w, y + 12, RenderUtil.withAlpha(theme.cardBg, 180));
            ctx.fill(x + w - 2, y, x + w, y + 12, accent);
            ctx.drawText(tr, mod, x + 4, y + 2, cfg.rainbowHud ? accent : 0xFFF2F8FF, false);
            y += 13;
        }
    }

    private static void renderKeystrokes(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, int sh) {
        int bx = 10, by = sh - 86, key = 20, gap = 3;
        drawKey(ctx, tr, theme, "W", bx + key + gap, by, key, key, client.options.forwardKey.isPressed());
        drawKey(ctx, tr, theme, "A", bx, by + key + gap, key, key, client.options.leftKey.isPressed());
        drawKey(ctx, tr, theme, "S", bx + key + gap, by + key + gap, key, key, client.options.backKey.isPressed());
        drawKey(ctx, tr, theme, "D", bx + (key + gap) * 2, by + key + gap, key, key, client.options.rightKey.isPressed());

        int wideW = key * 3 + gap * 2;
        drawKey(ctx, tr, theme, "SPACE", bx, by + (key + gap) * 2, wideW, 13, client.options.jumpKey.isPressed());
        int halfW = (wideW - gap) / 2;
        drawKey(ctx, tr, theme, "LMB " + CombatEffects.getLmbCps(), bx, by + (key + gap) * 2 + 16, halfW, 15, client.options.attackKey.isPressed());
        drawKey(ctx, tr, theme, "RMB " + CombatEffects.getRmbCps(), bx + halfW + gap, by + (key + gap) * 2 + 16, halfW, 15, client.options.useKey.isPressed());
    }

    private static void drawKey(DrawContext ctx, TextRenderer tr, Theme theme, String label, int x, int y, int w, int h, boolean pressed) {
        RenderUtil.fillRoundedRect(ctx, x, y, w, h, 4, pressed ? RenderUtil.withAlpha(theme.primary, 215) : RenderUtil.withAlpha(theme.cardBg, 195));
        RenderUtil.drawRoundedBorder(ctx, x, y, w, h, 4, pressed ? RenderUtil.withAlpha(theme.secondary, 235) : theme.borderGlow);
        ctx.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, false);
    }

    private static void renderCooldownsHud(DrawContext ctx, MinecraftClient client, Theme theme) {
        int x = 10, y = 40;
        for (Item item : TRACKED_COOLDOWNS) {
            ItemStack stack = new ItemStack(item);
            float progress = client.player.getItemCooldownManager().getCooldownProgress(stack, 0f);
            if (progress <= 0.01f) continue;

            int w = 78, h = 20;
            RenderUtil.drawGlassCard(ctx, x, y, w, h, 6, theme.cardBg, theme.borderGlow, theme.primary);
            ctx.drawItem(stack, x + 2, y + 2);
            RenderUtil.fillRoundedRect(ctx, x + 22, y + 7, 48, 5, 2, 0x88000000);
            RenderUtil.fillRoundedGradientH(ctx, x + 22, y + 7, Math.max(2, Math.round(48 * progress)), 5, 2, theme.primary, theme.secondary);
            y += 24;
        }
    }

    private static void renderCustomCrosshair(DrawContext ctx, MinecraftClient client, Theme theme, PulseConfig cfg, int sw, int sh) {
        int cx = sw / 2, cy = sh / 2;
        int gap = 3 + Math.round((1f - client.player.getAttackCooldownProgress(0f)) * 4f);
        int len = 4, col = RenderUtil.withAlpha(theme.secondary, 235);
        ctx.fill(cx, cy, cx + 1, cy + 1, cfg.winterMode ? 0xFFE6F9FF : 0xFFFFFFFF);
        ctx.fill(cx - gap - len, cy, cx - gap, cy + 1, col);
        ctx.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, col);
        ctx.fill(cx, cy - gap - len, cx + 1, cy - gap, col);
        ctx.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, col);

        long sinceHit = System.currentTimeMillis() - CombatEffects.lastHitmarkerMs;
        if (sinceHit < 220L) {
            int hmCol = RenderUtil.withAlpha(cfg.winterMode ? 0xFFFFD166 : 0xFFFF5C8A, (int) ((1f - sinceHit / 220f) * 255));
            for (int i = 3; i <= 6; i++) {
                ctx.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, hmCol);
                ctx.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, hmCol);
                ctx.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, hmCol);
                ctx.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, hmCol);
            }
        }
    }

    private static void renderDamagePopups(DrawContext ctx, TextRenderer tr, Theme theme, PulseConfig cfg, int sw, int sh) {
        long now = System.currentTimeMillis();
        int cx = sw / 2, cy = sh / 2 - 26;
        for (CombatEffects.DamagePopup p : CombatEffects.POPUPS) {
            float progress = (float) (now - p.createdAt) / p.lifetimeMs;
            if (progress < 0f || progress > 1f) continue;
            int alpha = Math.max(0, Math.min(255, (int) ((1f - progress * progress) * 255)));
            ctx.drawText(tr, p.text, Math.round(cx + p.offsetX + p.driftX * progress) - tr.getWidth(p.text) / 2,
                    Math.round(cy - progress * 34f), RenderUtil.withAlpha(p.color, alpha), true);
        }
        if (CombatEffects.comboHits >= 2) {
            String combo = CombatEffects.comboHits + (cfg.winterMode ? " * COMBO *" : " HIT COMBO");
            ctx.drawText(tr, combo, cx - tr.getWidth(combo) / 2, sh / 2 + 24, cfg.winterMode ? 0xFFFFD166 : theme.secondary, true);
        }
    }
}
