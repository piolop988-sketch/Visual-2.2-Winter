package pro.pulsevisual.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class PulseConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("pulsevisual.json");

    public static final String[] HIT_SOUNDS = {"Bell", "Ding", "Skeet", "Pop", "Crit", "Anvil", "Orb"};
    public static final String[] SWING_STYLES = {"Off", "1.7", "Smooth", "Sigma", "Spin", "Push", "Down"};
    public static final String[] JUMP_PARTICLE_STYLES = {"Burst", "SpiralVortex", "RingBurst"};

    public static PulseConfig INSTANCE = new PulseConfig();

    // Winter & Atmosphere
    public boolean winterMode = true;
    public boolean worldSnow = true;
    public boolean hudSnow = true;
    public boolean garland = true;
    public boolean customNight = false;
    public boolean rainbowHud = false;

    // HUD
    public boolean watermark = true;
    public boolean targetHud = true;
    public boolean armorHud = true;
    public boolean effectsHud = true;
    public boolean keystrokes = true;
    public boolean arrayList = true;
    public boolean cooldownsHud = true;
    public boolean customCrosshair = true;
    public boolean showCoords = true;
    public boolean showPing = true;

    // Combat FX (incl. ported NexusPVP modules)
    public boolean attackVignette = true;
    public boolean hitParticles = true;
    public boolean critBurst = true;
    public boolean killEffect = true;
    public boolean damagePopups = true;
    public boolean hitSounds = true;
    public int hitSoundIndex = 0;
    public boolean swordSlash = true;
    public boolean hitColorFlash = true;

    // World & Player
    public boolean jumpCircles = true;
    public boolean jumpDoubleWave = true;
    public boolean jumpParticles = true;
    public int jumpParticleStyleIndex = 0;
    public boolean trajectoryPreview = true;
    public boolean trails = true;
    public boolean bodyGlow = true;
    public boolean fullbright = false;
    public boolean smartSprint = true;
    public boolean zoomEnabled = true;

    // SwingAnimations & ViewModel
    public int swingStyleIndex = 1; // default "1.7"
    public float swingSpeed = 1.0f;
    public float viewModelX = 0.0f;
    public float viewModelY = 0.0f;
    public float viewModelZ = 0.0f;

    // UI
    public int themeIndex = 0;
    public boolean compactGui = false;

    public Theme getTheme() { return Theme.byIndex(themeIndex); }
    public String getHitSoundName() { return HIT_SOUNDS[Math.floorMod(hitSoundIndex, HIT_SOUNDS.length)]; }
    public String getSwingStyle() { return SWING_STYLES[Math.floorMod(swingStyleIndex, SWING_STYLES.length)]; }
    public String getJumpParticleStyle() { return JUMP_PARTICLE_STYLES[Math.floorMod(jumpParticleStyleIndex, JUMP_PARTICLE_STYLES.length)]; }

    public void nextTheme() { themeIndex = (themeIndex + 1) % Theme.values().length; save(); }
    public void nextHitSound() { hitSoundIndex = (hitSoundIndex + 1) % HIT_SOUNDS.length; save(); }
    public void nextSwingStyle() { swingStyleIndex = (swingStyleIndex + 1) % SWING_STYLES.length; save(); }
    public void nextJumpParticleStyle() { jumpParticleStyleIndex = (jumpParticleStyleIndex + 1) % JUMP_PARTICLE_STYLES.length; save(); }

    public void resetDefaults() {
        INSTANCE = new PulseConfig();
        save();
    }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            INSTANCE = new PulseConfig();
            save();
            return;
        }
        try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
            PulseConfig loaded = GSON.fromJson(reader, PulseConfig.class);
            if (loaded != null) INSTANCE = loaded;
        } catch (Exception ignored) {
            INSTANCE = new PulseConfig();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (Exception ignored) {
        }
    }
}
