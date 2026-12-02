package id.westoria.legend;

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

/** Pedang Badai: senjata legendaris bertema petir (versi animasi). */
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
        w.spawnParticle(Particle.SWEEP_ATTACK, mid, 1);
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
                line(mid, le.getLocation().add(0, le.getHeight() / 2, 0), Particle.ELECTRIC_SPARK, 0.4);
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
    // Skill 1 (Shift + Klik Kanan): LIGHTNING DASH
    // Meluncur beberapa tick dengan pusaran listrik, menghantam musuh di jalur.
    // ------------------------------------------------------------------
    private void lightningDash(Player p) {
        final Vector d = p.getLocation().getDirection();
        d.setY(Math.max(-0.15, Math.min(0.25, d.getY()))).normalize();
        final Vector u = perp(d);
        final Vector v = u.clone().crossProduct(d).normalize();

        final double speed = cfg("skill1.speed", 1.1);
        final double dmg = cfg("skill1.damage", 6.0);
        final int ticks = (int) cfg("skill1.ticks", 8);
        final Set<UUID> hit = new HashSet<>();

        World w0 = p.getWorld();
        w0.strikeLightningEffect(p.getLocation());
        w0.spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 60, 0.6, 0.8, 0.6, 0.3);
        w0.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 1.2f);
        w0.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.7f);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    cancel();
                    return;
                }
                t++;
                World w = p.getWorld();
                Location loc = p.getLocation().add(0, 1, 0);

                p.setVelocity(d.clone().multiply(speed));
                p.setFallDistance(0);

                // pusaran listrik (3 lengan) mengelilingi pemain
                for (int k = 0; k < 3; k++) {
                    double a = t * 1.3 + k * (2 * Math.PI / 3);
                    Vector off = u.clone().multiply(Math.cos(a) * 0.9).add(v.clone().multiply(Math.sin(a) * 0.9));
                    Location l = loc.clone().add(off);
                    w.spawnParticle(Particle.ELECTRIC_SPARK, l, 2, 0.02, 0.02, 0.02, 0.0);
                    w.spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0.0);
                }
                // jejak awan + percikan di belakang
                w.spawnParticle(Particle.CLOUD, loc, 4, 0.25, 0.4, 0.25, 0.02);
                w.spawnParticle(Particle.ELECTRIC_SPARK, loc, 15, 0.5, 0.6, 0.5, 0.1);

                // hantam musuh di jalur
                for (Entity en : w.getNearbyEntities(loc, 1.8, 1.8, 1.8)) {
                    if (en instanceof LivingEntity le && !le.equals(p) && !(le instanceof ArmorStand)
                            && hit.add(le.getUniqueId())) {
                        plugin.damage(le, dmg, p);
                        le.setVelocity(d.clone().multiply(0.9).setY(0.6));
                        Location el = le.getLocation().add(0, 1, 0);
                        w.spawnParticle(Particle.SWEEP_ATTACK, el, 3, 0.4, 0.4, 0.4, 0);
                        w.spawnParticle(Particle.ELECTRIC_SPARK, el, 40, 0.4, 0.6, 0.4, 0.25);
                        w.playSound(el, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8f, 1.5f);
                    }
                }

                if (t >= ticks) {
                    w.spawnParticle(Particle.SONIC_BOOM, loc, 1);
                    w.spawnParticle(Particle.ELECTRIC_SPARK, loc, 80, 0.8, 0.8, 0.8, 0.4);
                    w.playSound(loc, Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.4f);
                    p.setVelocity(d.clone().multiply(0.25));
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------
    // Skill 2 (Shift + Klik Kiri): THUNDER STRIKE
    // Lingkaran sihir berputar, tiang listrik + awan badai, 3 sambaran kecil,
    // lalu sambaran besar yang melempar musuh ke udara.
    // ------------------------------------------------------------------
    private void thunderStrike(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        double range = cfg("skill2.range", 25);

        RayTraceResult r = w.rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.5,
                en -> en instanceof LivingEntity && !en.equals(p) && !(en instanceof ArmorStand));

        Location tmp;
        if (r == null) {
            tmp = eye.clone().add(eye.getDirection().multiply(range));
        } else if (r.getHitEntity() != null) {
            tmp = r.getHitEntity().getLocation();
        } else {
            tmp = r.getHitPosition().toLocation(w);
        }
        // turunkan titik ke tanah
        RayTraceResult down = w.rayTraceBlocks(tmp.clone().add(0, 1, 0), new Vector(0, -1, 0), 30,
                FluidCollisionMode.NEVER, true);
        if (down != null) {
            tmp = down.getHitPosition().toLocation(w);
        }

        final Location target = tmp;
        final double radius = cfg("skill2.radius", 3.5);
        final double dmg = cfg("skill2.damage", 10.0);

        w.playSound(target, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 1.4f);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                double rot = t * 0.25;

                // dua lingkaran sihir berputar berlawanan arah
                runeCircle(target, radius, rot);
                runeCircle(target, radius * 0.55, -rot * 1.4);

                // tiang listrik naik ke awan badai
                for (double h = 0; h <= 14; h += 1.0) {
                    w.spawnParticle(Particle.ELECTRIC_SPARK, target.clone().add(0, h, 0), 1, 0.15, 0, 0.15, 0.0);
                }
                w.spawnParticle(Particle.CLOUD, target.clone().add(0, 14, 0), 12, radius, 0.4, radius, 0.01);

                if (t % 10 == 0 && t < 40) {
                    w.playSound(target, Sound.BLOCK_BEACON_AMBIENT, 1.0f, 0.5f + t / 40.0f);
                }

                if (t == 20 || t == 26 || t == 32) {
                    ThreadLocalRandom rnd = ThreadLocalRandom.current();
                    Location s = target.clone().add(rnd.nextDouble(-radius * 0.6, radius * 0.6), 0,
                            rnd.nextDouble(-radius * 0.6, radius * 0.6));
                    shock(s, radius * 0.6, dmg * 0.15, p, 0, false);
                } else if (t == 40) {
                    // sambaran besar penutup
                    w.strikeLightningEffect(target);
                    w.spawnParticle(Particle.SONIC_BOOM, target.clone().add(0, 1, 0), 1);
                    w.playSound(target, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5f, 0.8f);
                    for (double rr = 0.5; rr <= radius + 1; rr += 0.8) {
                        ring(target, rr, Particle.ELECTRIC_SPARK, 28);
                    }
                    shock(target, radius, dmg * 0.55, p, 0.9, true);
                }

                if (t >= 40) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------
    // Skill 3 (Shift + F): TEMPEST PULSE
    // Tornado listrik mengikuti pemain, pedang petir mengorbit,
    // menyedot musuh ke tengah, lalu meledak.
    // ------------------------------------------------------------------
    private void tempestPulse(Player p) {
        final double radius = cfg("skill3.radius", 7.0);
        final double dmg = cfg("skill3.damage", 7.0);
        final int duration = (int) cfg("skill3.ticks", 30);

        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration + 60, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration, 1));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.8f);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    cancel();
                    return;
                }
                t++;
                World w = p.getWorld();
                Location c = p.getLocation();

                // tornado (2 lengan spiral, makin lebar ke atas)
                for (double h = 0; h <= 6; h += 0.5) {
                    double rad = 0.6 + h * 0.4;
                    for (int arm = 0; arm < 2; arm++) {
                        double a = t * 0.5 + h * 1.1 + arm * Math.PI;
                        Location l = c.clone().add(Math.cos(a) * rad, h, Math.sin(a) * rad);
                        w.spawnParticle(Particle.CLOUD, l, 1, 0.05, 0.05, 0.05, 0.0);
                        w.spawnParticle(Particle.ELECTRIC_SPARK, l, 1, 0.05, 0.05, 0.05, 0.0);
                    }
                }

                // 4 bilah petir mengorbit pemain
                for (int k = 0; k < 4; k++) {
                    double a = t * 0.45 + k * Math.PI / 2;
                    Location l = c.clone().add(Math.cos(a) * 2.4, 1.0 + Math.sin(t * 0.3 + k) * 0.4,
                            Math.sin(a) * 2.4);
                    w.spawnParticle(Particle.END_ROD, l, 3, 0.05, 0.05, 0.05, 0.0);
                    w.spawnParticle(Particle.SWEEP_ATTACK, l, 1);
                }

                if (t % 8 == 0) {
                    w.playSound(c, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.7f, 1.3f);
                }

                // sedot musuh ke tengah
                for (Entity en : p.getNearbyEntities(radius, radius, radius)) {
                    if (!(en instanceof LivingEntity le) || le instanceof ArmorStand) continue;
                    if (le.getLocation().distanceSquared(c) > radius * radius) continue;
                    Vector pull = c.toVector().subtract(le.getLocation().toVector());
                    pull.setY(0);
                    if (pull.lengthSquared() > 0.0001) {
                        pull.normalize();
                    }
                    le.setVelocity(pull.multiply(0.3).setY(0.35));
                    if (t % 10 == 0) {
                        plugin.damage(le, dmg * 0.1, p);
                    }
                }

                if (t >= duration) {
                    // ledakan penutup
                    w.strikeLightningEffect(c);
                    w.spawnParticle(Particle.SONIC_BOOM, c.clone().add(0, 1, 0), 1);
                    w.playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.4f, 0.9f);
                    for (double rr = 1; rr <= radius; rr += 1.0) {
                        ring(c.clone().add(0, 0.2, 0), rr, Particle.ELECTRIC_SPARK, 36);
                    }
                    for (Entity en : p.getNearbyEntities(radius, radius, radius)) {
                        if (!(en instanceof LivingEntity le) || le instanceof ArmorStand) continue;
                        if (le.getLocation().distanceSquared(c) > radius * radius) continue;
                        plugin.damage(le, dmg * 0.7, p);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                        Vector away = le.getLocation().toVector().subtract(c.toVector());
                        away.setY(0);
                        if (away.lengthSquared() > 0.0001) {
                            away.normalize();
                        }
                        le.setVelocity(away.multiply(1.6).setY(0.7));
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------
    // Helper
    // ------------------------------------------------------------------

    /** Sambaran petir kecil: efek + damage area. */
    private void shock(Location center, double radius, double dmg, Player p, double knockUp, boolean ignite) {
        World w = center.getWorld();
        w.strikeLightningEffect(center);
        w.spawnParticle(Particle.ELECTRIC_SPARK, center.clone().add(0, 1, 0), 80, radius / 2, 1.0, radius / 2, 0.3);
        w.spawnParticle(Particle.CLOUD, center.clone().add(0, 0.5, 0), 15, radius / 2, 0.3, radius / 2, 0.05);
        for (Entity en : w.getNearbyEntities(center, radius, radius, radius)) {
            if (en instanceof LivingEntity le && !le.equals(p) && !(le instanceof ArmorStand)) {
                plugin.damage(le, dmg, p);
                if (ignite) le.setFireTicks(60);
                if (knockUp > 0) {
                    Vector cur = le.getVelocity();
                    le.setVelocity(new Vector(cur.getX(), knockUp, cur.getZ()));
                }
            }
        }
    }

    /** Lingkaran sihir: cincin + segitiga yang berputar. */
    private void runeCircle(Location center, double radius, double rotation) {
        Location base = center.clone().add(0, 0.15, 0);
        ring(base, radius, Particle.ELECTRIC_SPARK, 24);
        Location[] v = new Location[3];
        for (int i = 0; i < 3; i++) {
            double a = rotation + i * (2 * Math.PI / 3);
            v[i] = base.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
        }
        for (int i = 0; i < 3; i++) {
            line(v[i], v[(i + 1) % 3], Particle.END_ROD, 0.6);
        }
    }

    private static Vector perp(Vector dir) {
        Vector u = dir.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 0.0001) {
            u = new Vector(1, 0, 0);
        }
        return u.normalize();
    }

    private void ring(Location center, double radius, Particle particle, int points) {
        World w = center.getWorld();
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius);
            w.spawnParticle(particle, l, 1, 0, 0, 0, 0);
        }
    }

    private void line(Location a, Location b, Particle particle, double step) {
        World w = a.getWorld();
        Vector diff = b.toVector().subtract(a.toVector());
        double len = diff.length();
        if (len < 0.01) return;
        diff.normalize();
        for (double d = 0; d < len; d += step) {
            w.spawnParticle(particle, a.clone().add(diff.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
    }
}
