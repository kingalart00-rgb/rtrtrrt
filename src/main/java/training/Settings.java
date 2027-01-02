/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.format.NamedTextColor
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.text.format.TextDecoration
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 */
package training;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

final class Settings
implements InventoryHolder {
    private static final int[] TOTEMS = new int[]{0, 1, 2, 4, 8};
    private static final int[] HEALTH = new int[]{20, 30, 40, 60, 100};
    private static final String[] TIERS = new String[]{"IRON", "DIAMOND", "NETHERITE"};
    Level level = Level.NORMAL;
    Mode mode = Mode.SWORD;
    int myTotems = 1;
    int botTotems = 1;
    int health = 0;
    int tier = 1;
    int protection = 4;
    int sharpness = 5;
    boolean blast;
    boolean shield = true;
    boolean gapple = true;
    boolean pearl;
    boolean cobweb;
    boolean bow;
    boolean healing;
    boolean swiftness;
    boolean strength;
    private final Inventory inv = Bukkit.createInventory((InventoryHolder)this, (int)54, (Component)Component.text((String)"\u2694 PvP Training", (TextColor)NamedTextColor.DARK_RED, (TextDecoration[])new TextDecoration[]{TextDecoration.BOLD}));

    Settings() {
    }

    public Inventory getInventory() {
        return this.inv;
    }

    int myTotemCount() {
        return TOTEMS[this.myTotems];
    }

    int botTotemCount() {
        return TOTEMS[this.botTotems];
    }

    int botHealth() {
        return HEALTH[this.health];
    }

    String tierName() {
        return TIERS[this.tier];
    }

    void draw() {
        ItemStack pane = Settings.item(Material.BLACK_STAINED_GLASS_PANE, " ", false);
        for (int i = 0; i < 54; ++i) {
            this.inv.setItem(i, pane);
        }
        Material[] wool = new Material[]{Material.LIME_WOOL, Material.YELLOW_WOOL, Material.ORANGE_WOOL, Material.RED_WOOL, Material.PURPLE_WOOL};
        for (Level level : Level.values()) {
            this.inv.setItem(2 + level.ordinal(), Settings.item(wool[level.ordinal()], "Difficulty: " + String.valueOf((Object)level), level == this.level));
        }
        for (Enum enum_ : Mode.values()) {
            this.inv.setItem(11 + enum_.ordinal(), Settings.item(((Mode)enum_).icon, String.valueOf(enum_) + " PvP", enum_ == this.mode));
        }
        this.inv.setItem(20, Settings.item(Material.TOTEM_OF_UNDYING, "Your totems: " + this.myTotemCount(), false));
        this.inv.setItem(22, Settings.item(Material.RED_DYE, "Bot health: " + this.botHealth(), false));
        this.inv.setItem(24, Settings.item(Material.TOTEM_OF_UNDYING, "Bot totems: " + this.botTotemCount(), false));
        this.inv.setItem(30, Settings.item(Material.valueOf((String)(this.tierName() + "_CHESTPLATE")), "Armor: " + this.tierName(), false));
        this.inv.setItem(31, Settings.item(Material.ENCHANTED_BOOK, "Protection: " + this.protection, false));
        this.inv.setItem(32, Settings.item(Material.GRINDSTONE, "Weapon level: " + this.sharpness, false));
        this.toggle(33, Material.TNT, "Blast Protection legs", this.blast);
        this.toggle(37, Material.SHIELD, "Shield", this.shield);
        this.toggle(38, Material.GOLDEN_APPLE, "Golden apples", this.gapple);
        this.toggle(39, Material.ENDER_PEARL, "Ender pearls", this.pearl);
        this.toggle(40, Material.COBWEB, "Cobwebs", this.cobweb);
        this.toggle(41, Material.BOW, "Bow", this.bow);
        this.toggle(42, Material.SPLASH_POTION, "Healing potions", this.healing);
        this.toggle(43, Material.SUGAR, "Speed potion", this.swiftness);
        this.toggle(44, Material.BLAZE_POWDER, "Strength potion", this.strength);
        this.inv.setItem(49, Settings.item(Material.EMERALD_BLOCK, "\u25b6 Start Training", true));
    }

    private void toggle(int slot, Material m, String name, boolean on) {
        this.inv.setItem(slot, Settings.item(m, name + ": " + (on ? "ON" : "OFF"), on));
    }

    private static ItemStack item(Material material, String name, boolean selected) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(meta -> {
            meta.displayName(Component.text((String)name, (TextColor)(selected ? NamedTextColor.GREEN : NamedTextColor.GRAY)).decoration(TextDecoration.ITALIC, false));
            if (!name.isBlank()) {
                meta.lore(List.of(Component.text((String)"Left / Right click", (TextColor)NamedTextColor.DARK_GRAY)));
            }
            if (selected) {
                meta.setEnchantmentGlintOverride(Boolean.valueOf(true));
            }
        });
        return stack;
    }

    private static int cycle(int value, int size, int step) {
        return Math.floorMod(value + step, size);
    }

    boolean click(int slot, int step) {
        if (slot >= 2 && slot <= 6) {
            this.level = Level.values()[slot - 2];
        } else if (slot >= 11 && slot <= 15) {
            this.mode = Mode.values()[slot - 11];
        } else {
            switch (slot) {
                case 20: {
                    this.myTotems = Settings.cycle(this.myTotems, TOTEMS.length, step);
                    break;
                }
                case 22: {
                    this.health = Settings.cycle(this.health, HEALTH.length, step);
                    break;
                }
                case 24: {
                    this.botTotems = Settings.cycle(this.botTotems, TOTEMS.length, step);
                    break;
                }
                case 30: {
                    this.tier = Settings.cycle(this.tier, TIERS.length, step);
                    break;
                }
                case 31: {
                    this.protection = Settings.cycle(this.protection, 5, step);
                    break;
                }
                case 32: {
                    this.sharpness = Settings.cycle(this.sharpness, 6, step);
                    break;
                }
                case 33: {
                    this.blast = !this.blast;
                    break;
                }
                case 37: {
                    this.shield = !this.shield;
                    break;
                }
                case 38: {
                    this.gapple = !this.gapple;
                    break;
                }
                case 39: {
                    this.pearl = !this.pearl;
                    break;
                }
                case 40: {
                    this.cobweb = !this.cobweb;
                    break;
                }
                case 41: {
                    this.bow = !this.bow;
                    break;
                }
                case 42: {
                    this.healing = !this.healing;
                    break;
                }
                case 43: {
                    this.swiftness = !this.swiftness;
                    break;
                }
                case 44: {
                    this.strength = !this.strength;
                    break;
                }
                case 49: {
                    return true;
                }
            }
        }
        this.draw();
        return false;
    }

    static enum Level {
        EASY(16, 24, 0.6, 0.0, 0.0, 0.0, 0.0, 0.2, 60, 1.0, 10),
        NORMAL(11, 19, 0.75, 0.15, 0.12, 0.15, 0.05, 0.35, 40, 1.1, 8),
        HARD(7, 15, 0.85, 0.35, 0.2, 0.35, 0.15, 0.45, 24, 1.22, 6),
        EXPERT(4, 13, 0.93, 0.6, 0.26, 0.55, 0.3, 0.55, 12, 1.32, 4),
        INSANE(2, 11, 0.99, 0.85, 0.32, 0.75, 0.5, 0.65, 4, 1.42, 2);

        final int reaction;
        final int cooldown;
        final int retotem;
        final int stun;
        final double hit;
        final double crit;
        final double strafe;
        final double block;
        final double dodge;
        final double heal;
        final double speed;

        private Level(int reaction, int cooldown, double hit, double crit, double strafe, double block, double dodge, double heal, int retotem, double speed, int stun) {
            this.reaction = reaction;
            this.cooldown = cooldown;
            this.hit = hit;
            this.crit = crit;
            this.strafe = strafe;
            this.block = block;
            this.dodge = dodge;
            this.heal = heal;
            this.retotem = retotem;
            this.speed = speed;
            this.stun = stun;
        }
    }

    static enum Mode {
        SWORD(Material.DIAMOND_SWORD),
        AXE(Material.DIAMOND_AXE),
        MACE(Material.MACE),
        CRYSTAL(Material.END_CRYSTAL),
        UHC(Material.GOLDEN_APPLE);

        final Material icon;

        private Mode(Material icon) {
            this.icon = icon;
        }
    }
}
