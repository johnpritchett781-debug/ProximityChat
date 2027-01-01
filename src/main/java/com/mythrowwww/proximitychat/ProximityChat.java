
package com.mythrowwww.proximitychat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import io.papermc.paper.advancement.AdvancementDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ProximityChat extends JavaPlugin implements Listener {

    private double radius;
    private double radiusSquared;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);

        getLogger().info("ProximityChat enabled! Radius: " + radius);
    }

    private void loadSettings() {
        radius = Math.max(0, getConfig().getDouble("radius", 512));
        radiusSquared = radius * radius;
    }

    private boolean enabled(String type) {
        return getConfig().getBoolean("messages." + type, true);
    }

    private boolean nearby(Player sender, Player recipient) {
        if (!sender.getWorld().equals(recipient.getWorld())) {
            return false;
        }

        Location a = sender.getLocation();
        Location b = recipient.getLocation();

        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();

        return dx * dx + dz * dz <= radiusSquared;
    }

    private void sendNearby(Player sender, Component message) {
        for (Player recipient : Bukkit.getOnlinePlayers()) {
            if (nearby(sender, recipient)) {
                recipient.sendMessage(message);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!enabled("chat")) return;

        event.viewers().removeIf(audience ->
            audience instanceof Player recipient
                && !nearby(event.getPlayer(), recipient)
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        if (!enabled("join")) return;
        if (event.joinMessage() == null) return;

        Component message = event.joinMessage();
        event.joinMessage(null);

        sendNearby(event.getPlayer(), message);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLeave(PlayerQuitEvent event) {
        if (!enabled("leave")) return;
        if (event.quitMessage() == null) return;

        Component message = event.quitMessage();
        event.quitMessage(null);

        Player leaving = event.getPlayer();

        for (Player recipient : Bukkit.getOnlinePlayers()) {
            if (!recipient.equals(leaving) && nearby(leaving, recipient)) {
                recipient.sendMessage(message);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        if (!enabled("death")) return;
        if (event.deathMessage() == null) return;

        Component message = event.deathMessage();
        event.deathMessage(null);

        sendNearby(event.getEntity(), message);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!enabled("advancements")) return;

        AdvancementDisplay display =
            event.getAdvancement().getDisplay();

        if (display == null || !display.doesAnnounceToChat()) return;

        Player player = event.getPlayer();

        Component message = Component.text(player.getName(),
                NamedTextColor.YELLOW)
            .append(Component.text(" has made the advancement ",
                NamedTextColor.WHITE))
            .append(display.title().color(NamedTextColor.GREEN));

        sendNearby(player, message);
    }
}
