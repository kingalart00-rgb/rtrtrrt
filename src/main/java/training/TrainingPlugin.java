/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Difficulty
 *  org.bukkit.GameMode
 *  org.bukkit.Material
 *  org.bukkit.World
 *  org.bukkit.WorldCreator
 *  org.bukkit.attribute.Attribute
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.CreatureSpawnEvent
 *  org.bukkit.event.entity.CreatureSpawnEvent$SpawnReason
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDamageEvent
 *  org.bukkit.event.entity.EntityDamageEvent$DamageCause
 *  org.bukkit.event.entity.EntityRegainHealthEvent
 *  org.bukkit.event.entity.EntityRegainHealthEvent$RegainReason
 *  org.bukkit.event.entity.PlayerDeathEvent
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryDragEvent
 *  org.bukkit.event.player.PlayerCommandPreprocessEvent
 *  org.bukkit.event.player.PlayerDropItemEvent
 *  org.bukkit.event.player.PlayerJoinEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.event.player.PlayerTeleportEvent
 *  org.bukkit.generator.ChunkGenerator
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.java.JavaPlugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.util.Vector
 */
package training;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;
import training.Match;
import training.Settings;

public final class TrainingPlugin
extends JavaPlugin
implements Listener {
    static TrainingPlugin instance;
    private final Map<UUID, Settings> settings = new HashMap<UUID, Settings>();
    private final Map<UUID, Match> matches = new HashMap<UUID, Match>();
    private World world;

    public void onEnable() {
        instance = this;
        this.getDataFolder().mkdirs();
        this.world = new WorldCreator("pvp_training").generator(new ChunkGenerator(this){}).createWorld();
        this.world.setDifficulty(Difficulty.NORMAL);
        this.world.setAutoSave(false);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getServer().getScheduler().runTaskTimer((Plugin)this, () -> List.copyOf(this.matches.values()).forEach(Match::tick), 1L, 1L);
    }

    public void onDisable() {
        List.copyOf(this.matches.values()).forEach(m -> this.end((Match)m, "Server stopping"));
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player p = (Player)sender;
        Match m = this.matches.get(p.getUniqueId());
        if (args.length > 0 && args[0].equalsIgnoreCase("stop")) {
            if (m != null) {
                this.end(m, "Training stopped");
            }
        } else if (m == null) {
            Settings s = this.settings.computeIfAbsent(p.getUniqueId(), k -> new Settings());
            s.draw();
            p.openInventory(s.getInventory());
        }
        return true;
    }

    private void start(Player p, Settings s) {
        if (this.matches.containsKey(p.getUniqueId()) || p.isDead()) {
            return;
        }
        if (!this.save(p)) {
            p.sendMessage("\u00a7cCould not save your inventory, match cancelled.");
            return;
        }
        int slot = 0;
        HashSet used = new HashSet();
        this.matches.values().forEach(m -> used.add(m.slot));
        while (used.contains(slot)) {
            ++slot;
        }
        p.leaveVehicle();
        Match match = new Match(p, s, this.world, slot);
        this.matches.put(p.getUniqueId(), match);
        match.start();
    }

    private void end(Match m, String message) {
        if (this.matches.get(m.player.getUniqueId()) != m) {
            return;
        }
        m.over = true;
        if (m.bot != null) {
            m.bot.remove();
        }
        this.matches.remove(m.player.getUniqueId());
        this.restore(m.player);
        m.buildArena();
        m.player.sendMessage("\u00a7e" + message);
    }

    private void finish(Match m, String message) {
        m.over = true;
        this.getServer().getScheduler().runTask((Plugin)this, () -> this.end(m, message));
    }

    private File file(Player p) {
        return new File(this.getDataFolder(), String.valueOf(p.getUniqueId()) + ".yml");
    }

    private boolean save(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inv", Arrays.asList(p.getInventory().getContents()));
        y.set("fx", new ArrayList(p.getActivePotionEffects()));
        y.set("loc", (Object)p.getLocation());
        y.set("mode", (Object)p.getGameMode().name());
        y.set("health", (Object)p.getHealth());
        y.set("food", (Object)p.getFoodLevel());
        try {
            y.save(this.file(p));
            return true;
        }
        catch (IOException e) {
            return false;
        }
    }

    private void restore(Player p) {
        File f = this.file(p);
        if (!f.exists()) {
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration((File)f);
        p.closeInventory();
        p.setItemOnCursor(null);
        p.getInventory().setContents(y.getList("inv").toArray(new ItemStack[0]));
        for (PotionEffect e : p.getActivePotionEffects()) {
            p.removePotionEffect(e.getType());
        }
        for (Object o : y.getList("fx")) {
            p.addPotionEffect((PotionEffect)o);
        }
        p.teleport(y.getLocation("loc"));
        p.setGameMode(GameMode.valueOf((String)y.getString("mode")));
        p.setHealth(Math.max(1.0, Math.min(y.getDouble("health"), p.getAttribute(Attribute.MAX_HEALTH).getValue())));
        p.setFoodLevel(y.getInt("food"));
        p.setFireTicks(0);
        p.setFallDistance(0.0f);
        f.delete();
    }

    private Match byBot(Entity e) {
        for (Match m : this.matches.values()) {
            if (!e.equals((Object)m.bot)) continue;
            return m;
        }
        return null;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        InventoryHolder inventoryHolder = e.getView().getTopInventory().getHolder();
        if (!(inventoryHolder instanceof Settings)) {
            return;
        }
        Settings s = (Settings)inventoryHolder;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        Player p = (Player)e.getWhoClicked();
        if (s.click(e.getSlot(), e.isRightClick() ? -1 : 1)) {
            this.getServer().getScheduler().runTask((Plugin)this, () -> {
                p.closeInventory();
                this.start(p, s);
            });
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Settings) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        Player p;
        Match m;
        Entity s;
        if (e.getEntity().getWorld() != this.world) {
            return;
        }
        Entity source = null;
        if (e instanceof EntityDamageByEntityEvent) {
            Projectile pr;
            EntityDamageByEntityEvent by = (EntityDamageByEntityEvent)e;
            Entity entity = by.getDamager();
            Entity entity2 = source = entity instanceof Projectile && (entity = (pr = (Projectile)entity).getShooter()) instanceof Entity ? (s = entity) : by.getDamager();
        }
        if ((m = this.byBot(e.getEntity())) != null) {
            Player other;
            if (m.over || e.getCause() == EntityDamageEvent.DamageCause.FALL || source instanceof Player && (other = (Player)source) != m.player) {
                e.setCancelled(true);
                return;
            }
            if (m.blocking && source == m.player) {
                Vector dir = m.player.getLocation().toVector().subtract(m.bot.getLocation().toVector()).setY(0);
                if (m.bot.getLocation().getDirection().dot(dir) > 0.0) {
                    e.setCancelled(true);
                    m.shieldHit(m.player.getInventory().getItemInMainHand().getType());
                    return;
                }
            }
            if (e.getFinalDamage() >= m.bot.getHealth()) {
                e.setCancelled(true);
                if (!m.popTotem()) {
                    this.finish(m, "\u00a7aYou won!");
                }
            }
            return;
        }
        s = e.getEntity();
        if (s instanceof Player && this.matches.containsKey((p = (Player)s).getUniqueId())) {
            boolean totem;
            Player other;
            Match own = this.matches.get(p.getUniqueId());
            if (own.over || source instanceof Player && (other = (Player)source) != p) {
                e.setCancelled(true);
                return;
            }
            boolean bl = totem = p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
            if (e.getFinalDamage() >= p.getHealth() && !totem) {
                e.setCancelled(true);
                this.finish(own, "\u00a7cThe bot won.");
            }
        }
    }

    @EventHandler
    public void onRegen(EntityRegainHealthEvent e) {
        Player p;
        Entity entity = e.getEntity();
        if (entity instanceof Player && this.matches.containsKey((p = (Player)entity).getUniqueId()) && this.matches.get((Object)p.getUniqueId()).set.mode == Settings.Mode.UHC && e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Match m = this.matches.get(e.getEntity().getUniqueId());
        if (m == null) {
            return;
        }
        e.setKeepInventory(true);
        e.getDrops().clear();
        m.over = true;
        this.getServer().getScheduler().runTask((Plugin)this, () -> {
            m.player.spigot().respawn();
            this.end(m, "\u00a7cYou died.");
        });
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (this.matches.containsKey(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onCommandUse(PlayerCommandPreprocessEvent e) {
        if (this.matches.containsKey(e.getPlayer().getUniqueId()) && !e.getMessage().toLowerCase(Locale.ROOT).startsWith("/training")) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("\u00a7cUse /training stop first.");
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onTeleport(PlayerTeleportEvent e) {
        boolean toArena;
        Match m = this.matches.get(e.getPlayer().getUniqueId());
        boolean bl = toArena = e.getTo().getWorld() == this.world;
        if (m == null) {
            if (toArena && e.getFrom().getWorld() != this.world) {
                e.setCancelled(true);
            }
        } else if (!(m.over || toArena && !(Math.abs(e.getTo().getX() - (double)(m.slot * 256)) > 21.0) || e.getFrom().getWorld() != this.world)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getLocation().getWorld() == this.world && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Match m = this.matches.get(e.getPlayer().getUniqueId());
        if (m != null) {
            this.end(m, "Left the match");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        this.restore(e.getPlayer());
    }
}
