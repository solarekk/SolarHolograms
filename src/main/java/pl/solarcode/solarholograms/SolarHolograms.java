package pl.solarcode.solarholograms;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SolarHolograms extends JavaPlugin implements CommandExecutor, TabCompleter {

    private final Map<String, UUID> holograms = new HashMap<>();
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private HoloGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.gui = new HoloGui(this);
        if (getCommand("solarholo") != null) {
            getCommand("solarholo").setExecutor(this);
            getCommand("solarholo").setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(gui, this);
        loadHolograms();
        getLogger().info("SolarHolograms v1.1.0 (by solarcode) wlaczony!");
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    public Map<String, UUID> getHolograms() {
        return holograms;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if (args.length == 0) {
            sendHelp(player);
            return true;
        }
        String action = args[0].toLowerCase();
        if (action.equals("panel") || action.equals("gui")) {
            gui.openMainPanel(player);
            return true;
        }
        if (action.equals("list")) {
            player.sendMessage(color("&6&lHologramy (" + holograms.size() + "): &e" + String.join(", ", holograms.keySet())));
            return true;
        }
        if (args.length < 2) {
            sendHelp(player);
            return true;
        }
        String name = args[1].toLowerCase();
        switch (action) {
            case "create" -> {
                if (args.length < 3 || holograms.containsKey(name)) {
                    player.sendMessage(color("&cUzycie: /sh create <nazwa> <tekst>"));
                    return true;
                }
                createHologram(name, player.getLocation().add(0, 1.5, 0), List.of(String.join(" ", Arrays.copyOfRange(args, 2, args.length))));
                player.sendMessage(color("&aUtworzono hologram &e" + name + "&a!"));
            }
            case "addline" -> {
                if (!holograms.containsKey(name) || args.length < 3) return true;
                List<String> lines = new ArrayList<>(getConfig().getStringList("holograms." + name + ".lines"));
                lines.add(String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
                updateText(name, lines);
                player.sendMessage(color("&aDodano linie do &e" + name + "&a!"));
            }
            case "setline" -> {
                if (!holograms.containsKey(name) || args.length < 4) return true;
                int idx = Integer.parseInt(args[2]) - 1;
                List<String> lines = new ArrayList<>(getConfig().getStringList("holograms." + name + ".lines"));
                if (idx >= 0 && idx < lines.size()) {
                    lines.set(idx, String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
                    updateText(name, lines);
                    player.sendMessage(color("&aZmieniono linie #" + (idx + 1) + "!"));
                }
            }
            case "removeline" -> {
                if (!holograms.containsKey(name) || args.length < 3) return true;
                int idx = Integer.parseInt(args[2]) - 1;
                List<String> lines = new ArrayList<>(getConfig().getStringList("holograms." + name + ".lines"));
                if (lines.size() > 1 && idx >= 0 && idx < lines.size()) {
                    lines.remove(idx);
                    updateText(name, lines);
                    player.sendMessage(color("&aUsunieto linie #" + (idx + 1) + "!"));
                }
            }
            case "scale" -> {
                if (!holograms.containsKey(name) || args.length < 3) return true;
                float s = Math.max(0.1f, Math.min(10.0f, Float.parseFloat(args[2])));
                setScale(name, s);
                player.sendMessage(color("&aSkala: &b" + s + "x"));
            }
            case "billboard" -> {
                if (!holograms.containsKey(name) || args.length < 3) return true;
                setBillboard(name, Display.Billboard.valueOf(args[2].toUpperCase()));
                player.sendMessage(color("&aZmieniono obrot!"));
            }
            case "movehere" -> {
                if (holograms.containsKey(name)) {
                    moveHere(name, player.getLocation().add(0, 1.5, 0));
                    player.sendMessage(color("&aPrzeniesiono &e" + name + "&a!"));
                }
            }
            case "tp" -> {
                Entity e = Bukkit.getEntity(holograms.get(name));
                if (e != null) player.teleport(e.getLocation());
            }
            case "delete" -> {
                if (holograms.containsKey(name)) {
                    deleteHolo(name);
                    player.sendMessage(color("&cUsunieto &e" + name + "&c!"));
                }
            }
            default -> sendHelp(player);
        }
        return true;
    }

    private void createHologram(String name, Location loc, List<String> lines) {
        TextDisplay td = (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
        td.setBillboard(Display.Billboard.CENTER);
        td.setShadowed(true);
        td.setText(color(String.join("\n", lines)));
        holograms.put(name, td.getUniqueId());
        getConfig().set("holograms." + name + ".uuid", td.getUniqueId().toString());
        getConfig().set("holograms." + name + ".location", loc);
        getConfig().set("holograms." + name + ".lines", lines);
        getConfig().set("holograms." + name + ".scale", 1.0);
        getConfig().set("holograms." + name + ".billboard", "CENTER");
        getConfig().set("holograms." + name + ".shadow", true);
        getConfig().set("holograms." + name + ".transparent", false);
        saveConfig();
    }

    public void updateText(String name, List<String> lines) {
        if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setText(color(String.join("\n", lines)));
        getConfig().set("holograms." + name + ".lines", lines);
        saveConfig();
    }

    public void setScale(String name, float s) {
        if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) {
            Transformation t = td.getTransformation();
            td.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(s, s, s), t.getRightRotation()));
        }
        getConfig().set("holograms." + name + ".scale", (double) s);
        saveConfig();
    }

    public void setBillboard(String name, Display.Billboard bb) {
        if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setBillboard(bb);
        getConfig().set("holograms." + name + ".billboard", bb.name());
        saveConfig();
    }

    public void moveHere(String name, Location loc) {
        Entity e = Bukkit.getEntity(holograms.get(name));
        if (e != null) {
            e.teleport(loc);
            getConfig().set("holograms." + name + ".location", loc);
            saveConfig();
        }
    }

    public void deleteHolo(String name) {
        Entity e = Bukkit.getEntity(holograms.get(name));
        if (e != null) e.remove();
        holograms.remove(name);
        getConfig().set("holograms." + name, null);
        saveConfig();
    }

    private void loadHolograms() {
        ConfigurationSection sec = getConfig().getConfigurationSection("holograms");
        if (sec == null) return;
        for (String name : sec.getKeys(false)) {
            String uuidStr = sec.getString(name + ".uuid");
            Location loc = sec.getLocation(name + ".location");
            List<String> lines = sec.getStringList(name + ".lines");
            float s = (float) sec.getDouble(name + ".scale", 1.0);
            String bb = sec.getString(name + ".billboard", "CENTER");
            boolean sh = sec.getBoolean(name + ".shadow", true);
            boolean tr = sec.getBoolean(name + ".transparent", false);
            if (uuidStr != null && loc != null) {
                Entity en = Bukkit.getEntity(UUID.fromString(uuidStr));
                TextDisplay td = (en instanceof TextDisplay ex) ? ex : (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
                getConfig().set("holograms." + name + ".uuid", td.getUniqueId().toString());
                td.setText(color(String.join("\n", lines)));
                td.setBillboard(Display.Billboard.valueOf(bb));
                td.setShadowed(sh);
                td.setBackgroundColor(tr ? Color.fromARGB(0, 0, 0, 0) : null);
                Transformation t = td.getTransformation();
                td.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(s, s, s), t.getRightRotation()));
                holograms.put(name, td.getUniqueId());
            }
        }
        saveConfig();
    }

    public String color(String text) {
        Matcher m = hexPattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, ChatColor.of("#" + m.group(1)).toString());
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    private void sendHelp(Player p) {
        p.sendMessage(color("&6&lSolarHolograms v1.1 &7by &esolarcode"));
        p.sendMessage(color("&a/sh panel &7- Otwiera panel GUI"));
        p.sendMessage(color("&e/sh create <nazwa> <tekst> &7| &e/sh addline <nazwa> <tekst>"));
        p.sendMessage(color("&e/sh setline <nazwa> <nr> <tekst> &7| &e/sh removeline <nazwa> <nr>"));
        p.sendMessage(color("&e/sh scale <nazwa> <skala> &7| &e/sh billboard <nazwa> <tryb>"));
        p.sendMessage(color("&e/sh movehere <nazwa> &7| &e/sh tp <nazwa> &7| &e/sh delete <nazwa>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length == 1) return List.of("panel", "create", "addline", "setline", "removeline", "scale", "billboard", "movehere", "tp", "list", "delete").stream().filter(x -> x.startsWith(args[0].toLowerCase())).toList();
        if (args.length == 2 && !List.of("panel", "list", "create").contains(args[0].toLowerCase())) return holograms.keySet().stream().filter(x -> x.startsWith(args[1].toLowerCase())).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("billboard")) return List.of("center", "fixed", "vertical", "horizontal").stream().filter(x -> x.startsWith(args[2].toLowerCase())).toList();
        return Collections.emptyList();
    }
}
