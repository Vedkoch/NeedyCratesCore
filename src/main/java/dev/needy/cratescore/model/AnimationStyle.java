package dev.needy.cratescore.model;

public enum AnimationStyle {
    NONE, ROULETTE, SHUFFLE, SPIRAL;

    public static AnimationStyle parse(String s, AnimationStyle def) {
        if (s == null) return def;
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return def;
        }
    }

    public AnimationStyle next() {
        AnimationStyle[] v = values();
        return v[(ordinal() + 1) % v.length];
    }
}
