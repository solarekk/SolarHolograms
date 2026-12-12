package pl.solarcode.solarholograms;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SolarHolograms extends JavaPlugin implements CommandExecutor {

    private final Map<String, UUID> holograms = new HashMap<>();
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getCommand("solarholo").setExecutor(this);
        loadHolograms();
        getLogger().info("SolarHolograms (by solarcode) zostal wlaczony!");
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Komenda dostepna tylko dla graczy!");
            return true;
        }

        if (args.length < 2) {
            sendHelp(player);
            return true;
        }

        String action = args[0].toLowerCase();
        String name = args[1].toLowerCase();

        switch (action) {
            case "create" -> {
                if (args.length < 3) {
                    player.sendMessage(color("&cUzycie: /sh create <nazwa> <tekst>"));
                    return true;
                }
                if (holograms.containsKey(name)) {
                    player.sendMessage(color("&cHologram o takiej nazwie juz istnieje!"));
                    return true;
                }
                String text = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                createHologram(name, player.getLocation().add(0, 1.5, 0), List.of(text));
                player.sendMessage(color("&aUtworzono hologram &e" + name + "&a!"));
            }
            case "addline" -> {
                if (args.length < 3) {
                    player.sendMessage(color("&cUzycie: /sh addline <nazwa> <tekst>"));
                    return true;
                }
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                String newLine = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                List<String> lines = getConfig().getStringList("holograms." + name + ".lines");
                lines.add(newLine);
                updateHologramText(name, lines);
                player.sendMessage(color("&aDodano linie do hologramu &e" + name + "&a!"));
            }
            case "movehere" -> {
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                Entity entity = Bukkit.getEntity(holograms.get(name));
                if (entity != null) {
                    Location loc = player.getLocation().add(0, 1.5, 0);
                    entity.teleport(loc);
                    getConfig().set("holograms." + name + ".location", loc);
                    saveConfig();
                    player.sendMessage(color("&aPrzeniesiono hologram &e" + name + "&a!"));
                }
            }
            case "delete" -> {
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                Entity entity = Bukkit.getEntity(holograms.get(name));
                if (entity != null) entity.remove();
                holograms.remove(name);
                getConfig().set("holograms." + name, null);
                saveConfig();
                player.sendMessage(color("&cUsunieto hologram &e" + name + "&c!"));
            }
            default -> sendHelp(player);
        }
        return true;
    }

    private void createHologram(String name, Location loc, List<String> lines) {
        TextDisplay display = (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
        display.setBillboard(Display.Billboard.CENTER);
        display.setShadowed(true);
        display.setText(formatLines(lines));

        holograms.put(name, display.getUniqueId());
        getConfig().set("holograms." + name + ".uuid", display.getUniqueId().toString());
        getConfig().set("holograms." + name + ".location", loc);
        getConfig().set("holograms." + name + ".lines", lines);
        saveConfig();
    }

    private void updateHologramText(String name, List<String> lines) {
        Entity entity = Bukkit.getEntity(holograms.get(name));
        if (entity instanceof TextDisplay display) {
            display.setText(formatLines(lines));
        }
        getConfig().set("holograms." + name + ".lines", lines);
        saveConfig();
    }

    private void loadHolograms() {
        ConfigurationSection section = getConfig().getConfigurationSection("holograms");
        if (section == null) return;

        for (String name : section.getKeys(false)) {
            String uuidStr = section.getString(name + ".uuid");
            Location loc = section.getLocation(name + ".location");
            List<String> lines = section.getStringList(name + ".lines");

            if (uuidStr != null && loc != null) {
                UUID uuid = UUID.fromString(uuidStr);
                Entity entity = Bukkit.getEntity(uuid);
                if (entity instanceof TextDisplay display) {
                    display.setText(formatLines(lines));
                    holograms.put(name, uuid);
                } else {
                    createHologram(name, loc, lines);
                }
            }
        }
    }

    private String formatLines(List<String> lines) {
        return color(String.join("\n", lines));
    }

    private String color(String text) {
        Matcher matcher = hexPattern.matcher(text);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, ChatColor.of("#" + matcher.group(1)).toString());
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    private void sendHelp(Player player) {
        player.sendMessage(color("&6&lSolarHolograms &7by &esolarcode &7- Komendy:"));
        player.sendMessage(color("&e/sh create <nazwa> <tekst> &7- Tworzy hologram"));
        player.sendMessage(color("&e/sh addline <nazwa> <tekst> &7- Dodaje nowa linie"));
        player.sendMessage(color("&e/sh movehere <nazwa> &7- Przenosi hologram do Ciebie"));
        player.sendMessage(color("&e/sh delete <nazwa> &7- Usuwa hologram"));
    }
}
