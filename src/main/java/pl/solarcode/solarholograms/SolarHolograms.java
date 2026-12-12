package pl.solarcode.solarholograms;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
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
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SolarHolograms extends JavaPlugin implements CommandExecutor, TabCompleter, Listener {

    private final Map<String, UUID> holograms = new HashMap<>();
    private final Map<UUID, String> chatSession = new HashMap<>();
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private final String MAIN_TITLE = color("&8» &6&lSolarHolograms &7Panel");
    private final String EDIT_PREFIX = color("&8» &eEdycja: &f");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getCommand("solarholo") != null) {
            getCommand("solarholo").setExecutor(this);
            getCommand("solarholo").setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(this, this);
        loadHolograms();
        getLogger().info("SolarHolograms v1.1.0 (by solarcode) wlaczony!");
    }

    @Override
    public void onDisable() {
        saveConfig();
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
            openMainPanel(player);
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
                    player.sendMessage(color("&cUzycie: /sh create <nazwa> <tekst> (lub nazwa zajeta)"));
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

    public void openMainPanel(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, MAIN_TITLE);
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 45; i < 54; i++) inv.setItem(i, pane);
        inv.setItem(49, item(Material.EMERALD_BLOCK, "&a&l+ Nowy hologram", List.of("&7Uzyj: &e/sh create <nazwa> <tekst>")));
        int slot = 0;
        for (String name : holograms.keySet()) {
            if (slot >= 45) break;
            List<String> lore = new ArrayList<>();
            lore.add("&7Skala: &b" + getConfig().getDouble("holograms." + name + ".scale", 1.0) + "x");
            for (String l : getConfig().getStringList("holograms." + name + ".lines")) lore.add(" &f" + l);
            lore.add("&aKliknij, aby edytowac!");
            inv.setItem(slot++, item(Material.NAME_TAG, "&6&l" + name, lore));
        }
        player.openInventory(inv);
    }

    public void openEditPanel(Player player, String name) {
        if (!holograms.containsKey(name)) {
            openMainPanel(player);
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 36, EDIT_PREFIX + name);
        ItemStack bg = item(Material.BLACK_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 36; i++) inv.setItem(i, bg);
        float scale = (float) getConfig().getDouble("holograms." + name + ".scale", 1.0);
        String bb = getConfig().getString("holograms." + name + ".billboard", "CENTER");
        boolean shadow = getConfig().getBoolean("holograms." + name + ".shadow", true);
        boolean trans = getConfig().getBoolean("holograms." + name + ".transparent", false);

        inv.setItem(10, item(Material.ENDER_PEARL, "&b&lPrzenies tutaj", List.of("&7Teleportuje hologram do Ciebie")));
        inv.setItem(11, item(Material.COMPASS, "&a&lTeleportuj do hologramu", List.of("&7Przenosi Cie do hologramu")));
        inv.setItem(12, item(Material.WRITABLE_BOOK, "&e&lDodaj linijke", List.of("&7Kliknij i wpisz tekst na czacie")));
        inv.setItem(13, item(Material.SLIME_BALL, "&d&lSkala: &f" + scale + "x", List.of("&aLPM: +0.25", "&cPPM: -0.25")));
        inv.setItem(14, item(Material.ARMOR_STAND, "&6&lObrot: &f" + bb, List.of("&7Kliknij, aby zmienic tryb")));
        inv.setItem(15, item(Material.INK_SAC, "&f&lCien: " + (shadow ? "&aTAK" : "&cNIE"), List.of("&7Przelacz cien tekstu")));
        inv.setItem(16, item(Material.GLASS, "&f&lPrzezroczyste tlo: " + (trans ? "&aTAK" : "&cNIE"), List.of("&7Przelacz ciemne tlo")));
        inv.setItem(27, item(Material.ARROW, "&c« Powrot", null));
        inv.setItem(35, item(Material.BARRIER, "&4&lUSUN HOLOGRAM", List.of("&cTrwale usuwa hologram")));
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = e.getView().getTitle();
        if (title.equals(MAIN_TITLE)) {
            e.setCancelled(true);
            ItemStack it = e.getCurrentItem();
            if (it == null || !it.hasItemMeta()) return;
            if (it.getType() == Material.EMERALD_BLOCK) {
                p.closeInventory();
                p.sendMessage(color("&eWpisz: &a/sh create <nazwa> <tekst>"));
            } else if (it.getType() == Material.NAME_TAG) {
                openEditPanel(p, ChatColor.stripColor(it.getItemMeta().getDisplayName()));
            }
        } else if (title.startsWith(EDIT_PREFIX)) {
            e.setCancelled(true);
            String name = ChatColor.stripColor(title.substring(EDIT_PREFIX.length()));
            ItemStack it = e.getCurrentItem();
Używaj kodu z rozwagą.
if (it == null || !it.hasItemMeta()) return;
switch (it.getType()) {
case ENDER_PEARL -> { moveHere(name, p.getLocation().add(0, 1.5, 0)); openEditPanel(p, name); }
case COMPASS -> { Entity en = Bukkit.getEntity(holograms.get(name)); if (en != null) { p.closeInventory(); p.teleport(en.getLocation()); } }
case WRITABLE_BOOK -> { p.closeInventory(); chatSession.put(p.getUniqueId(), name); p.sendMessage(color("&eWpisz nowa linijke na czacie (lub &canuluj&e):")); }
case SLIME_BALL -> {
float cur = (float) getConfig().getDouble("holograms." + name + ".scale", 1.0);
float next = Math.round((e.isLeftClick() ? Math.min(10f, cur + 0.25f) : Math.max(0.25f, cur - 0.25f)) * 100f) / 100f;
setScale(name, next);
openEditPanel(p, name);
}
case ARMOR_STAND -> {
Display.Billboard next = switch (getConfig().getString("holograms." + name + ".billboard", "CENTER")) {
case "CENTER" -> Display.Billboard.VERTICAL;
case "VERTICAL" -> Display.Billboard.HORIZONTAL;
case "HORIZONTAL" -> Display.Billboard.FIXED;
default -> Display.Billboard.CENTER;
};
setBillboard(name, next);
openEditPanel(p, name);
}
case INK_SAC -> {
boolean sh = !getConfig().getBoolean("holograms." + name + ".shadow", true);
getConfig().set("holograms." + name + ".shadow", sh);
saveConfig();
if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setShadowed(sh);
openEditPanel(p, name);
}
case GLASS -> {
boolean tr = !getConfig().getBoolean("holograms." + name + ".transparent", false);
getConfig().set("holograms." + name + ".transparent", tr);
saveConfig();
if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setBackgroundColor(tr ? Color.fromARGB(0, 0, 0, 0) : null);
openEditPanel(p, name);
}
case ARROW -> openMainPanel(p);
case BARRIER -> { deleteHolo(name); openMainPanel(p); }
default -> {}
}
}
}
@EventHandler
public void onChat(AsyncPlayerChatEvent e) {
Player p = e.getPlayer();
if (!chatSession.containsKey(p.getUniqueId())) return;
e.setCancelled(true);
String name = chatSession.remove(p.getUniqueId());
String msg = e.getMessage();
Bukkit.getScheduler().runTask(this, () -> {
if (!msg.equalsIgnoreCase("anuluj") && holograms.containsKey(name)) {
List lines = new ArrayList<>(getConfig().getStringList("holograms." + name + ".lines"));
lines.add(msg);
updateText(name, lines);
}
openEditPanel(p, name);
});
}
private void createHologram(String name, Location loc, List lines) {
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
private void updateText(String name, List lines) {
if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setText(color(String.join("\n", lines)));
getConfig().set("holograms." + name + ".lines", lines);
saveConfig();
}
private void setScale(String name, float s) {
if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) {
Transformation t = td.getTransformation();
td.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(s, s, s), t.getRightRotation()));
}
getConfig().set("holograms." + name + ".scale", (double) s);
saveConfig();
}
private void setBillboard(String name, Display.Billboard bb) {
if (Bukkit.getEntity(holograms.get(name)) instanceof TextDisplay td) td.setBillboard(bb);
getConfig().set("holograms." + name + ".billboard", bb.name());
saveConfig();
}
private void moveHere(String name, Location loc) {
Entity e = Bukkit.getEntity(holograms.get(name));
if (e != null) { e.teleport(loc); getConfig().set("holograms." + name + ".location", loc); saveConfig(); }
}
private void deleteHolo(String name) {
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
List lines = sec.getStringList(name + ".lines");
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
private ItemStack item(Material mat, String name, List lore) {
ItemStack it = new ItemStack(mat);
ItemMeta meta = it.getItemMeta();
if (meta != null) {
meta.setDisplayName(color(name));
if (lore != null) meta.setLore(lore.stream().map(this::color).toList());
it.setItemMeta(meta);
}
return it;
}
private String color(String text) {
Matcher m = hexPattern.matcher(text);
StringBuilder sb = new StringBuilder();
while (m.find()) m.appendReplacement(sb, ChatColor.of("#" + m.group(1)).toString());
m.appendTail(sb);
return ChatColor.translateAlternateColorCodes('&', sb.toString());
}
private void sendHelp(Player p) {
p.sendMessage(color("&6&lSolarHolograms v1.1 &7by &esolarcode"));
p.sendMessage(color("&a/sh panel &7- Otwiera panel GUI"));
p.sendMessage(color("&e/sh create   &7| &e/sh addline  "));
p.sendMessage(color("&e/sh setline    &7| &e/sh removeline  "));
p.sendMessage(color("&e/sh scale   &7| &e/sh billboard  "));
p.sendMessage(color("&e/sh movehere  &7| &e/sh tp  &7| &e/sh delete "));
}
@Override
public List onTabComplete(CommandSender s, Command c, String a, String[] args) {
if (args.length == 1) return List.of("panel", "create", "addline", "setline", "removeline", "scale", "billboard", "movehere", "tp", "list", "delete").stream().filter(x -> x.startsWith(args[0].toLowerCase())).toList();
if (args.length == 2 && !List.of("panel", "list", "create").contains(args[0].toLowerCase())) return holograms.keySet().stream().filter(x -> x.startsWith(args[1].toLowerCase())).toList();
if (args.length == 3 && args[0].equalsIgnoreCase("billboard")) return List.of("center", "fixed", "vertical", "horizontal").stream().filter(x -> x.startsWith(args[2].toLowerCase())).toList();
return Collections.emptyList();
}
}
