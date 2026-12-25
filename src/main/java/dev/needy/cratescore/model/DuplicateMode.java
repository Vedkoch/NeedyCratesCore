package dev.needy.cratescore.model;

/** What happens when a player rolls a "unique" reward they already own. */
public enum DuplicateMode {
    /** Give it again. */
    ALLOW,
    /** Roll again among rewards the player does not own yet (falls back to COMPENSATE). */
    REROLL,
    /** Give the reward's duplicate-commands / duplicate-money instead. */
    COMPENSATE;

    public static DuplicateMode parse(String s, DuplicateMode def) {
        if (s == null) return def;
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return def;
        }
    }

    public DuplicateMode next() {
        DuplicateMode[] v = values();
        return v[(ordinal() + 1) % v.length];
    }
}
