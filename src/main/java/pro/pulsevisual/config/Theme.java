package pro.pulsevisual.config;

public enum Theme {
    WINTER_FROST("Winter Frost",   0xFF7AD7FF, 0xFFFFFFFF, 0xD80F1824, 0x4A8CE6FF),
    NEW_YEAR("New Year",           0xFFFF4D6D, 0xFFFFD166, 0xD81B1115, 0x4AFFD166),
    PULSE_PURPLE("Pulse Purple",   0xFF9B5CFF, 0xFF5CE1E6, 0xD814141F, 0x429B5CFF),
    FROST_BLUE("Frost Blue",       0xFF4DA3FF, 0xFF8CE6FF, 0xD8101622, 0x424DA3FF),
    AURORA_CYAN("Aurora Cyan",     0xFF2CE5B5, 0xFF5CA8FF, 0xD80E1B1C, 0x422CE5B5),
    SUNSET_ROSE("Sunset Rose",     0xFFFF5C8A, 0xFFFFB25C, 0xD81F1218, 0x42FF5C8A),
    MONO_WHITE("White Glass",      0xFFFFFFFF, 0xFFB8C4D9, 0xD414161A, 0x3AFFFFFF);

    public final String displayName;
    public final int primary;
    public final int secondary;
    public final int cardBg;
    public final int borderGlow;

    Theme(String displayName, int primary, int secondary, int cardBg, int borderGlow) {
        this.displayName = displayName;
        this.primary = primary;
        this.secondary = secondary;
        this.cardBg = cardBg;
        this.borderGlow = borderGlow;
    }

    public static Theme byIndex(int index) {
        Theme[] values = values();
        return (index < 0 || index >= values.length) ? WINTER_FROST : values[index];
    }
}
