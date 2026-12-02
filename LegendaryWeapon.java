package id.westoria.legend;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Dasar semua senjata legendaris.
 * Skill 1 = Shift + Klik Kanan, Skill 2 = Shift + Klik Kiri, Skill 3 = Shift + F.
 * Basic attack = pukulan biasa (tanpa Shift).
 */
public abstract class LegendaryWeapon {

    protected final LegendWeapons plugin;

    protected LegendaryWeapon(LegendWeapons plugin) {
        this.plugin = plugin;
    }

    public abstract String getId();

    public abstract String getDisplayName();

    public abstract ItemStack createItem();

    public abstract String getSkillName(int skill);

    public abstract long getCooldownMs(int skill);

    public abstract void basicAttack(Player player, LivingEntity target, EntityDamageByEntityEvent event);

    public abstract void castSkill(int skill, Player player);
}
