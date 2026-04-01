package com.serverfriends.tab;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class TabLines extends JavaPlugin implements Listener {
    private String line1;
    private String line2;
    private String lastLine2;

    public void onEnable() {
        saveDefaultConfig();
        line1 = trim16(getConfig().getString("line1", "Server for frien"));
        line2 = getConfig().getString("line2", "TPS: {tps}");
        lastLine2 = null;

        Bukkit.getPluginManager().registerEvents(this, this);

        addLineToAll(line1);
        updateLine2();

        Bukkit.getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            public void run() {
                updateLine2();
            }
        }, 100L, 100L);
    }

    public void onDisable() {
        removeLineFromAll(line1);
        if (lastLine2 != null) removeLineFromAll(lastLine2);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent e) {
        final Player p = e.getPlayer();
        // send header immediately
        sendToPlayer(p, line1, true);
        // push footer after a short delay so it tends to be last
        if (lastLine2 != null) {
            Bukkit.getScheduler().scheduleSyncDelayedTask(this, new Runnable() {
                public void run() {
                    sendToPlayer(p, lastLine2, true);
                }
            }, 2L);
        }
    }

    private void updateLine2() {
        double tps = getTps();
        String current = trim16(line2.replace("{tps}", String.format("%.1f", tps)));
        if (lastLine2 != null && !lastLine2.equals(current)) {
            removeLineFromAll(lastLine2);
        }
        // re-add footer to try to keep it at bottom
        addLineToAll(current);
        lastLine2 = current;
    }

    private double getTps() {
        org.bukkit.plugin.Plugin p = Bukkit.getPluginManager().getPlugin("TpsPlugin");
        if (p instanceof com.serverfriends.tps.TpsPlugin) {
            return ((com.serverfriends.tps.TpsPlugin) p).getTps();
        }
        return 20.0;
    }

    private String trim16(String s) {
        if (s == null) return "";
        if (s.length() <= 16) return s;
        return s.substring(0, 16);
    }

    private void addLineToAll(String name) {
        sendToAll(name, true);
    }

    private void removeLineFromAll(String name) {
        sendToAll(name, false);
    }

    private void sendToAll(String name, boolean online) {
        try {
            Object packet = createPacket(name, online, 0);
            for (Player p : Bukkit.getOnlinePlayers()) {
                sendPacket(p, packet);
            }
        } catch (Exception e) {
            getLogger().warning("Failed to send tab line: " + e.getMessage());
        }
    }

    private void sendToPlayer(Player player, String name, boolean online) {
        try {
            Object packet = createPacket(name, online, 0);
            sendPacket(player, packet);
        } catch (Exception e) {
            getLogger().warning("Failed to send tab line: " + e.getMessage());
        }
    }

    private Object createPacket(String name, boolean online, int ping) throws Exception {
        Class<?> packetClass = Class.forName("net.minecraft.server.Packet201PlayerInfo");
        Constructor<?> c = packetClass.getConstructor(String.class, boolean.class, int.class);
        return c.newInstance(name, online, ping);
    }

    private void sendPacket(Player player, Object packet) throws Exception {
        Class<?> craftPlayerClass = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
        Object craftPlayer = craftPlayerClass.cast(player);
        Method getHandle = craftPlayerClass.getMethod("getHandle");
        Object handle = getHandle.invoke(craftPlayer);

        Object connection;
        try {
            Field pcField = handle.getClass().getField("playerConnection");
            connection = pcField.get(handle);
        } catch (Exception ex) {
            Field nsField = handle.getClass().getField("netServerHandler");
            connection = nsField.get(handle);
        }

        Method sendPacket = connection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.Packet"));
        sendPacket.invoke(connection, packet);
    }
}
