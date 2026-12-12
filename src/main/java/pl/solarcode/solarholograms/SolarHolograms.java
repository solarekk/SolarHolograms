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
    private final Map<UUID, String> chatAddLineSession = new HashMap<>();
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private final String MAIN_GUI_TITLE = color("&8» &6&lSolarHolograms &7Panel");
    private final String EDIT_GUI_PREFIX = color("&8» &eEdycja: &f");

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (getCommand("solarholo") != null) {
            getCommand("solarholo").setExecutor(this);
            getCommand("solarholo").setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(this, this);
        loadHolograms();
        getLogger().info("SolarHolograms v1.1.0 (by solarcode) zostal wlaczony!");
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
            if (holograms.isEmpty()) {
                player.sendMessage(color("&cBrak utworzonych hologramow."));
                return true;
            }
            player.sendMessage(color("&6&lLista hologramow (" + holograms.size() + "):"));
            for (String key : holograms.keySet()) {
                player.sendMessage(color("&8- &e" + key + " &7(/sh panel)"));
            }
            return true;
        }

        if (args.length < 2) {
            sendHelp(player);
            return true;
        }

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
            case "setline" -> {
                if (args.length < 4) {
                    player.sendMessage(color("&cUzycie: /sh setline <nazwa> <nr_linii> <tekst>"));
                    return true;
                }
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                try {
                    int lineIdx = Integer.parseInt(args[2]) - 1;
                    List<String> lines = getConfig().getStringList("holograms." + name + ".lines");
                    if (lineIdx < 0 || lineIdx >= lines.size()) {
                        player.sendMessage(color("&cNieprawidlowy numer linii! Dostepne: 1-" + lines.size()));
                        return true;
                    }
                    String text = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                    lines.set(lineIdx, text);
                    updateHologramText(name, lines);
                    player.sendMessage(color("&aZaktualizowano linie #" + (lineIdx + 1) + " w &e" + name + "&a!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&cNumer linii musi byc liczba!"));
                }
            }
            case "removeline" -> {
                if (args.length < 3) {
                    player.sendMessage(color("&cUzycie: /sh removeline <nazwa> <nr_linii>"));
                    return true;
                }
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                try {
                    int lineIdx = Integer.parseInt(args[2]) - 1;
                    List<String> lines = getConfig().getStringList("holograms." + name + ".lines");
                    if (lines.size() <= 1) {
                        player.sendMessage(color("&cHologram musi miec przynajmniej 1 linie! Uzyj /sh delete."));
                        return true;
                    }
                    if (lineIdx < 0 || lineIdx >= lines.size()) {
                        player.sendMessage(color("&cNieprawidlowy numer linii! Dostepne: 1-" + lines.size()));
                        return true;
                    }
                    lines.remove(lineIdx);
                    updateHologramText(name, lines);
                    player.sendMessage(color("&aUsunieto linie #" + (lineIdx + 1) + " z &e" + name + "&a!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&cNumer linii musi byc liczba!"));
                }
            }
            case "scale" -> {
                if (args.length < 3) {
                    player.sendMessage(color("&cUzycie: /sh scale <nazwa> <skala np. 1.5>"));
                    return true;
                }
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                try {
                    float scale = Float.parseFloat(args[2]);
                    if (scale < 0.1f || scale > 10.0f) {
                        player.sendMessage(color("&cSkala musi byc pomiedzy 0.1 a 10.0!"));
                        return true;
                    }
                    setHologramScale(name, scale);
                    player.sendMessage(color("&aUstawiono skale hologramu &e" + name + " &ana &b" + scale + "&a!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(color("&cPodaj poprawna liczbe (np. 1.5)!"));
                }
            }
            case "billboard" -> {
                if (args.length < 3) {
                    player.sendMessage(color("&cUzycie: /sh billboard <nazwa> <center|fixed|vertical|horizontal>"));
                    return true;
                }
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                try {
                    Display.Billboard bb = Display.Billboard.valueOf(args[2].toUpperCase());
                    setHologramBillboard(name, bb);
                    player.sendMessage(color("&aUstawiono tryb obrotu na &e" + bb.name() + "&a!"));
                } catch (IllegalArgumentException e) {
                    player.sendMessage(color("&cDostepne tryby: center, fixed, vertical, horizontal"));
                }
            }
            case "movehere" -> {
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                moveHologramHere(name, player.getLocation().add(0, 1.5, 0));
                player.sendMessage(color("&aPrzeniesiono hologram &e" + name + "&a!"));
            }
            case "tp" -> {
                if (!holograms.containsKey(name)) {
                    player.sendMessage(color("&cNie znaleziono hologramu!"));
                    return true;
                }
                Entity entity = Bukkit.getEntity(holograms.get(name));
Używaj kodu z rozwagą.
if (entity != null) {
player.teleport(entity.getLocation());
player.sendMessage(color("&aPrzeteleportowano do hologramu &e" + name + "&a!"));
}
}
case "delete" -> {
if (!holograms.containsKey(name)) {
player.sendMessage(color("&cNie znaleziono hologramu!"));
return true;
}
deleteHologram(name);
player.sendMessage(color("&cUsunieto hologram &e" + name + "&c!"));
}
default -> sendHelp(player);
}
return true;
}
public void openMainPanel(Player player) {
Inventory inv = Bukkit.createInventory(null, 54, MAIN_GUI_TITLE);
ItemStack border = createGuiItem(Material.GRAY_STAINED_GLASS_PANE, " ", null);
for (int i = 45; i < 54; i++) inv.setItem(i, border);
inv.setItem(49, createGuiItem(Material.EMERALD_BLOCK, "&a&l+ Stworz nowy hologram", List.of(
"&7Kliknij, aby zobaczyc komende",
"&7tworzenia nowego hologramu."
)));
int slot = 0;
for (String name : holograms.keySet()) {
if (slot >= 45) break;
List lines = getConfig().getStringList("holograms." + name + ".lines");
double scale = getConfig().getDouble("holograms." + name + ".scale", 1.0);
String bb = getConfig().getString("holograms." + name + ".billboard", "CENTER");
List lore = new ArrayList<>();
lore.add("&8&m-----------------------");
lore.add("&7Skala: &b" + scale + "x &8| &7Obrot: &e" + bb);
lore.add("&7Podglad tekstu:");
for (String l : lines) {
lore.add(" &f" + l);
}
lore.add("&8&m-----------------------");
lore.add("&aKliknij, aby edytowac!");
inv.setItem(slot++, createGuiItem(Material.NAME_TAG, "&6&l" + name, lore));
}
player.openInventory(inv);
}
public void openEditPanel(Player player, String name) {
if (!holograms.containsKey(name)) {
openMainPanel(player);
return;
}
Inventory inv = Bukkit.createInventory(null, 36, EDIT_GUI_PREFIX + name);
ItemStack bg = createGuiItem(Material.BLACK_STAINED_GLASS_PANE, " ", null);
for (int i = 0; i < 36; i++) inv.setItem(i, bg);
float scale = (float) getConfig().getDouble("holograms." + name + ".scale", 1.0);
String bb = getConfig().getString("holograms." + name + ".billboard", "CENTER");
boolean shadow = getConfig().getBoolean("holograms." + name + ".shadow", true);
boolean transparent = getConfig().getBoolean("holograms." + name + ".transparent", false);
inv.setItem(10, createGuiItem(Material.ENDER_PEARL, "&b&lPrzenies tutaj", List.of(
"&7Teleportuje hologram &e" + name,
"&7w miejsce, w ktorym stoisz."
)));
inv.setItem(11, createGuiItem(Material.COMPASS, "&a&lTeleportuj do hologramu", List.of(
"&7Przenosi Cie bezposrednio",
"&7do lokalizacji hologramu."
)));
inv.setItem(12, createGuiItem(Material.WRITABLE_BOOK, "&e&lDodaj nowa linijke", List.of(
"&7Kliknij, a nastepnie wpisz",
"&7nowy tekst na czacie!"
)));
inv.setItem(13, createGuiItem(Material.SLIME_BALL, "&d&lZmien skale &7(Aktualna: &f" + scale + "x&7)", List.of(
"&aLewy klik: &7+0.25 (powieksz)",
"&cPrawy klik: &7-0.25 (pomniejsz)"
)));
inv.setItem(14, createGuiItem(Material.ARMOR_STAND, "&6&lTryb obrotu &7(&f" + bb + "&7)", List.of(
"&7Kliknij, aby przelaczyc tryb:",
"&eCENTER -> VERTICAL -> HORIZONTAL -> FIXED"
)));
inv.setItem(15, createGuiItem(Material.INK_SAC, "&f&lCien tekstu: " + (shadow ? "&aTAK" : "&cNIE"), List.of(
"&7Kliknij, aby wlaczyc/wylaczyc cien."
)));
inv.setItem(16, createGuiItem(Material.GLASS, "&f&lPrzezroczyste tlo: " + (transparent ? "&aTAK" : "&cNIE"), List.of(
"&7Kliknij, aby usunac lub przywrocic",
"&7ciemne tlo za tekstem."
)));
inv.setItem(27, createGuiItem(Material.ARROW, "&c« Powrot do listy", null));
inv.setItem(35, createGuiItem(Material.BARRIER, "&4&lUSUN HOLOGRAM", List.of(
"&cKliknij, aby trwale usunac",
"&cten hologram!"
)));
player.openInventory(inv);
}
@EventHandler
public void onInventoryClick(InventoryClickEvent event) {
if (!(event.getWhoClicked() instanceof Player player)) return;
String title = event.getView().getTitle();
if (title.equals(MAIN_GUI_TITLE)) {
event.setCancelled(true);
ItemStack clicked = event.getCurrentItem();
if (clicked == null || !clicked.hasItemMeta()) return;
if (clicked.getType() == Material.EMERALD_BLOCK) {
player.closeInventory();
player.sendMessage(color("&eWpisz na czacie: &a/sh create  "));
return;
}
if (clicked.getType() == Material.NAME_TAG) {
String holoName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
openEditPanel(player, holoName);
}
} else if (title.startsWith(EDIT_GUI_PREFIX)) {
event.setCancelled(true);
String holoName = ChatColor.stripColor(title.substring(EDIT_GUI_PREFIX.length()));
ItemStack clicked = event.getCurrentItem();
if (clicked == null || !clicked.hasItemMeta()) return;
switch (clicked.getType()) {
case ENDER_PEARL -> {
moveHologramHere(holoName, player.getLocation().add(0, 1.5, 0));
player.sendMessage(color("&aPrzeniesiono hologram &e" + holoName + "&a!"));
openEditPanel(player, holoName);
}
case COMPASS -> {
Entity entity = Bukkit.getEntity(holograms.get(holoName));
if (entity != null) {
player.closeInventory();
player.teleport(entity.getLocation());
player.sendMessage(color("&aPrzeteleportowano do &e" + holoName + "&a!"));
}
}
case WRITABLE_BOOK -> {
player.closeInventory();
chatAddLineSession.put(player.getUniqueId(), holoName);
player.sendMessage(color("&eWpisz na czacie tresc nowej linijki dla &6" + holoName + " &7(lub wpisz &canuluj&7):"));
}
case SLIME_BALL -> {
float current = (float) getConfig().getDouble("holograms." + holoName + ".scale", 1.0);
float next = event.isLeftClick() ? Math.min(10.0f, current + 0.25f) : Math.max(0.25f, current - 0.25f);
next = Math.round(next * 100.0f) / 100.0f;
setHologramScale(holoName, next);
openEditPanel(player, holoName);
}
case ARMOR_STAND -> {
String current = getConfig().getString("holograms." + holoName + ".billboard", "CENTER");
Display.Billboard next = switch (current) {
case "CENTER" -> Display.Billboard.VERTICAL;
case "VERTICAL" -> Display.Billboard.HORIZONTAL;
case "HORIZONTAL" -> Display.Billboard.FIXED;
default -> Display.Billboard.CENTER;
};
setHologramBillboard(holoName, next);
openEditPanel(player, holoName);
}
case INK_SAC -> {
boolean shadow = !getConfig().getBoolean("holograms." + holoName + ".shadow", true);
getConfig().set("holograms." + holoName + ".shadow", shadow);
saveConfig();
Entity entity = Bukkit.getEntity(holograms.get(holoName));
if (entity instanceof TextDisplay td) td.setShadowed(shadow);
openEditPanel(player, holoName);
}
case GLASS -> {
boolean transparent = !getConfig().getBoolean("holograms." + holoName + ".transparent", false);
getConfig().set("holograms." + holoName + ".transparent", transparent);
saveConfig();
Entity entity = Bukkit.getEntity(holograms.get(holoName));
if (entity instanceof TextDisplay td) {
td.setBackgroundColor(transparent ? Color.fromARGB(0, 0, 0, 0) : null);
}
openEditPanel(player, holoName);
}
case ARROW -> openMainPanel(player);
case BARRIER -> {
deleteHologram(holoName);
player.sendMessage(color("&cUsunieto hologram &e" + holoName + "&c!"));
openMainPanel(player);
}
}
}
}
@EventHandler
public void onChatAddLine(AsyncPlayerChatEvent event) {
Player player = event.getPlayer();
if (!chatAddLineSession.containsKey(player.getUniqueId())) return;
event.setCancelled(true);
String holoName = chatAddLineSession.remove(player.getUniqueId());
String msg = event.getMessage();
Bukkit.getScheduler().runTask(this, () -> {
if (msg.equalsIgnoreCase("anuluj")) {
player.sendMessage(color("&cAnulowano dodawanie linijki."));
openEditPanel(player, holoName);
return;
}
if (holograms.containsKey(holoName)) {
List lines = getConfig().getStringList("holograms." + holoName + ".lines");
lines.add(msg);
updateHologramText(holoName, lines);
player.sendMessage(color("&aDodano nowa linijke do &e" + holoName + "&a!"));
openEditPanel(player, holoName);
}
});
}
private void createHologram(String name, Location loc, List lines) {
TextDisplay display = (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
display.setBillboard(Display.Billboard.CENTER);
display.setShadowed(true);
display.setText(formatLines(lines));
holograms.put(name, display.getUniqueId());
getConfig().set("holograms." + name + ".uuid", display.getUniqueId().toString());
getConfig().set("holograms." + name + ".location", loc);
getConfig().set("holograms." + name + ".lines", lines);
getConfig().set("holograms." + name + ".scale", 1.0);
getConfig().set("holograms." + name + ".billboard", "CENTER");
getConfig().set("holograms." + name + ".shadow", true);
getConfig().set("holograms." + name + ".transparent", false);
saveConfig();
}
private void updateHologramText(String name, List lines) {
Entity entity = Bukkit.getEntity(holograms.get(name));
if (entity instanceof TextDisplay display) {
display.setText(formatLines(lines));
}
getConfig().set("holograms." + name + ".lines", lines);
saveConfig();
}
private void setHologramScale(String name, float scale) {
Entity entity = Bukkit.getEntity(holograms.get(name));
if (entity instanceof TextDisplay display) {
Transformation t = display.getTransformation();
display.setTransformation(new Transformation(
t.getTranslation(),
t.getLeftRotation(),
new Vector3f(scale, scale, scale),
t.getRightRotation()
));
}
getConfig().set("holograms." + name + ".scale", (double) scale);
saveConfig();
}
private void setHologramBillboard(String name, Display.Billboard billboard) {
Entity entity = Bukkit.getEntity(holograms.get(name));
if (entity instanceof TextDisplay display) {
display.setBillboard(billboard);
}
getConfig().set("holograms." + name + ".billboard", billboard.name());
saveConfig();
}
private void moveHologramHere(String name, Location loc) {
Entity entity = Bukkit.getEntity(holograms.get(name));
if (entity != null) {
entity.teleport(loc);
getConfig().set("holograms." + name + ".location", loc);
saveConfig();
}
}
private void deleteHologram(String name) {
Entity entity = Bukkit.getEntity(holograms.get(name));
if (entity != null) entity.remove();
holograms.remove(name);
getConfig().set("holograms." + name, null);
saveConfig();
}
private void loadHolograms() {
ConfigurationSection section = getConfig().getConfigurationSection("holograms");
if (section == null) return;
for (String name : section.getKeys(false)) {
String uuidStr = section.getString(name + ".uuid");
Location loc = section.getLocation(name + ".location");
List lines = section.getStringList(name + ".lines");
float scale = (float) section.getDouble(name + ".scale", 1.0);
String bbStr = section.getString(name + ".billboard", "CENTER");
boolean shadow = section.getBoolean(name + ".shadow", true);
boolean transparent = section.getBoolean(name + ".transparent", false);
if (uuidStr != null && loc != null) {
UUID uuid = UUID.fromString(uuidStr);
Entity entity = Bukkit.getEntity(uuid);
TextDisplay display;
if (entity instanceof TextDisplay existing) {
display = existing;
} else {
display = (TextDisplay) loc.getWorld().spawnEntity(loc, EntityType.TEXT_DISPLAY);
getConfig().set("holograms." + name + ".uuid", display.getUniqueId().toString());
}
display.setText(formatLines(lines));
display.setBillboard(Display.Billboard.valueOf(bbStr));
display.setShadowed(shadow);
display.setBackgroundColor(transparent ? Color.fromARGB(0, 0, 0, 0) : null);
Transformation t = display.getTransformation();
display.setTransformation(new Transformation(
t.getTranslation(),
t.getLeftRotation(),
new Vector3f(scale, scale, scale),
t.getRightRotation()
));
holograms.put(name, display.getUniqueId());
}
}
saveConfig();
}
private ItemStack createGuiItem(Material mat, String name, List lore) {
ItemStack item = new ItemStack(mat);
ItemMeta meta = item.getItemMeta();
if (meta != null) {
meta.setDisplayName(color(name));
if (lore != null) {
List coloredLore = new ArrayList<>();
for (String l : lore) coloredLore.add(color(l));
meta.setLore(coloredLore);
}
item.setItemMeta(meta);
}
return item;
}
private String formatLines(List lines) {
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
player.sendMessage(color("&6&lSolarHolograms v1.1 &7by &esolarcode &7- Komendy:"));
player.sendMessage(color("&a/sh panel &7- Otwiera interaktywny panel GUI"));
player.sendMessage(color("&e/sh create   &7- Tworzy hologram"));
player.sendMessage(color("&e/sh addline   &7- Dodaje linie"));
player.sendMessage(color("&e/sh setline    &7- Edytuje linie"));
player.sendMessage(color("&e/sh removeline   &7- Usuwa linie"));
player.sendMessage(color("&e/sh scale   &7- Zmienia rozmiar (np. 1.5)"));
player.sendMessage(color("&e/sh billboard   &7- Zmienia sposob obrotu"));
player.sendMessage(color("&e/sh movehere  &7- Przenosi hologram do Ciebie"));
player.sendMessage(color("&e/sh tp  &7- Teleportuje do hologramu"));
player.sendMessage(color("&e/sh list &7- Lista hologramow"));
player.sendMessage(color("&e/sh delete  &7- Usuwa hologram"));
}
@Override
public List onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
if (args.length == 1) {
return List.of("panel", "create", "addline", "setline", "removeline", "scale", "billboard", "movehere", "tp", "list", "delete")
.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
}
if (args.length == 2 && !args[0].equalsIgnoreCase("panel") && !args[0].equalsIgnoreCase("list") && !args[0].equalsIgnoreCase("create")) {
return holograms.keySet().stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
}
if (args.length == 3 && args[0].equalsIgnoreCase("billboard")) {
return List.of("center", "fixed", "vertical", "horizontal")
.stream().filter(s -> s.startsWith(args[2].toLowerCase())).toList();
}
return Collections.emptyList();
}
}
