package id.westoria.legend;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class LegendWeapons extends JavaPlugin implements Listener {

    private final Map<String, LegendaryWeapon> weapons = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Map<String, Long>> lastTrigger = new HashMap<>();
    private boolean damageGuard = false;
    private NamespacedKey idKey;

    public NamespacedKey getIdKey() {
        return idKey;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        idKey = new NamespacedKey(this, "legend_id");
        register(new StormBlade(this));
        getServer().getPluginManager().registerEvents(this, this);
    }

    private void register(LegendaryWeapon w) {
        weapons.put(w.getId(), w);
    }

    public LegendaryWeapon getWeapon(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return id == null ? null : weapons.get(id);
    }

    /** Damage dari skill; tidak memicu basic attack lagi (anti-loop). */
    public void damage(LivingEntity target, double amount, Player source) {
        boolean prev = damageGuard;
        damageGuard = true;
        try {
            target.damage(amount, source);
        } finally {
            damageGuard = prev;
        }
    }

    private void actionBar(Player p, String text) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(text));
    }

    private void cast(Player p, LegendaryWeapon w, int skill) {
        long now = System.currentTimeMillis();
        String key = w.getId() + ":" + skill;

        // Anti-dobel: satu klik kadang memicu dua event
        Map<String, Long> trig = lastTrigger.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        Long last = trig.get(key);
        if (last != null && now - last < 150) return;
        trig.put(key, now);

        Map<String, Long> cd = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        Long until = cd.get(key);
        if (until != null && until > now) {
            double sec = (until - now) / 1000.0;
            actionBar(p, ChatColor.RED + w.getSkillName(skill) + " cooldown " + String.format("%.1f", sec) + " detik");
            return;
        }

        cd.put(key, now + w.getCooldownMs(skill));
        w.castSkill(skill, p);
        actionBar(p, ChatColor.AQUA + "Skill " + skill + ": " + ChatColor.WHITE + w.getSkillName(skill));
    }

    // ------------------------------------------------------------------
    // Event
    // ------------------------------------------------------------------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        LegendaryWeapon w = getWeapon(p.getInventory().getItemInMainHand());
        if (w == null) return;

        Action a = e.getAction();
        if (a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK) {
            e.setCancelled(true);
            cast(p, w, 1);
        } else if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            e.setCancelled(true);
            cast(p, w, 2);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (damageGuard) return;
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        if (e.getCause() != DamageCause.ENTITY_ATTACK) return;
        LegendaryWeapon w = getWeapon(p.getInventory().getItemInMainHand());
        if (w == null) return;

        if (p.isSneaking()) {
            // Shift + Klik Kiri ke musuh = Skill 2
            e.setCancelled(true);
            cast(p, w, 2);
            return;
        }
        w.basicAttack(p, target, e);
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        LegendaryWeapon w = getWeapon(p.getInventory().getItemInMainHand());
        if (w == null) return;
        e.setCancelled(true);
        cast(p, w, 3);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cooldowns.remove(e.getPlayer().getUniqueId());
        lastTrigger.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------
    // Command: /legend give <pemain> <senjata> | /legend list
    // ------------------------------------------------------------------

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("legend.admin")) {
            s.sendMessage(ChatColor.RED + "Kamu tidak punya izin.");
            return true;
        }
        if (a.length >= 1 && a[0].equalsIgnoreCase("list")) {
            s.sendMessage(ChatColor.YELLOW + "Senjata legendaris: " + ChatColor.WHITE + String.join(", ", weapons.keySet()));
            return true;
        }
        if (a.length >= 3 && a[0].equalsIgnoreCase("give")) {
            Player target = Bukkit.getPlayerExact(a[1]);
            if (target == null) {
                s.sendMessage(ChatColor.RED + "Pemain tidak ditemukan / sedang offline.");
                return true;
            }
            LegendaryWeapon w = weapons.get(a[2].toLowerCase());
            if (w == null) {
                s.sendMessage(ChatColor.RED + "Senjata tidak ada. Cek: /legend list");
                return true;
            }
            Map<Integer, ItemStack> left = target.getInventory().addItem(w.createItem());
            for (ItemStack it : left.values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), it);
            }
            s.sendMessage(ChatColor.GREEN + "Memberikan " + w.getDisplayName() + ChatColor.GREEN + " ke " + target.getName());
            return true;
        }
        s.sendMessage(ChatColor.YELLOW + "Gunakan: /legend give <pemain> <senjata> | /legend list");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (!s.hasPermission("legend.admin")) return out;
        if (a.length == 1) {
            out.add("give");
            out.add("list");
        } else if (a.length == 2 && a[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (a.length == 3 && a[0].equalsIgnoreCase("give")) {
            out.addAll(weapons.keySet());
        }
        String last = a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
