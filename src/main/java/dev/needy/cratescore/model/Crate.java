package dev.needy.cratescore.model;

import dev.needy.cratescore.util.Items;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Crate {
    public final String id;
    public String displayName;
    public Material icon = Material.CHEST;
    public AnimationStyle animation = AnimationStyle.ROULETTE;
    public DuplicateMode duplicateMode = DuplicateMode.ALLOW;
    public int multiOpen = 1;
    public boolean virtualKeys = true;
    public String permission = "";
    public Material keyMaterial = Material.TRIPWIRE_HOOK;
    public String keyName;
    public List<String> keyLore = new ArrayList<>();
    public boolean keyGlow = true;
    public final List<Reward> rewards = new ArrayList<>();
    /** Block locations, encoded as world;x;y;z */
    public final Set<String> locations = new LinkedHashSet<>();

    public Crate(String id) {
        this.id = id;
        this.displayName = "<white>" + id;
    }

    public ItemStack iconItem() {
        return Items.named(icon, displayName, null);
    }

    public Reward reward(String rewardId) {
        for (Reward r : rewards) if (r.id.equals(rewardId)) return r;
        return null;
    }

    public boolean hasItemRewards() {
        for (Reward r : rewards) if (r.item != null) return true;
        return false;
    }
}
