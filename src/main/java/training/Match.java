/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  org.bukkit.Bukkit
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.Particle
 *  org.bukkit.Sound
 *  org.bukkit.World
 *  org.bukkit.attribute.Attribute
 *  org.bukkit.block.Block
 *  org.bukkit.enchantments.Enchantment
 *  org.bukkit.entity.Arrow
 *  org.bukkit.entity.EnderCrystal
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Husk
 *  org.bukkit.entity.LivingEntity
 *  org.bukkit.entity.Mob
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.EntityEquipment
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.PlayerInventory
 *  org.bukkit.inventory.meta.PotionMeta
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.potion.PotionEffectType
 *  org.bukkit.potion.PotionType
 *  org.bukkit.util.Vector
 */
package training;

import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.util.Vector;
import training.Settings;
import training.TrainingPlugin;

final class Match {
    static final int RADIUS = 20;
    static final int FLOOR = 64;
    static final int HEIGHT = 30;
    static final int SPACING = 256;
    final Player player;
    final Settings set;
    final World world;
    final int slot;
    Husk bot;
    int botTotems;
    boolean over;
    boolean blocking;
    private int tick;
    private int nextAttack;
    private int nextHeal;
    private int nextPearl;
    private int nextWeb;
    private int nextBow;
    private int nextCrystal;
    private int nextLeap;
    private int inRange;
    private int shieldDisabled;
    private int retotemAt;
    private int strafeDir = 1;
    private boolean leaping;
    private Vector currentVel = new Vector(0.0, 0.0, 0.0);
    private int lastPathTick;

    Match(Player player, Settings set, World world, int slot) {
        this.player = player;
        this.set = set;
        this.world = world;
        this.slot = slot;
        this.botTotems = set.botTotemCount();
    }

    private Location at(double dx, double dz, float yaw) {
        return new Location(this.world, (double)(this.slot * 256) + dx + 0.5, 65.0, dz + 0.5, yaw, 0.0f);
    }

    void buildArena() {
        int cx = this.slot * 256;
        for (Entity e : this.world.getNearbyEntities(this.at(0.0, 0.0, 0.0f), 22.0, 35.0, 22.0)) {
            if (e instanceof Player) continue;
            e.remove();
        }
        for (int x = -20; x <= 20; ++x) {
            for (int z = -20; z <= 20; ++z) {
                for (int y = 63; y <= 94; ++y) {
                    boolean wall = Math.abs(x) == 20 || Math.abs(z) == 20 || y == 94;
                    Material material;
                    if (y == 63) {
                        material = Material.BEDROCK;
                    } else if (y == 64) {
                        material = this.set.mode == Settings.Mode.CRYSTAL ? Material.OBSIDIAN : ((x + z & 1) == 0 ? Material.SMOOTH_STONE : Material.POLISHED_ANDESITE);
                    } else {
                        material = wall ? Material.BARRIER : Material.AIR;
                    }
                    this.world.getBlockAt(cx + x, y, z).setType(material, false);
                }
            }
        }
    }

    void start() {
        this.buildArena();
        this.player.teleport(this.at(0.0, -8.0, 0.0f));
        this.giveKit();
        this.bot = (Husk)this.world.spawn(this.at(0.0, 8.0, 180.0f), Husk.class, h -> {
            h.setAdult();
            h.setPersistent(false);
            h.setRemoveWhenFarAway(false);
            h.setCanPickupItems(false);
            h.customName((Component)Component.text((String)("Bot [" + String.valueOf((Object)this.set.level) + "]")));
            h.setCustomNameVisible(true);
        });
        Bukkit.getMobGoals().removeAllGoals((Mob)this.bot);
        this.bot.getAttribute(Attribute.MAX_HEALTH).setBaseValue((double)this.set.botHealth());
        this.bot.setHealth((double)this.set.botHealth());
        EntityEquipment eq = this.bot.getEquipment();
        eq.setArmorContents(this.armor());
        eq.setItemInMainHand(this.weapon());
        if (this.set.shield) {
            eq.setItemInOffHand(new ItemStack(Material.SHIELD));
        }
        if (this.set.swiftness) {
            Match.buff((LivingEntity)this.bot, PotionEffectType.SPEED);
        }
        if (this.set.strength) {
            Match.buff((LivingEntity)this.bot, PotionEffectType.STRENGTH);
        }
        this.player.sendMessage("\u00a7aTraining started: " + String.valueOf((Object)this.set.level) + " " + String.valueOf((Object)this.set.mode) + ". /training stop to leave.");
    }

    private static void buff(LivingEntity e, PotionEffectType type) {
        e.addPotionEffect(new PotionEffect(type, 1800, 1));
    }

    private static ItemStack enchant(Material m, Enchantment e, int level) {
        ItemStack item = new ItemStack(m);
        if (level > 0) {
            item.addUnsafeEnchantment(e, level);
        }
        return item;
    }

    private ItemStack[] armor() {
        String t = this.set.tierName();
        String[] parts = new String[]{"_BOOTS", "_LEGGINGS", "_CHESTPLATE", "_HELMET"};
        ItemStack[] out = new ItemStack[4];
        for (int i = 0; i < 4; ++i) {
            Enchantment e = i == 1 && this.set.blast ? Enchantment.BLAST_PROTECTION : Enchantment.PROTECTION;
            out[i] = Match.enchant(Material.valueOf((String)(t + parts[i])), e, this.set.protection);
            if (i != 0) continue;
            out[i].addUnsafeEnchantment(Enchantment.FEATHER_FALLING, 4);
        }
        return out;
    }

    private ItemStack weapon() {
        return switch (this.set.mode) {
            case Settings.Mode.AXE -> Match.enchant(Material.valueOf((String)(this.set.tierName() + "_AXE")), Enchantment.SHARPNESS, this.set.sharpness);
            case Settings.Mode.MACE -> Match.enchant(Material.MACE, Enchantment.DENSITY, this.set.sharpness);
            default -> Match.enchant(Material.valueOf((String)(this.set.tierName() + "_SWORD")), Enchantment.SHARPNESS, this.set.sharpness);
        };
    }

    private static ItemStack potion(PotionType type, Material form) {
        ItemStack item = new ItemStack(form);
        item.editMeta(PotionMeta.class, m -> m.setBasePotionType(type));
        return item;
    }

    private void giveKit() {
        int totems;
        PlayerInventory inv = this.player.getInventory();
        inv.clear();
        for (PotionEffect e : this.player.getActivePotionEffects()) {
            this.player.removePotionEffect(e.getType());
        }
        this.player.setGameMode(GameMode.SURVIVAL);
        this.player.setHealth(this.player.getAttribute(Attribute.MAX_HEALTH).getValue());
        this.player.setFoodLevel(20);
        this.player.setSaturation(20.0f);
        this.player.setFireTicks(0);
        inv.setArmorContents(this.armor());
        inv.addItem(new ItemStack[]{this.weapon()});
        if (this.set.mode == Settings.Mode.AXE || this.set.mode == Settings.Mode.UHC) {
            inv.addItem(new ItemStack[]{Match.enchant(Material.valueOf((String)(this.set.tierName() + "_SWORD")), Enchantment.SHARPNESS, this.set.sharpness), new ItemStack(Material.valueOf((String)(this.set.tierName() + "_AXE")))});
        }
        if (this.set.mode == Settings.Mode.MACE) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.WIND_CHARGE, 64)});
        }
        if (this.set.mode == Settings.Mode.CRYSTAL) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.END_CRYSTAL, 64), new ItemStack(Material.OBSIDIAN, 64)});
        }
        if (this.set.mode == Settings.Mode.UHC) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.LAVA_BUCKET), new ItemStack(Material.WATER_BUCKET), new ItemStack(Material.OAK_PLANKS, 64)});
        }
        if (this.set.gapple) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.GOLDEN_APPLE, 16)});
        }
        if (this.set.pearl) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.ENDER_PEARL, 16)});
        }
        if (this.set.cobweb) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.COBWEB, 16)});
        }
        if (this.set.bow) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64)});
        }
        if (this.set.healing) {
            for (int i = 0; i < 6; ++i) {
                inv.addItem(new ItemStack[]{Match.potion(PotionType.STRONG_HEALING, Material.SPLASH_POTION)});
            }
        }
        if (this.set.swiftness) {
            inv.addItem(new ItemStack[]{Match.potion(PotionType.STRONG_SWIFTNESS, Material.POTION)});
        }
        if (this.set.strength) {
            inv.addItem(new ItemStack[]{Match.potion(PotionType.STRONG_STRENGTH, Material.POTION)});
        }
        if ((totems = this.set.myTotemCount()) > 0) {
            inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));
        }
        for (int i = 1; i < totems; ++i) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.TOTEM_OF_UNDYING)});
        }
        if (this.set.shield && totems == 0) {
            inv.setItemInOffHand(new ItemStack(Material.SHIELD));
        } else if (this.set.shield) {
            inv.addItem(new ItemStack[]{new ItemStack(Material.SHIELD)});
        }
    }

    private static boolean chance(double p) {
        return ThreadLocalRandom.current().nextDouble() < p;
    }

    void shieldHit(Material held) {
        this.world.playSound(this.bot.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.0f);
        if (held.name().endsWith("_AXE")) {
            this.shieldDisabled = this.tick + 100;
            this.blocking = false;
        }
    }

    boolean popTotem() {
        if (this.botTotems <= 0 || this.tick < this.retotemAt) {
            return false;
        }
        --this.botTotems;
        this.retotemAt = this.tick + this.set.level.retotem;
        EntityEquipment eq = this.bot.getEquipment();
        ItemStack previousWeapon = eq.getItemInMainHand();
        eq.setItemInMainHand(new ItemStack(Material.TOTEM_OF_UNDYING));
        this.bot.swingMainHand();
        this.bot.setHealth(1.0);
        this.bot.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 900, 1));
        this.bot.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 1));
        this.bot.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 800, 0));
        this.world.spawnParticle(Particle.TOTEM_OF_UNDYING, this.bot.getLocation().add(0.0, 1.0, 0.0), 60, 0.5, 1.0, 0.5, 0.3);
        this.world.playSound(this.bot.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        this.nextAttack = this.tick + 15;
        this.later(15, () -> eq.setItemInMainHand(previousWeapon));
        return true;
    }

    void tick() {
        if (this.over || this.bot == null || this.bot.isDead()) {
            return;
        }
        ++this.tick;
        Settings.Level lv = this.set.level;
        Location me = this.bot.getLocation();
        Location them = this.player.getLocation();
        double dist = me.distance(them);
        this.inRange = dist <= 3.2 ? this.inRange + 1 : 0;
        Vector to = them.toVector().subtract(me.toVector()).setY(0);
        if (to.lengthSquared() < 0.01) {
            to = new Vector(1, 0, 0);
        }
        to.normalize();
        Vector side = new Vector(-to.getZ(), 0.0, to.getX());
        this.face(to, dist);
        if (this.tick % Math.max(2, lv.reaction) == 0) {
            boolean bl = this.blocking = this.set.shield && this.tick >= this.shieldDisabled && dist < 5.0 && Match.chance(lv.block);
        }
        if (this.tick % 2 == 0) {
            for (Entity e : this.bot.getNearbyEntities(6.0, 3.0, 6.0)) {
                Arrow a;
                if (!(e instanceof Arrow) || (a = (Arrow)e).getShooter() != this.player || a.isOnGround() || !Match.chance(lv.dodge)) continue;
                this.bot.setVelocity(side.clone().multiply(0.6).setY(0.2));
            }
        }
        this.heal(lv);
        if (this.set.pearl && this.tick >= this.nextPearl && dist > 12.0) {
            this.nextPearl = this.tick + 100 + lv.reaction * 8;
            Location dest = them.clone().subtract(to.clone().multiply(2.5));
            boolean clear = dest.getBlock().isPassable() && dest.clone().add(0.0, 1.0, 0.0).getBlock().isPassable();
            boolean inBounds = Math.abs(dest.getBlockX() - this.slot * 256) < 19 && Math.abs(dest.getBlockZ()) < 19;
            if (clear && inBounds) {
                this.bot.teleport(dest);
                this.world.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            }
        }
        if (this.set.bow && dist > 8.0 && this.tick >= this.nextBow && this.bot.hasLineOfSight((Entity)this.player)) {
            this.nextBow = this.tick + lv.cooldown * 3;
            Vector aim = this.player.getEyeLocation().toVector().subtract(this.bot.getEyeLocation().toVector());
            aim.setY(aim.getY() + dist * dist * 0.008).normalize().multiply(2.6);
            double err = (1.0 - lv.hit) * 0.6;
            aim.add(Vector.getRandom().subtract(new Vector(0.5, 0.5, 0.5)).multiply(err));
            this.bot.launchProjectile(Arrow.class, aim);
        }
        if (this.set.cobweb && this.tick >= this.nextWeb && dist < 5.0 && Match.chance(lv.crit * 0.05)) {
            this.nextWeb = this.tick + 120;
            this.tempBlock(them.getBlock(), Material.COBWEB, 60);
        }
        if (this.set.mode == Settings.Mode.UHC && this.tick >= this.nextWeb && dist < 4.0 && Match.chance(lv.crit * 0.02)) {
            this.nextWeb = this.tick + 160;
            this.tempBlock(them.getBlock(), Material.LAVA, 25);
        }
        if (this.set.mode == Settings.Mode.CRYSTAL && this.tick >= this.nextCrystal && dist < 6.0) {
            this.crystal(lv, to);
        }
        if (this.set.mode == Settings.Mode.MACE) {
            this.mace(lv, dist, to);
        }
        this.move(lv, dist, to, side);
        if (dist <= 3.2 && this.inRange >= lv.reaction && this.tick >= this.nextAttack && !this.leaping && this.bot.hasLineOfSight((Entity)this.player)) {
            if (this.bot.isOnGround() && Match.chance(lv.crit)) {
                this.bot.setVelocity(this.bot.getVelocity().setY(0.42));
                this.nextAttack = this.tick + 8;
            } else {
                this.attack(lv, to, !this.bot.isOnGround() && this.bot.getVelocity().getY() < 0.0);
            }
        }
    }

    private static float wrapDegrees(float deg) {
        deg %= 360.0f;
        if (deg >= 180.0f) {
            deg -= 360.0f;
        }
        if (deg < -180.0f) {
            deg += 360.0f;
        }
        return deg;
    }

    private void face(Vector to, double dist) {
        float targetYaw = (float)Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
        float current = this.bot.getLocation().getYaw();
        float diff = Match.wrapDegrees(targetYaw - current);
        float maxTurn = dist < 3.2 ? 35.0f : 22.0f;
        float newYaw = current + Math.max(-maxTurn, Math.min(maxTurn, diff));
        this.bot.setRotation(newYaw, 0.0f);
    }

    private void move(Settings.Level lv, double dist, Vector to, Vector side) {
        boolean retreat;
        if (this.bot.getNoDamageTicks() > this.bot.getMaximumNoDamageTicks() - lv.stun || this.leaping) {
            return;
        }
        boolean bl = retreat = this.bot.getHealth() < (double)this.set.botHealth() * lv.heal && (this.set.gapple || this.set.healing);
        if (dist > 5.0 && !retreat) {
            if (this.tick - this.lastPathTick >= 4 || !this.bot.getPathfinder().hasPath()) {
                this.bot.getPathfinder().moveTo((LivingEntity)this.player, lv.speed);
                this.lastPathTick = this.tick;
            }
            return;
        }
        if (this.bot.getPathfinder().hasPath()) {
            this.bot.getPathfinder().stopPathfinding();
        }
        if (!this.bot.isOnGround()) {
            return;
        }
        if (Match.chance(0.05)) {
            this.strafeDir = -this.strafeDir;
        }
        double forward = retreat ? -0.28 : (dist > 2.8 ? 0.22 * lv.speed : (dist < 2.0 ? -0.15 : 0.0));
        Vector target = to.clone().multiply(forward).add(side.clone().multiply(lv.strafe * (double)this.strafeDir));
        this.currentVel = this.currentVel.clone().multiply(0.6).add(target.clone().multiply(0.4));
        this.bot.setVelocity(this.currentVel.clone().setY(this.bot.getVelocity().getY()));
    }

    private void attack(Settings.Level lv, Vector to, boolean falling) {
        this.nextAttack = this.tick + lv.cooldown;
        this.bot.swingMainHand();
        this.blocking = false;
        if (!Match.chance(lv.hit)) {
            return;
        }
        double damage = switch (this.set.tierName()) {
            case "IRON" -> 6.0;
            case "DIAMOND" -> 7.0;
            default -> 8.0;
        };
        if (this.set.mode == Settings.Mode.AXE) {
            damage += 2.0;
        }
        if (this.set.mode == Settings.Mode.MACE) {
            damage = 6.0;
        } else if (this.set.sharpness > 0) {
            damage += 0.5 * (double)this.set.sharpness + 0.5;
        }
        if (this.set.strength) {
            damage += 6.0;
        }
        if (falling) {
            damage *= 1.5;
        }
        if (this.set.mode == Settings.Mode.AXE && this.player.isBlocking()) {
            this.player.setCooldown(Material.SHIELD, 100);
            this.player.clearActiveItem();
            this.world.playSound(this.player.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 1.0f);
        }
        boolean blocked = this.player.isBlocking();
        this.player.damage(damage, (Entity)this.bot);
        if (!blocked && !this.over && Match.chance(lv.crit)) {
            this.player.setVelocity(to.clone().multiply(0.55).setY(0.36));
        }
    }

    private void mace(Settings.Level lv, double dist, Vector to) {
        if (!this.leaping && this.tick >= this.nextLeap && this.bot.isOnGround() && dist < 8.0) {
            this.leaping = true;
            this.nextLeap = this.tick + 60 + lv.reaction * 5;
            this.bot.setVelocity(to.clone().multiply(dist / 25.0).setY(0.9 + lv.crit * 0.4));
        } else if (this.leaping) {
            if (this.bot.getVelocity().getY() < 0.0) {
                Vector v = to.clone().multiply(Math.min(0.4, dist / 10.0) * lv.hit);
                this.bot.setVelocity(v.setY(this.bot.getVelocity().getY()));
                double fall = this.bot.getFallDistance();
                if (dist <= 3.5 && fall > 1.5) {
                    this.leaping = false;
                    this.bot.swingMainHand();
                    if (!Match.chance(lv.hit)) {
                        return;
                    }
                    double bonus = Math.min(fall, 3.0) * 4.0 + Math.max(0.0, Math.min(fall - 3.0, 5.0)) * 2.0 + Math.max(0.0, fall - 8.0) + fall * 0.5 * (double)this.set.sharpness;
                    this.player.damage(6.0 + bonus, (Entity)this.bot);
                    this.bot.setFallDistance(0.0f);
                    this.bot.setVelocity(new Vector(0.0, 0.5, 0.0));
                    this.world.playSound(this.player.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 1.0f);
                    return;
                }
            }
            if (this.bot.isOnGround() && this.tick > this.nextLeap - 55 - lv.reaction * 5) {
                this.leaping = false;
            }
        }
    }

    private void crystal(Settings.Level lv, Vector to) {
        this.nextCrystal = this.tick + lv.cooldown * 3;
        Block base = this.player.getLocation().subtract(to.clone().multiply(1.6)).getBlock().getRelative(0, -1, 0);
        if (base.getY() < 64) {
            return;
        }
        if (base.getType() != Material.OBSIDIAN && base.getType() != Material.BEDROCK) {
            if (!base.isPassable()) {
                return;
            }
            base.setType(Material.OBSIDIAN);
        }
        if (!base.getRelative(0, 1, 0).getType().isAir()) {
            return;
        }
        EnderCrystal c = (EnderCrystal)this.world.spawn(base.getLocation().add(0.5, 1.0, 0.5), EnderCrystal.class, e -> e.setShowingBottom(false));
        this.later(lv.reaction + 2, () -> {
            if (!c.isValid()) {
                return;
            }
            Location l = c.getLocation();
            c.remove();
            this.world.createExplosion(l, 6.0f, false, true, (Entity)this.bot);
        });
    }

    private void heal(Settings.Level lv) {
        if (this.tick < this.nextHeal || this.bot.getHealth() >= (double)this.set.botHealth() * lv.heal) {
            return;
        }
        if (this.set.healing) {
            this.nextHeal = this.tick + 60 + lv.reaction * 4;
            this.bot.setHealth(Math.min((double)this.set.botHealth(), this.bot.getHealth() + 8.0));
            this.world.spawnParticle(Particle.HEART, this.bot.getLocation().add(0.0, 2.0, 0.0), 6, 0.4, 0.3, 0.4);
            this.world.playSound(this.bot.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 1.0f, 1.0f);
        } else if (this.set.gapple) {
            this.nextHeal = this.tick + 160 + lv.reaction * 4;
            this.bot.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_APPLE));
            this.nextAttack = this.tick + 32;
            this.later(32, () -> {
                this.bot.getEquipment().setItemInMainHand(this.weapon());
                this.bot.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                this.bot.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 0));
            });
        }
    }

    private void tempBlock(Block b, Material m, int ticks) {
        if (!b.getType().isAir()) {
            return;
        }
        b.setType(m);
        this.later(ticks, () -> {
            if (b.getType() == m) {
                b.setType(Material.AIR);
            }
        });
    }

    private void later(int ticks, Runnable r) {
        Bukkit.getScheduler().runTaskLater((Plugin)TrainingPlugin.instance, () -> {
            if (!this.over && this.bot != null && this.bot.isValid()) {
                r.run();
            }
        }, (long)ticks);
    }
}
