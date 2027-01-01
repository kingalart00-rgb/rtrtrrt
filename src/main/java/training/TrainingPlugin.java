package training;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import java.io.File;
import java.io.IOException;
import java.util.*;

public final class TrainingPlugin extends JavaPlugin implements Listener {
    static TrainingPlugin instance;
    private final Map<UUID, Settings> settings = new HashMap<>();
    private final Map<UUID, Match> matches = new HashMap<>();
    private World world;

    @Override public void onEnable() {
        instance = this;
        getDataFolder().mkdirs();
        // an empty generator gives a void world
        world = new WorldCreator("pvp_training").generator(new ChunkGenerator() { }).createWorld();
        world.setDifficulty(Difficulty.NORMAL);
        world.setAutoSave(false);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this,
                () -> List.copyOf(matches.values()).forEach(Match::tick), 1, 1);
    }

    @Override public void onDisable() {
        List.copyOf(matches.values()).forEach(m -> end(m, "Server stopping"));
    }

    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        Match m = matches.get(p.getUniqueId());
        if (args.length > 0 && args[0].equalsIgnoreCase("stop")) {
            if (m != null) end(m, "Training stopped");
        } else if (m == null) {
            Settings s = settings.computeIfAbsent(p.getUniqueId(), k -> new Settings());
            s.draw();
            p.openInventory(s.getInventory());
        }
        return true;
    }

    private void start(Player p, Settings s) {
        if (matches.containsKey(p.getUniqueId()) || p.isDead()) return;
        if (!save(p)) { p.sendMessage("§cCould not save your inventory, match cancelled."); return; }
        int slot = 0;
        Set<Integer> used = new HashSet<>();
        matches.values().forEach(m -> used.add(m.slot));
        while (used.contains(slot)) slot++;
        p.leaveVehicle();
        Match match = new Match(p, s, world, slot);
        matches.put(p.getUniqueId(), match);
        match.start();
    }

    private void end(Match m, String message) {
        if (matches.get(m.player.getUniqueId()) != m) return;
        m.over = true;
        if (m.bot != null) m.bot.remove();
        matches.remove(m.player.getUniqueId());
        restore(m.player);
        m.buildArena();
        m.player.sendMessage("§e" + message);
    }

    private void finish(Match m, String message) {
        m.over = true;
        getServer().getScheduler().runTask(this, () -> end(m, message));
    }

    // Inventory is written to disk so a crash cannot lose it.
    private File file(Player p) { return new File(getDataFolder(), p.getUniqueId() + ".yml"); }

    private boolean save(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inv", Arrays.asList(p.getInventory().getContents()));
        y.set("fx", new ArrayList<>(p.getActivePotionEffects()));
        y.set("loc", p.getLocation());
        y.set("mode", p.getGameMode().name());
        y.set("health", p.getHealth());
        y.set("food", p.getFoodLevel());
        try { y.save(file(p)); return true; } catch (IOException e) { return false; }
    }

    private void restore(Player p) {
        File f = file(p);
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        p.closeInventory();
        p.setItemOnCursor(null);
        p.getInventory().setContents(y.getList("inv").toArray(new ItemStack[0]));
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        for (Object o : y.getList("fx")) p.addPotionEffect((PotionEffect) o);
        p.teleport(y.getLocation("loc"));
        p.setGameMode(GameMode.valueOf(y.getString("mode")));
        p.setHealth(Math.max(1, Math.min(y.getDouble("health"),
                p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue())));
        p.setFoodLevel(y.getInt("food"));
        p.setFireTicks(0);
        p.setFallDistance(0);
        f.delete();
    }

    private Match byBot(Entity e) {
        for (Match m : matches.values()) if (e.equals(m.bot)) return m;
        return null;
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Settings s)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        Player p = (Player) e.getWhoClicked();
        if (s.click(e.getSlot(), e.isRightClick() ? -1 : 1))
            getServer().getScheduler().runTask(this, () -> { p.closeInventory(); start(p, s); });
    }

    @EventHandler public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Settings) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity().getWorld() != world) return;
        Entity source = null;
        if (e instanceof EntityDamageByEntityEvent by)
            source = by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : by.getDamager();

        Match m = byBot(e.getEntity());
        if (m != null) {
            if (m.over || e.getCause() == EntityDamageEvent.DamageCause.FALL
                    || source instanceof Player other && other != m.player) { e.setCancelled(true); return; }
            if (m.blocking && source == m.player) {
                org.bukkit.util.Vector dir = m.player.getLocation().toVector()
                        .subtract(m.bot.getLocation().toVector()).setY(0);
                if (m.bot.getLocation().getDirection().dot(dir) > 0) {
                    e.setCancelled(true);
                    m.shieldHit(m.player.getInventory().getItemInMainHand().getType());
                    return;
                }
            }
            if (e.getFinalDamage() >= m.bot.getHealth()) {
                e.setCancelled(true);
                if (!m.popTotem()) finish(m, "§aYou won!");
            }
            return;
        }
        if (e.getEntity() instanceof Player p && matches.containsKey(p.getUniqueId())) {
            Match own = matches.get(p.getUniqueId());
            if (own.over || source instanceof Player other && other != p) { e.setCancelled(true); return; }
            boolean totem = p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                    || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
            if (e.getFinalDamage() >= p.getHealth() && !totem) {
                e.setCancelled(true);
                finish(own, "§cThe bot won.");
            }
        }
    }

    @EventHandler public void onRegen(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof Player p && matches.containsKey(p.getUniqueId())
                && matches.get(p.getUniqueId()).set.mode == Settings.Mode.UHC
                && e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) e.setCancelled(true);
    }

    @EventHandler public void onDeath(PlayerDeathEvent e) {
        Match m = matches.get(e.getEntity().getUniqueId());
        if (m == null) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        m.over = true;
        getServer().getScheduler().runTask(this, () -> { m.player.spigot().respawn(); end(m, "§cYou died."); });
    }

    @EventHandler public void onDrop(PlayerDropItemEvent e) {
        if (matches.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler public void onCommandUse(PlayerCommandPreprocessEvent e) {
        if (matches.containsKey(e.getPlayer().getUniqueId())
                && !e.getMessage().toLowerCase(Locale.ROOT).startsWith("/training")) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cUse /training stop first.");
        }
    }

    @EventHandler(ignoreCancelled = true) public void onTeleport(PlayerTeleportEvent e) {
        Match m = matches.get(e.getPlayer().getUniqueId());
        boolean toArena = e.getTo().getWorld() == world;
        if (m == null) {
            if (toArena && e.getFrom().getWorld() != world) e.setCancelled(true);
        } else if (!m.over && (!toArena
                || Math.abs(e.getTo().getX() - m.slot * Match.SPACING) > Match.RADIUS + 1)
                && e.getFrom().getWorld() == world) {
            e.setCancelled(true);
        }
    }

    @EventHandler public void onSpawn(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld() == world
                && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) {
        Match m = matches.get(e.getPlayer().getUniqueId());
        if (m != null) end(m, "Left the match");
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        restore(e.getPlayer()); // leftover from a crash
    }
}
