package pl.solarcode.solarholograms;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class HoloGui implements Listener {

    private final SolarHolograms plugin;
    private final Map<UUID, String> chatSession = new HashMap<>();
    private final String MAIN_TITLE;
    private final String EDIT_PREFIX;

    public HoloGui(SolarHolograms plugin) {
        this.plugin = plugin;
        this.MAIN_TITLE = plugin.color("&8» &6&lSolarHolograms &7Panel");
        this.EDIT_PREFIX = plugin.color("&8» &eEdycja: &f");
    }

    public void openMainPanel(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, MAIN_TITLE);
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 45; i < 54; i++) inv.setItem(i, pane);
        inv.setItem(49, item(Material.EMERALD_BLOCK, "&a&l+ Nowy hologram", List.of("&7Uzyj: &e/sh create <nazwa> <tekst>")));

        int slot = 0;
        for (String name : plugin.getHolograms().keySet()) {
            if (slot >= 45) break;
            List<String> lore = new ArrayList<>();
            lore.add("&7Skala: &b" + plugin.getConfig().getDouble("holograms." + name + ".scale", 1.0) + "x");
            for (String l : plugin.getConfig().getStringList("holograms." + name + ".lines")) {
                lore.add(" &f" + l);
            }
            lore.add("&aKliknij, aby edytowac!");
            inv.setItem(slot++, item(Material.NAME_TAG, "&6&l" + name, lore));
        }
        player.openInventory(inv);
    }

    public void openEditPanel(Player player, String name) {
        if (!plugin.getHolograms().containsKey(name)) {
            openMainPanel(player);
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 36, EDIT_PREFIX + name);
        ItemStack bg = item(Material.BLACK_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 36; i++) inv.setItem(i, bg);

        float scale = (float) plugin.getConfig().getDouble("holograms." + name + ".scale", 1.0);
        String bb = plugin.getConfig().getString("holograms." + name + ".billboard", "CENTER");
        boolean shadow = plugin.getConfig().getBoolean("holograms." + name + ".shadow", true);
        boolean trans = plugin.getConfig().getBoolean("holograms." + name + ".transparent", false);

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
                p.sendMessage(plugin.color("&eWpisz: &a/sh create <nazwa> <tekst>"));
            } else if (it.getType() == Material.NAME_TAG) {
                openEditPanel(p, ChatColor.stripColor(it.getItemMeta().getDisplayName()));
            }
        } else if (title.startsWith(EDIT_PREFIX)) {
            e.setCancelled(true);
            String name = ChatColor.stripColor(title.substring(EDIT_PREFIX.length()));
            ItemStack it = e.getCurrentItem();
            if (it == null || !it.hasItemMeta()) return;

            switch (it.getType()) {
                case ENDER_PEARL -> {
                    plugin.moveHere(name, p.getLocation().add(0, 1.5, 0));
                    openEditPanel(p, name);
                }
                case COMPASS -> {
                    Entity en = Bukkit.getEntity(plugin.getHolograms().get(name));
                    if (en != null) {
                        p.closeInventory();
                        p.teleport(en.getLocation());
                    }
                }
                case WRITABLE_BOOK -> {
                    p.closeInventory();
                    chatSession.put(p.getUniqueId(), name);
                    p.sendMessage(plugin.color("&eWpisz nowa linijke na czacie (lub &canuluj&e):"));
                }
                case SLIME_BALL -> {
                    float cur = (float) plugin.getConfig().getDouble("holograms." + name + ".scale", 1.0);
                    float next = Math.round((e.isLeftClick() ? Math.min(10f, cur + 0.25f) : Math.max(0.25f, cur - 0.25f)) * 100f) / 100f;
                    plugin.setScale(name, next);
                    openEditPanel(p, name);
                }
                case ARMOR_STAND -> {
                    Display.Billboard next = switch (plugin.getConfig().getString("holograms." + name + ".billboard", "CENTER")) {
                        case "CENTER" -> Display.Billboard.VERTICAL;
                        case "VERTICAL" -> Display.Billboard.HORIZONTAL;
                        case "HORIZONTAL" -> Display.Billboard.FIXED;
                        default -> Display.Billboard.CENTER;
                    };
                    plugin.setBillboard(name, next);
                    openEditPanel(p, name);
                }
                case INK_SAC -> {
                    boolean sh = !plugin.getConfig().getBoolean("holograms." + name + ".shadow", true);
                    plugin.getConfig().set("holograms." + name + ".shadow", sh);
                    plugin.saveConfig();
                    if (Bukkit.getEntity(plugin.getHolograms().get(name)) instanceof TextDisplay td) td.setShadowed(sh);
                    openEditPanel(p, name);
                }
                case GLASS -> {
                    boolean tr = !plugin.getConfig().getBoolean("holograms." + name + ".transparent", false);
                    plugin.getConfig().set("holograms." + name + ".transparent", tr);
                    plugin.saveConfig();
                    if (Bukkit.getEntity(plugin.getHolograms().get(name)) instanceof TextDisplay td) {
                        td.setBackgroundColor(tr ? Color.fromARGB(0, 0, 0, 0) : null);
                    }
                    openEditPanel(p, name);
                }
                case ARROW -> openMainPanel(p);
                case BARRIER -> {
                    plugin.deleteHolo(name);
                    openMainPanel(p);
                }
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
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!msg.equalsIgnoreCase("anuluj") && plugin.getHolograms().containsKey(name)) {
                List<String> lines = new ArrayList<>(plugin.getConfig().getStringList("holograms." + name + ".lines"));
                lines.add(msg);
                plugin.updateText(name, lines);
            }
            openEditPanel(p, name);
        });
    }

    private ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(plugin.color(name));
            if (lore != null) meta.setLore(lore.stream().map(plugin::color).toList());
            it.setItemMeta(meta);
        }
        return it;
    }
}
