package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.service.OpenService;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import dev.needy.cratescore.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Cosmetic opening animation. The reward is already rolled (and keys consumed) before this GUI opens, so
 * closing the GUI, quitting or crashing can never be used to cancel, re-roll or duplicate anything.
 */
public final class AnimationGui extends Gui {
    private static final Material[] PANES = {
            Material.RED_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE,
            Material.LIME_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE, Material.BLUE_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE, Material.MAGENTA_STAINED_GLASS_PANE
    };
    private static final int[] RING = {0, 1, 2, 3, 4, 5, 6, 7, 8, 17, 26, 25, 24, 23, 22, 21, 20, 19, 18, 9};

    private final OpenService service;
    private final OpenService.Session session;
    private final Player player;
    private final Crate crate;
    private final ItemStack winIcon;
    private final Random rnd = new Random();
    private BukkitTask task;
    private boolean ended;

    public AnimationGui(NeedyCratesCore plugin, OpenService service, OpenService.Session session) {
        super(plugin);
        this.service = service;
        this.session = session;
        this.player = session.player;
        this.crate = session.crate;
        OpenService.Result res = session.results.get(0);
        ItemStack icon = res.reward().icon();
        if (res.duplicate()) Items.addLore(icon, List.of("", "<yellow>Duplicate - compensation given"));
        this.winIcon = icon;
        create(27, Msg.parse(plugin.getConfig().getString("gui.titles.animation", "<dark_gray>Opening %crate%"), "crate", crate.displayName));
        fillEmpty();
    }

    public void start() {
        switch (crate.animation) {
            case SHUFFLE -> shuffle();
            case SPIRAL -> spiral();
            default -> roulette();
        }
    }

    private ItemStack randomIcon() {
        List<Reward> all = new ArrayList<>();
        for (Reward r : crate.rewards) if (r.usable()) all.add(r);
        if (all.isEmpty()) return winIcon.clone();
        return all.get(rnd.nextInt(all.size())).icon();
    }

    private boolean stop() { return ended || !player.isOnline(); }

    // ---- ROULETTE: a strip scrolls through row 2 and slows down -------------------------------------------------

    private void roulette() {
        int steps = Math.max(10, plugin.getConfig().getInt("animations.roulette-steps", 32));
        List<ItemStack> strip = new ArrayList<>();
        for (int i = 0; i < steps + 9; i++) strip.add(randomIcon());
        strip.set(steps + 4, winIcon.clone());
        ItemStack pointer = Items.simple(Material.HOPPER, "<yellow>\u25BC");
        set(4, pointer, null);
        set(22, Items.simple(Material.HOPPER, "<yellow>\u25B2"), null);
        rouletteStep(strip, 0, steps);
    }

    private void rouletteStep(List<ItemStack> strip, int i, int steps) {
        if (stop()) return;
        for (int k = 0; k < 9; k++) inv.setItem(9 + k, strip.get(i + k).clone());
        if (i >= steps) {
            reveal();
            return;
        }
        Sounds.play(plugin, player, "tick");
        int delay = 1 + (int) (10.0 * i * i / ((double) steps * steps));
        task = Bukkit.getScheduler().runTaskLater(plugin, () -> rouletteStep(strip, i + 1, steps), delay);
    }

    // ---- SHUFFLE: every slot flickers, then collapses to the winner -----------------------------------------------

    private void shuffle() {
        int frames = Math.max(5, plugin.getConfig().getInt("animations.shuffle-frames", 22));
        task = new BukkitRunnable() {
            int f = 0;

            @Override
            public void run() {
                if (stop()) {
                    cancel();
                    return;
                }
                if (f >= frames) {
                    cancel();
                    reveal();
                    return;
                }
                for (int s = 0; s < 27; s++) {
                    inv.setItem(s, rnd.nextInt(3) == 0 ? randomIcon() : Items.pane(PANES[rnd.nextInt(PANES.length)]));
                }
                Sounds.play(plugin, player, "tick");
                f++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    // ---- SPIRAL: coloured panes chase around the border while the middle flickers ------------------------------------

    private void spiral() {
        int frames = RING.length * 2;
        task = new BukkitRunnable() {
            int f = 0;

            @Override
            public void run() {
                if (stop()) {
                    cancel();
                    return;
                }
                if (f >= frames) {
                    cancel();
                    reveal();
                    return;
                }
                inv.setItem(RING[f % RING.length], Items.pane(PANES[rnd.nextInt(PANES.length)]));
                for (int s = 10; s <= 16; s++) inv.setItem(s, randomIcon());
                Sounds.play(plugin, player, "tick");
                f++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    // ---- reveal ---------------------------------------------------------------------------------------------------

    private void reveal() {
        ended = true;
        ItemStack green = Items.pane(Material.LIME_STAINED_GLASS_PANE);
        for (int s = 0; s < 27; s++) inv.setItem(s, green.clone());
        inv.setItem(13, winIcon.clone());
        Sounds.play(plugin, player, "win");
        service.finish(session); // deliver the reward the moment it is revealed
        long delay = Math.max(5, plugin.getConfig().getLong("animations.close-delay-ticks", 30));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == this) player.closeInventory();
        }, delay);
    }

    @Override
    public void onClose(Player p) {
        ended = true;
        if (task != null) task.cancel();
        service.onAnimationClose(p, this);
    }
}
