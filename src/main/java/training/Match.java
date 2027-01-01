package training;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.util.Vector;
import java.util.concurrent.ThreadLocalRandom;

/** One player, one bot, one arena. tick() runs every server tick. */
final class Match {
    static final int RADIUS = 20, FLOOR = 64, HEIGHT = 30, SPACING = 256;

    final Player player;
    final Settings set;
    final World world;
    final int slot;
    Husk bot;
    int botTotems;
    boolean over, blocking;

    private int tick, nextAttack, nextHeal, nextPearl, nextWeb, nextBow, nextCrystal, nextLeap,
            inRange, shieldDisabled, retotemAt, strafeDir = 1;
    private boolean leaping;

    Match(Player player, Settings set, World world, int slot) {
        this.player = player; this.set = set; this.world = world; this.slot = slot;
        this.botTotems = set.botTotemCount();
    }

    private Location at(double dx, double dz, float yaw) {
        return new Location(world, slot * SPACING + dx + .5, FLOOR + 1, dz + .5, yaw, 0);
    }

    void buildArena() {
        int cx = slot * SPACING;
        for (Entity e : world.getNearbyEntities(at(0, 0, 0), RADIUS + 2, HEIGHT + 5, RADIUS + 2))
            if (!(e instanceof Player)) e.remove();
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++)
                for (int y = FLOOR - 1; y <= FLOOR + HEIGHT; y++) {
                    boolean wall = Math.abs(x) == RADIUS || Math.abs(z) == RADIUS || y == FLOOR + HEIGHT;
                    Material m = y == FLOOR - 1 ? Material.BEDROCK
                            : y == FLOOR ? ((x + z & 1) == 0 ? Material.SMOOTH_STONE : Material.POLISHED_ANDESITE)
                            : wall ? Material.BARRIER : Material.AIR;
                    // crystal mode needs a floor that can hold crystals
                    if (y == FLOOR && set.mode == Settings.Mode.CRYSTAL) m = Material.OBSIDIAN;
                    world.getBlockAt(cx + x, y, z).setType(m, false);
                }
    }

    void start() {
        buildArena();
        player.teleport(at(0, -8, 0));
        giveKit();
        bot = world.spawn(at(0, 8, 180), Husk.class, h -> {
            h.setAdult();
            h.setPersistent(false);
            h.setRemoveWhenFarAway(false);
            h.setCanPickupItems(false);
            h.customName(net.kyori.adventure.text.Component.text("Bot [" + set.level + "]"));
            h.setCustomNameVisible(true);
        });
        Bukkit.getMobGoals().removeAllGoals(bot);
        bot.getAttribute(Attribute.MAX_HEALTH).setBaseValue(set.botHealth());
        bot.setHealth(set.botHealth());
        EntityEquipment eq = bot.getEquipment();
        eq.setArmorContents(armor());
        eq.setItemInMainHand(weapon());
        if (set.shield) eq.setItemInOffHand(new ItemStack(Material.SHIELD));
        if (set.swiftness) { buff(bot, PotionEffectType.SPEED); }
        if (set.strength) { buff(bot, PotionEffectType.STRENGTH); }
        player.sendMessage("§aTraining started: " + set.level + " " + set.mode + ". /training stop to leave.");
    }

    private static void buff(LivingEntity e, PotionEffectType type) {
        e.addPotionEffect(new PotionEffect(type, 20 * 90, 1));
    }

    private static ItemStack enchant(Material m, Enchantment e, int level) {
        ItemStack item = new ItemStack(m);
        if (level > 0) item.addUnsafeEnchantment(e, level);
        return item;
    }

    private ItemStack[] armor() {
        String t = set.tierName();
        String[] parts = {"_BOOTS", "_LEGGINGS", "_CHESTPLATE", "_HELMET"};
        ItemStack[] out = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            Enchantment e = i == 1 && set.blast ? Enchantment.BLAST_PROTECTION : Enchantment.PROTECTION;
            out[i] = enchant(Material.valueOf(t + parts[i]), e, set.protection);
            if (i == 0) out[i].addUnsafeEnchantment(Enchantment.FEATHER_FALLING, 4);
        }
        return out;
    }

    private ItemStack weapon() {
        return switch (set.mode) {
            case AXE -> enchant(Material.valueOf(set.tierName() + "_AXE"), Enchantment.SHARPNESS, set.sharpness);
            case MACE -> enchant(Material.MACE, Enchantment.DENSITY, set.sharpness);
            default -> enchant(Material.valueOf(set.tierName() + "_SWORD"), Enchantment.SHARPNESS, set.sharpness);
        };
    }

    private static ItemStack potion(PotionType type, Material form) {
        ItemStack item = new ItemStack(form);
        item.editMeta(PotionMeta.class, m -> m.setBasePotionType(type));
        return item;
    }

    private void giveKit() {
        PlayerInventory inv = player.getInventory();
        inv.clear();
        for (PotionEffect e : player.getActivePotionEffects()) player.removePotionEffect(e.getType());
        player.setGameMode(GameMode.SURVIVAL);
        player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue());
        player.setFoodLevel(20);
        player.setSaturation(20);
        player.setFireTicks(0);
        inv.setArmorContents(armor());
        inv.addItem(weapon());
        if (set.mode == Settings.Mode.AXE || set.mode == Settings.Mode.UHC)
            inv.addItem(enchant(Material.valueOf(set.tierName() + "_SWORD"), Enchantment.SHARPNESS, set.sharpness),
                    new ItemStack(Material.valueOf(set.tierName() + "_AXE")));
        if (set.mode == Settings.Mode.MACE) inv.addItem(new ItemStack(Material.WIND_CHARGE, 64));
        if (set.mode == Settings.Mode.CRYSTAL)
            inv.addItem(new ItemStack(Material.END_CRYSTAL, 64), new ItemStack(Material.OBSIDIAN, 64));
        if (set.mode == Settings.Mode.UHC)
            inv.addItem(new ItemStack(Material.LAVA_BUCKET), new ItemStack(Material.WATER_BUCKET),
                    new ItemStack(Material.OAK_PLANKS, 64));
        if (set.gapple) inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 16));
        if (set.pearl) inv.addItem(new ItemStack(Material.ENDER_PEARL, 16));
        if (set.cobweb) inv.addItem(new ItemStack(Material.COBWEB, 16));
        if (set.bow) inv.addItem(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64));
        if (set.healing) for (int i = 0; i < 6; i++) inv.addItem(potion(PotionType.STRONG_HEALING, Material.SPLASH_POTION));
        if (set.swiftness) inv.addItem(potion(PotionType.STRONG_SWIFTNESS, Material.POTION));
        if (set.strength) inv.addItem(potion(PotionType.STRONG_STRENGTH, Material.POTION));
        int totems = set.myTotemCount();
        if (totems > 0) inv.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));
        for (int i = 1; i < totems; i++) inv.addItem(new ItemStack(Material.TOTEM_OF_UNDYING));
        if (set.shield && totems == 0) inv.setItemInOffHand(new ItemStack(Material.SHIELD));
        else if (set.shield) inv.addItem(new ItemStack(Material.SHIELD));
    }

    private static boolean chance(double p) { return ThreadLocalRandom.current().nextDouble() < p; }

    /** Player hit the bot's raised shield. Axes disable it. */
    void shieldHit(Material held) {
        world.playSound(bot.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1, 1);
        if (held.name().endsWith("_AXE")) { shieldDisabled = tick + 100; blocking = false; }
    }

    /** Consumes a bot totem if one is ready. */
    boolean popTotem() {
        if (botTotems <= 0 || tick < retotemAt) return false;
        botTotems--;
        retotemAt = tick + set.level.retotem;
        bot.setHealth(1);
        bot.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 900, 1));
        bot.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 1));
        bot.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 800, 0));
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bot.getLocation().add(0, 1, 0), 60, .5, 1, .5, .3);
        world.playSound(bot.getLocation(), Sound.ITEM_TOTEM_USE, 1, 1);
        return true;
    }

    void tick() {
        if (over || bot == null || bot.isDead()) return;
        tick++;
        Settings.Level lv = set.level;
        Location me = bot.getLocation(), them = player.getLocation();
        double dist = me.distance(them);
        bot.lookAt(player);
        inRange = dist <= 3.2 ? inRange + 1 : 0;
        Vector to = them.toVector().subtract(me.toVector()).setY(0);
        if (to.lengthSquared() < .01) to = new Vector(1, 0, 0);
        to.normalize();
        Vector side = new Vector(-to.getZ(), 0, to.getX());

        // defence: shield between own swings
        if (tick % Math.max(2, lv.reaction) == 0)
            blocking = set.shield && tick >= shieldDisabled && dist < 5 && chance(lv.block);

        // dodge incoming arrows
        if (tick % 2 == 0)
            for (Entity e : bot.getNearbyEntities(6, 3, 6))
                if (e instanceof Arrow a && a.getShooter() == player && !a.isOnGround() && chance(lv.dodge))
                    bot.setVelocity(side.clone().multiply(.6).setY(.2));

        heal(lv);

        if (set.pearl && tick >= nextPearl && dist > 12) {
            nextPearl = tick + 100 + lv.reaction * 8;
            Location dest = them.clone().subtract(to.clone().multiply(2.5));
            if (dest.getBlock().isPassable() && Math.abs(dest.getBlockX() - slot * SPACING) < RADIUS
                    && Math.abs(dest.getBlockZ()) < RADIUS) {
                bot.teleport(dest);
                world.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1);
            }
        }
        if (set.bow && dist > 8 && tick >= nextBow && bot.hasLineOfSight(player)) {
            nextBow = tick + lv.cooldown * 3;
            Vector aim = player.getEyeLocation().toVector().subtract(bot.getEyeLocation().toVector());
            aim.setY(aim.getY() + dist * dist * .008).normalize().multiply(2.6);
            double err = (1 - lv.hit) * .6;
            aim.add(Vector.getRandom().subtract(new Vector(.5, .5, .5)).multiply(err));
            bot.launchProjectile(Arrow.class, aim);
        }
        if (set.cobweb && tick >= nextWeb && dist < 5 && chance(lv.crit * .05)) {
            nextWeb = tick + 120;
            tempBlock(them.getBlock(), Material.COBWEB, 60);
        }
        if (set.mode == Settings.Mode.UHC && tick >= nextWeb && dist < 4 && chance(lv.crit * .02)) {
            nextWeb = tick + 160;
            tempBlock(them.getBlock(), Material.LAVA, 25);
        }
        if (set.mode == Settings.Mode.CRYSTAL && tick >= nextCrystal && dist < 6) crystal(lv, to);
        if (set.mode == Settings.Mode.MACE) mace(lv, dist, to);

        move(lv, dist, to, side);

        if (dist <= 3.2 && inRange >= lv.reaction && tick >= nextAttack && !leaping && bot.hasLineOfSight(player)) {
            // expert levels wait for the falling part of a jump to crit
            if (bot.isOnGround() && chance(lv.crit)) {
                bot.setVelocity(bot.getVelocity().setY(.42));
                nextAttack = tick + 8;
            } else attack(lv, to, !bot.isOnGround() && bot.getVelocity().getY() < 0);
        }
    }

    private void move(Settings.Level lv, double dist, Vector to, Vector side) {
        // let knockback play out; shorter on higher levels
        if (bot.getNoDamageTicks() > bot.getMaximumNoDamageTicks() - lv.stun || leaping) return;
        boolean retreat = bot.getHealth() < set.botHealth() * lv.heal && (set.gapple || set.healing);
        if (dist > 5 && !retreat) {
            bot.getPathfinder().moveTo(player, lv.speed);
            return;
        }
        bot.getPathfinder().stopPathfinding();
        if (!bot.isOnGround()) return;
        if (chance(.05)) strafeDir = -strafeDir;
        double forward = retreat ? -.28 : dist > 2.8 ? .22 * lv.speed : dist < 2 ? -.15 : 0;
        Vector v = to.clone().multiply(forward).add(side.clone().multiply(lv.strafe * strafeDir));
        bot.setVelocity(v.setY(bot.getVelocity().getY()));
    }

    private void attack(Settings.Level lv, Vector to, boolean falling) {
        nextAttack = tick + lv.cooldown;
        bot.swingMainHand();
        blocking = false;
        if (!chance(lv.hit)) return;
        double damage = switch (set.tierName()) { case "IRON" -> 6; case "DIAMOND" -> 7; default -> 8; };
        if (set.mode == Settings.Mode.AXE) damage += 2;
        if (set.mode == Settings.Mode.MACE) damage = 6;
        else if (set.sharpness > 0) damage += .5 * set.sharpness + .5;
        if (set.strength) damage += 6;
        if (falling) damage *= 1.5;
        if (set.mode == Settings.Mode.AXE && player.isBlocking()) {
            player.setCooldown(Material.SHIELD, 100);
            player.clearActiveItem();
            world.playSound(player.getLocation(), Sound.ITEM_SHIELD_BREAK, 1, 1);
        }
        boolean blocked = player.isBlocking();
        player.damage(damage, bot);
        // sprint-reset knockback for combos
        if (!blocked && !over && chance(lv.crit))
            player.setVelocity(to.clone().multiply(.55).setY(.36));
    }

    private void mace(Settings.Level lv, double dist, Vector to) {
        if (!leaping && tick >= nextLeap && bot.isOnGround() && dist < 8) {
            leaping = true;
            nextLeap = tick + 60 + lv.reaction * 5;
            bot.setVelocity(to.clone().multiply(dist / 25).setY(.9 + lv.crit * .4));
        } else if (leaping) {
            if (bot.getVelocity().getY() < 0) {
                // mid-air steering, better on higher levels
                Vector v = to.clone().multiply(Math.min(.4, dist / 10) * lv.hit);
                bot.setVelocity(v.setY(bot.getVelocity().getY()));
                double fall = bot.getFallDistance();
                if (dist <= 3.5 && fall > 1.5) {
                    leaping = false;
                    bot.swingMainHand();
                    if (!chance(lv.hit)) return;
                    double bonus = Math.min(fall, 3) * 4 + Math.max(0, Math.min(fall - 3, 5)) * 2
                            + Math.max(0, fall - 8) + fall * .5 * set.sharpness;
                    player.damage(6 + bonus, bot);
                    bot.setFallDistance(0);
                    bot.setVelocity(new Vector(0, .5, 0));
                    world.playSound(player.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 1, 1);
                    return;
                }
            }
            if (bot.isOnGround() && tick > nextLeap - 55 - lv.reaction * 5) leaping = false;
        }
    }

    private void crystal(Settings.Level lv, Vector to) {
        nextCrystal = tick + lv.cooldown * 3;
        Block base = player.getLocation().subtract(to.clone().multiply(1.6)).getBlock().getRelative(0, -1, 0);
        if (base.getY() < FLOOR) return;
        if (base.getType() != Material.OBSIDIAN && base.getType() != Material.BEDROCK) {
            if (!base.isPassable()) return;
            base.setType(Material.OBSIDIAN);
        }
        if (!base.getRelative(0, 1, 0).getType().isAir()) return;
        EnderCrystal c = world.spawn(base.getLocation().add(.5, 1, .5), EnderCrystal.class,
                e -> e.setShowingBottom(false));
        later(lv.reaction + 2, () -> {
            if (!c.isValid()) return; // player detonated it first
            Location l = c.getLocation();
            c.remove();
            world.createExplosion(l, 6f, false, true, bot);
        });
    }

    private void heal(Settings.Level lv) {
        if (tick < nextHeal || bot.getHealth() >= set.botHealth() * lv.heal) return;
        if (set.healing) {
            nextHeal = tick + 60 + lv.reaction * 4;
            bot.setHealth(Math.min(set.botHealth(), bot.getHealth() + 8));
            world.spawnParticle(Particle.HEART, bot.getLocation().add(0, 2, 0), 6, .4, .3, .4);
            world.playSound(bot.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 1, 1);
        } else if (set.gapple) {
            nextHeal = tick + 160 + lv.reaction * 4;
            bot.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_APPLE));
            nextAttack = tick + 32;
            later(32, () -> { // eating takes time, so it can be punished
                bot.getEquipment().setItemInMainHand(weapon());
                bot.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                bot.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 0));
            });
        }
    }

    private void tempBlock(Block b, Material m, int ticks) {
        if (!b.getType().isAir()) return;
        b.setType(m);
        later(ticks, () -> { if (b.getType() == m) b.setType(Material.AIR); });
    }

    private void later(int ticks, Runnable r) {
        Bukkit.getScheduler().runTaskLater(TrainingPlugin.instance, () -> {
            if (!over && bot != null && bot.isValid()) r.run();
        }, ticks);
    }
}
