package id.westoria.legend;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Pedang Badai: senjata legendaris bertema petir. */
public class StormBlade extends LegendaryWeapon {

    public StormBlade(LegendWeapons plugin) {
        super(plugin);
    }

    @Override
    public String getId() {
        return "storm_blade";
    }

    @Override
    public String getDisplayName() {
        return ChatColor.AQUA + "" + ChatColor.BOLD + "Pedang Badai";
    }

    @Override
    public String getSkillName(int skill) {
        return switch (skill) {
            case 1 -> "Lightning Dash";
            case 2 -> "Thunder Strike";
            case 3 -> "Tempest Pulse";
            default -> "?";
        };
    }

    @Override
    public long getCooldownMs(int skill) {
        double sec = switch (skill) {
            case 1 -> cfg("skill1.cooldown", 8);
            case 2 -> cfg("skill2.cooldown", 12);
            case 3 -> cfg("skill3.cooldown", 25);
            default -> 10;
        };
        return (long) (sec * 1000);
    }

    private double cfg(String path, double def) {
        return plugin.getConfig().getDouble("weapons.storm_blade." + path, def);
    }

    @Override
    public ItemStack createItem() {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(getDisplayName());
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GOLD + "Senjata Legendaris");
        lore.add("");
        lore.add(ChatColor.YELLOW + "Serangan Biasa " + ChatColor.GRAY + "- sambaran listrik, kadang petir merambat");
        lore.add(ChatColor.AQUA + "Skill 1 " + ChatColor.GRAY + "(Shift + Klik Kanan) " + ChatColor.WHITE + "Lightning Dash");
        lore.add(ChatColor.AQUA + "Skill 2 " + ChatColor.GRAY + "(Shift + Klik Kiri) " + ChatColor.WHITE + "Thunder Strike");
        lore.add(ChatColor.AQUA + "Skill 3 " + ChatColor.GRAY + "(Shift + F) " + ChatColor.WHITE + "Tempest Pulse");
        meta.setLore(lore);
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(plugin.getIdKey(), PersistentDataType.STRING, getId());
        item.setItemMeta(meta);
        return item;
    }

    // ------------------------------------------------------------------
    // Basic attack: sambaran listrik + kadang petir yang merambat
    // ------------------------------------------------------------------
    @Override
    public void basicAttack(Player p, LivingEntity target, EntityDamageByEntityEvent e) {
        e.setDamage(e.getDamage() + cfg("basic.extra-damage", 3.0));

        World w = target.getWorld();
        Location mid = target.getLocation().add(0, target.getHeight() / 2, 0);
        w.spawnParticle(Particle.ELECTRIC_SPARK, mid, 25, 0.4, 0.5, 0.4, 0.15);
        w.playSound(mid, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4f, 1.8f);

        if (ThreadLocalRandom.current().nextDouble() < cfg("basic.lightning-chance", 0.25)) {
            w.strikeLightningEffect(target.getLocation());
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    (int) (cfg("basic.slow-seconds", 2) * 20), 1));

            double radius = cfg("basic.chain-radius", 4.0);
            double chain = cfg("basic.chain-damage", 4.0);
            int count = 0;
            for (Entity en : target.getNearbyEntities(radius, radius, radius)) {
                if (count >= 2) break;
                if (!(en instanceof LivingEntity le) || le.equals(p) || le instanceof ArmorStand) continue;
                line(mid, le.getLocation().add(0, le.getHeight() / 2, 0));
                plugin.damage(le, chain, p);
                count++;
            }
        }
    }

    @Override
    public void castSkill(int skill, Player p) {
        switch (skill) {
            case 1 -> lightningDash(p);
            case 2 -> thunderStrike(p);
            case 3 -> tempestPulse(p);
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Skill 1 (Shift + Klik Kanan): meluncur ke depan, menyetrum yang dilewati
    // ------------------------------------------------------------------
    private void lightningDash(Player p) {
        World w = p.getWorld();
        Location start = p.getLocation();
        Vector dir = start.getDirection();
        dir.setY(Math.max(-0.15, Math.min(0.25, dir.getY()))).normalize();

        double dist = cfg("skill1.distance", 8.0);
        double dmg = cfg("skill1.damage", 6.0);
        Set<UUID> hit = new HashSet<>();

        for (double i = 1; i <= dist; i += 1) {
            Location pt = start.clone().add(dir.clone().multiply(i)).add(0, 1, 0);
            w.spawnParticle(Particle.ELECTRIC_SPARK, pt, 12, 0.3, 0.3, 0.3, 0.05);
            w.spawnParticle(Particle.CLOUD, pt, 2, 0.2, 0.2, 0.2, 0.01);
            for (Entity en : w.getNearbyEntities(pt, 1.3, 1.3, 1.3)) {
                if (en instanceof LivingEntity le && !le.equals(p) && !(le instanceof ArmorStand)
                        && hit.add(le.getUniqueId())) {
                    plugin.damage(le, dmg, p);
                    le.setVelocity(dir.clone().multiply(0.8).setY(0.3));
                    w.spawnParticle(Particle.ELECTRIC_SPARK, le.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.2);
                }
            }
        }

        w.playSound(start, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
        p.setFallDistance(0);
        p.setVelocity(dir.clone().multiply(cfg("skill1.power", 2.0)));
    }

    // ------------------------------------------------------------------
    // Skill 2 (Shift + Klik Kiri): petir menyambar titik yang dibidik
    // ------------------------------------------------------------------
    private void thunderStrike(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        double range = cfg("skill2.range", 25);

        RayTraceResult r = w.rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.5,
                en -> en instanceof LivingEntity && !en.equals(p) && !(en instanceof ArmorStand));

        final Location target;
        if (r == null) {
            target = eye.clone().add(eye.getDirection().multiply(range));
        } else {
            target = r.getHitPosition().toLocation(w);
        }

        final double radius = cfg("skill2.radius", 3.5);
        final double dmg = cfg("skill2.damage", 10.0);

        // Lingkaran peringatan, lalu petir menyambar setelah 0,6 detik
        ring(target, radius, Particle.ELECTRIC_SPARK, 30);
        w.playSound(target, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.5f);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            w.strikeLightningEffect(target);
            w.spawnParticle(Particle.ELECTRIC_SPARK, target, 80, radius / 2, 1.0, radius / 2, 0.3);
            w.spawnParticle(Particle.CLOUD, target, 20, radius / 2, 0.3, radius / 2, 0.05);
            for (Entity en : w.getNearbyEntities(target, radius, radius, radius)) {
                if (en instanceof LivingEntity le && !le.equals(p) && !(le instanceof ArmorStand)) {
                    plugin.damage(le, dmg, p);
                    le.setFireTicks(60);
                }
            }
        }, 12L);
    }

    // ------------------------------------------------------------------
    // Skill 3 (Shift + F): gelombang badai di sekitar pemain
    // ------------------------------------------------------------------
    private void tempestPulse(Player p) {
        World w = p.getWorld();
        Location center = p.getLocation();
        double radius = cfg("skill3.radius", 7.0);
        double dmg = cfg("skill3.damage", 7.0);

        w.strikeLightningEffect(center);
        w.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 1.0f);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1));

        for (Entity en : p.getNearbyEntities(radius, radius, radius)) {
            if (!(en instanceof LivingEntity le) || le instanceof ArmorStand) continue;
            if (le.getLocation().distanceSquared(center) > radius * radius) continue;
            plugin.damage(le, dmg, p);
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));

            Vector v = le.getLocation().toVector().subtract(center.toVector());
            v.setY(0);
            if (v.lengthSquared() > 0.0001) {
                v.normalize();
            }
            v.multiply(1.4).setY(0.5);
            le.setVelocity(v);
        }

        // Cincin listrik yang melebar
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick++;
                double r = radius * tick / 10.0;
                ring(center.clone().add(0, 0.2, 0), r, Particle.ELECTRIC_SPARK, 40);
                if (tick >= 10) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------
    // Helper efek visual
    // ------------------------------------------------------------------
    private void ring(Location center, double radius, Particle particle, int points) {
        World w = center.getWorld();
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius);
            w.spawnParticle(particle, l, 1, 0, 0, 0, 0);
        }
    }

    private void line(Location a, Location b) {
        World w = a.getWorld();
        Vector diff = b.toVector().subtract(a.toVector());
        double len = diff.length();
        if (len < 0.01) return;
        diff.normalize();
        for (double d = 0; d < len; d += 0.4) {
            w.spawnParticle(Particle.ELECTRIC_SPARK, a.clone().add(diff.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
    }
}
