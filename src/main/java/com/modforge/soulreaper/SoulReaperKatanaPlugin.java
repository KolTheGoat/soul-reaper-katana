package com.modforge.soulreaper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class SoulReaperKatanaPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private static final long COOLDOWN_MS = 4_500;

    private NamespacedKey itemKey;
    private NamespacedKey recipeKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        itemKey = new NamespacedKey(this, "soul_reaper_katana");
        recipeKey = new NamespacedKey(this, "soul_reaper_katana_recipe");

        Bukkit.getPluginManager().registerEvents(this, this);
        registerRecipe();

        if (getCommand("soulreaper") != null) {
            getCommand("soulreaper").setExecutor(this);
        }
    }

    @Override
    public void onDisable() {
        cooldowns.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can receive Soul Reaper Katana.");
            return true;
        }

        player.getInventory().addItem(createItem());
        player.sendMessage(ChatColor.DARK_RED + "Soul Reaper Katana added to your inventory.");
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        if (!isCustomItem(player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        long lastUse = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        long remaining = COOLDOWN_MS - (now - lastUse);

        if (remaining > 0) {
            player.sendActionBar(ChatColor.RED + "Ability recharging: " + String.format("%.1f", remaining / 1000.0) + "s");
            return;
        }

        cooldowns.put(player.getUniqueId(), now);
        soulDash(player);
    }

    private void soulDash(Player player) {
        player.setVelocity(player.getLocation().getDirection().normalize().multiply(1.45).setY(0.25));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.8f, 1.3f);
        player.getWorld().spawnParticle(Particle.SOUL, player.getLocation().add(0, 1.0, 0), 75, 1.7, 0.5, 1.7, 0.07);
        int hits = damageNearby(player, player.getLocation(), 4.0, 7.0, false, 0.9);
        if (hits > 0) {
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + hits * 2.0));
        }
    }

    private int damageNearby(Player player, Location center, double radius, double damage, boolean ignite, double knockbackStrength) {
        int hits = 0;
        for (Entity nearby : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (!(nearby instanceof LivingEntity target) || target.equals(player)) {
                continue;
            }

            hits++;
            target.damage(damage, player);
            if (ignite) {
                target.setFireTicks(Math.max(target.getFireTicks(), 80));
            }
            Vector knockback = target.getLocation().toVector().subtract(center.toVector());
            if (knockback.lengthSquared() > 0.01) {
                target.setVelocity(knockback.normalize().multiply(knockbackStrength).setY(0.45));
            }
        }
        return hits;
    }

    private void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createItem());
        recipe.shape("ABA", " C ", " D ");
        recipe.setIngredient('A', Material.SOUL_SAND);
        recipe.setIngredient('B', Material.ECHO_SHARD);
        recipe.setIngredient('C', Material.NETHERITE_SCRAP);
        recipe.setIngredient('D', Material.STICK);
        Bukkit.addRecipe(recipe);
    }

    private ItemStack createItem() {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Soul Reaper Katana");
        meta.setLore(java.util.List.of(
                ChatColor.GRAY + "Right-click to dash and steal life from nearby enemies.",
                ChatColor.DARK_GRAY + "Craftable ModForge item"));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isCustomItem(ItemStack item) {
        if (item == null || item.getType() != Material.NETHERITE_SWORD || !item.hasItemMeta()) {
            return false;
        }

        Byte marker = item.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }
}
