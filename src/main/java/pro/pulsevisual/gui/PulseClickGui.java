package pro.pulsevisual.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;
import pro.pulsevisual.render.RenderUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class PulseClickGui extends Screen {
    private record ToggleEntry(String label, BooleanSupplier getter, Consumer<Boolean> setter, int x, int y, int w, int h) {}
    private static final class Snowflake {
        float x, y, speed, size, sway;
        Snowflake(float x, float y, float speed, float size, float sway) {
            this.x = x; this.y = y; this.speed = speed; this.size = size; this.sway = sway;
        }
    }

    private final List<ToggleEntry> toggles = new ArrayList<>();
    private final List<Snowflake> snowflakes = new ArrayList<>();
    private final Random random = new Random();
    private int panelX, panelY, panelW, panelH;

    public PulseClickGui() {
        super(Text.literal("Pulse Visual 2.2 Winter"));
    }

    @Override
    protected void init() {
        this.clearChildren();
        this.toggles.clear();
        this.snowflakes.clear();

        for (int i = 0; i < 45; i++) {
            snowflakes.add(new Snowflake(
                    random.nextFloat() * Math.max(1, this.width),
                    random.nextFloat() * Math.max(1, this.height),
                    0.45f + random.nextFloat() * 0.9f,
                    1f + random.nextFloat() * 2f,
                    random.nextFloat() * 6.28f));
        }

        PulseConfig cfg = PulseConfig.INSTANCE;
        panelW = 448;
        panelH = 336;
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        int col1 = panelX + 14, col2 = panelX + 158, col3 = panelX + 302;
        int w = 132, y = panelY + 48, row = 26;

        // Column 1: HUD
        addToggle("Watermark",     () -> cfg.watermark,         v -> cfg.watermark = v,         col1, y,          w, 21);
        addToggle("Target HUD",    () -> cfg.targetHud,         v -> cfg.targetHud = v,         col1, y + row,    w, 21);
        addToggle("Armor HUD",     () -> cfg.armorHud,          v -> cfg.armorHud = v,          col1, y + row*2,  w, 21);
        addToggle("Potion HUD",    () -> cfg.effectsHud,        v -> cfg.effectsHud = v,        col1, y + row*3,  w, 21);
        addToggle("Keystrokes",    () -> cfg.keystrokes,        v -> cfg.keystrokes = v,        col1, y + row*4,  w, 21);
        addToggle("ArrayList",     () -> cfg.arrayList,         v -> cfg.arrayList = v,         col1, y + row*5,  w, 21);
        addToggle("Rainbow HUD",   () -> cfg.rainbowHud,        v -> cfg.rainbowHud = v,        col1, y + row*6,  w, 21);
        addToggle("Garland FX",    () -> cfg.garland,           v -> cfg.garland = v,           col1, y + row*7,  w, 21);

        // Column 2: Combat FX
        addToggle("AttackVignette",() -> cfg.attackVignette,    v -> cfg.attackVignette = v,    col2, y,          w, 21);
        addToggle("Hit Particles", () -> cfg.hitParticles,      v -> cfg.hitParticles = v,      col2, y + row,    w, 21);
        addToggle("Hit Color",     () -> cfg.hitColorFlash,     v -> cfg.hitColorFlash = v,     col2, y + row*2,  w, 21);
        addToggle("Kill Firework", () -> cfg.killEffect,        v -> cfg.killEffect = v,        col2, y + row*3,  w, 21);
        addToggle("Dmg Popups",    () -> cfg.damagePopups,      v -> cfg.damagePopups = v,      col2, y + row*4,  w, 21);
        addToggle("Hit Sounds",    () -> cfg.hitSounds,         v -> cfg.hitSounds = v,         col2, y + row*5,  w, 21);
        addToggle("Sword Slash",   () -> cfg.swordSlash,        v -> cfg.swordSlash = v,        col2, y + row*6,  w, 21);
        addToggle("Crosshair",     () -> cfg.customCrosshair,   v -> cfg.customCrosshair = v,   col2, y + row*7,  w, 21);

        // Column 3: World & Winter
        addToggle("Winter Mode",   () -> cfg.winterMode,        v -> cfg.winterMode = v,        col3, y,          w, 21);
        addToggle("World Snow",    () -> cfg.worldSnow,         v -> cfg.worldSnow = v,         col3, y + row,    w, 21);
        addToggle("Winter Night",  () -> cfg.customNight,       v -> cfg.customNight = v,       col3, y + row*2,  w, 21);
        addToggle("Trajectory",    () -> cfg.trajectoryPreview, v -> cfg.trajectoryPreview = v, col3, y + row*3,  w, 21);
        addToggle("JumpCircles++", () -> cfg.jumpCircles,       v -> cfg.jumpCircles = v,       col3, y + row*4,  w, 21);
        addToggle("Trails",        () -> cfg.trails,            v -> cfg.trails = v,            col3, y + row*5,  w, 21);
        addToggle("Body Glow",     () -> cfg.bodyGlow,          v -> cfg.bodyGlow = v,          col3, y + row*6,  w, 21);
        addToggle("Fullbright",    () -> cfg.fullbright,        v -> toggleFullbright(cfg, v),  col3, y + row*7,  w, 21);

        // Mode switcher row
        int modeY = panelY + panelH - 58;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Swing: " + cfg.getSwingStyle()), btn -> {
            cfg.nextSwingStyle();
            btn.setMessage(Text.literal("Swing: " + cfg.getSwingStyle()));
        }).dimensions(col1, modeY, w, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Sound: " + cfg.getHitSoundName()), btn -> {
            cfg.nextHitSound();
            btn.setMessage(Text.literal("Sound: " + cfg.getHitSoundName()));
        }).dimensions(col2, modeY, w, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Jump: " + cfg.getJumpParticleStyle()), btn -> {
            cfg.nextJumpParticleStyle();
            btn.setMessage(Text.literal("Jump: " + cfg.getJumpParticleStyle()));
        }).dimensions(col3, modeY, w, 20).build());

        // Bottom row
        int bottomY = panelY + panelH - 30;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Theme: " + cfg.getTheme().displayName), btn -> {
            cfg.nextTheme();
            btn.setMessage(Text.literal("Theme: " + cfg.getTheme().displayName));
        }).dimensions(col1, bottomY, 200, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("HUD Snow: " + (cfg.hudSnow ? "ON" : "OFF")), btn -> {
            cfg.hudSnow = !cfg.hudSnow;
            PulseConfig.save();
            btn.setMessage(Text.literal("HUD Snow: " + (cfg.hudSnow ? "ON" : "OFF")));
        }).dimensions(panelX + 220, bottomY, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), btn -> {
            cfg.resetDefaults();
            this.init();
        }).dimensions(panelX + 326, bottomY, 52, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> this.close())
                .dimensions(panelX + 382, bottomY, 52, 20).build());
    }

    private void toggleFullbright(PulseConfig cfg, boolean enabled) {
        cfg.fullbright = enabled;
        if (this.client != null) this.client.options.getGamma().setValue(enabled ? 1.0 : 0.5);
    }

    private void addToggle(String label, BooleanSupplier getter, Consumer<Boolean> setter, int x, int y, int w, int h) {
        toggles.add(new ToggleEntry(label, getter, setter, x, y, w, h));
        this.addDrawableChild(ButtonWidget.builder(Text.empty(), btn -> {
            setter.accept(!getter.getAsBoolean());
            PulseConfig.save();
        }).dimensions(x, y, w, h).build()).setAlpha(0.0f);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        ctx.fill(0, 0, this.width, this.height, 0x7A070B14);

        if (cfg.winterMode && cfg.hudSnow) {
            double time = System.currentTimeMillis() / 900.0;
            for (Snowflake s : snowflakes) {
                s.y += s.speed;
                s.x += (float) Math.sin(time + s.sway) * 0.35f;
                if (s.y > this.height) { s.y = -4; s.x = random.nextFloat() * this.width; }
                int sz = Math.max(1, Math.round(s.size));
                RenderUtil.fillRoundedRect(ctx, Math.round(s.x), Math.round(s.y), sz, sz, sz / 2, 0xBBFFFFFF);
            }
        }

        RenderUtil.drawGlassCard(ctx, panelX, panelY, panelW, panelH, 12, theme.cardBg, theme.borderGlow, theme.primary);
        if (cfg.winterMode && cfg.garland) RenderUtil.drawGarland(ctx, panelX + 8, panelY + 29, panelW - 16, 22);
        else ctx.fill(panelX + 12, panelY + 30, panelX + panelW - 12, panelY + 31, 0x26FFFFFF);

        RenderUtil.fillRoundedRect(ctx, panelX + 12, panelY + 12, 7, 7, 3, 0xFFFF5F57);
        RenderUtil.fillRoundedRect(ctx, panelX + 23, panelY + 12, 7, 7, 3, 0xFFFEBC2E);
        RenderUtil.fillRoundedRect(ctx, panelX + 34, panelY + 12, 7, 7, 3, 0xFF28C840);

        String title = cfg.winterMode ? "PULSE VISUAL 2.2  *  WINTER EDITION" : "PULSE VISUAL 2.2  •  1.21.11 FABRIC";
        ctx.drawText(this.textRenderer, title, panelX + (panelW - this.textRenderer.getWidth(title)) / 2, panelY + 12, 0xFFFFFFFF, false);

        ctx.drawText(this.textRenderer, "HUD", panelX + 16, panelY + 37, theme.secondary, false);
        ctx.drawText(this.textRenderer, "COMBAT FX", panelX + 160, panelY + 37, theme.secondary, false);
        ctx.drawText(this.textRenderer, "WORLD & WINTER", panelX + 304, panelY + 37, theme.secondary, false);

        for (ToggleEntry t : toggles) {
            boolean enabled = t.getter().getAsBoolean();
            boolean hovered = mouseX >= t.x() && mouseX <= t.x() + t.w() && mouseY >= t.y() && mouseY <= t.y() + t.h();
            RenderUtil.fillRoundedRect(ctx, t.x(), t.y(), t.w(), t.h(), 5,
                    enabled ? RenderUtil.withAlpha(theme.primary, hovered ? 60 : 40) : RenderUtil.withAlpha(0xFFFFFFFF, hovered ? 22 : 11));
            RenderUtil.drawRoundedBorder(ctx, t.x(), t.y(), t.w(), t.h(), 5,
                    enabled ? RenderUtil.withAlpha(theme.primary, 155) : 0x20FFFFFF);
            ctx.drawText(this.textRenderer, t.label(), t.x() + 7, t.y() + (t.h() - 8) / 2, 0xFFFFFFFF, false);

            int swX = t.x() + t.w() - 26, swY = t.y() + (t.h() - 10) / 2;
            if (enabled) {
                RenderUtil.fillRoundedGradientH(ctx, swX, swY, 20, 10, 5, theme.primary, theme.secondary);
                RenderUtil.fillRoundedRect(ctx, swX + 11, swY + 2, 6, 6, 3, 0xFFFFFFFF);
            } else {
                RenderUtil.fillRoundedRect(ctx, swX, swY, 20, 10, 5, 0x55222634);
                RenderUtil.fillRoundedRect(ctx, swX + 2, swY + 2, 6, 6, 3, 0xFFBBBBCC);
            }
        }

        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void close() { PulseConfig.save(); super.close(); }

    @Override
    public boolean shouldPause() { return false; }
}
