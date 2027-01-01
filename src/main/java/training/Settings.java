package training;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import java.util.List;

/** Per-player options, drawn as the menu itself. */
final class Settings implements InventoryHolder {
    enum Level {
        // reaction, cooldown, hit, crit, strafe, block, dodge, heal below, retotem, speed, knockback stun
        EASY(16, 24, .60, .00, .00, .00, .00, .20, 60, 1.00, 10),
        NORMAL(11, 19, .75, .15, .12, .15, .05, .35, 40, 1.10, 8),
        HARD(7, 15, .85, .35, .20, .35, .15, .45, 24, 1.22, 6),
        EXPERT(4, 13, .93, .60, .26, .55, .30, .55, 12, 1.32, 4),
        INSANE(2, 11, .99, .85, .32, .75, .50, .65, 4, 1.42, 2);

        final int reaction, cooldown, retotem, stun;
        final double hit, crit, strafe, block, dodge, heal, speed;

        Level(int reaction, int cooldown, double hit, double crit, double strafe, double block,
              double dodge, double heal, int retotem, double speed, int stun) {
            this.reaction = reaction; this.cooldown = cooldown; this.hit = hit; this.crit = crit;
            this.strafe = strafe; this.block = block; this.dodge = dodge; this.heal = heal;
            this.retotem = retotem; this.speed = speed; this.stun = stun;
        }
    }

    enum Mode {
        SWORD(Material.DIAMOND_SWORD), AXE(Material.DIAMOND_AXE), MACE(Material.MACE),
        CRYSTAL(Material.END_CRYSTAL), UHC(Material.GOLDEN_APPLE);
        final Material icon;
        Mode(Material icon) { this.icon = icon; }
    }

    private static final int[] TOTEMS = {0, 1, 2, 4, 8};
    private static final int[] HEALTH = {20, 30, 40, 60, 100};
    private static final String[] TIERS = {"IRON", "DIAMOND", "NETHERITE"};

    Level level = Level.NORMAL;
    Mode mode = Mode.SWORD;
    int myTotems = 1, botTotems = 1, health = 0, tier = 1, protection = 4, sharpness = 5;
    boolean blast, shield = true, gapple = true, pearl, cobweb, bow, healing, swiftness, strength;
    private final Inventory inv = Bukkit.createInventory(this, 54,
            Component.text("⚔ PvP Training", NamedTextColor.DARK_RED, TextDecoration.BOLD));

    @Override public Inventory getInventory() { return inv; }

    int myTotemCount() { return TOTEMS[myTotems]; }
    int botTotemCount() { return TOTEMS[botTotems]; }
    int botHealth() { return HEALTH[health]; }
    String tierName() { return TIERS[tier]; }

    void draw() {
        ItemStack pane = item(Material.BLACK_STAINED_GLASS_PANE, " ", false);
        for (int i = 0; i < 54; i++) inv.setItem(i, pane);
        Material[] wool = {Material.LIME_WOOL, Material.YELLOW_WOOL, Material.ORANGE_WOOL,
                Material.RED_WOOL, Material.PURPLE_WOOL};
        for (Level l : Level.values())
            inv.setItem(2 + l.ordinal(), item(wool[l.ordinal()], "Difficulty: " + l, l == level));
        for (Mode m : Mode.values())
            inv.setItem(11 + m.ordinal(), item(m.icon, m + " PvP", m == mode));
        inv.setItem(20, item(Material.TOTEM_OF_UNDYING, "Your totems: " + myTotemCount(), false));
        inv.setItem(22, item(Material.RED_DYE, "Bot health: " + botHealth(), false));
        inv.setItem(24, item(Material.TOTEM_OF_UNDYING, "Bot totems: " + botTotemCount(), false));
        inv.setItem(30, item(Material.valueOf(tierName() + "_CHESTPLATE"), "Armor: " + tierName(), false));
        inv.setItem(31, item(Material.ENCHANTED_BOOK, "Protection: " + protection, false));
        inv.setItem(32, item(Material.GRINDSTONE, "Weapon level: " + sharpness, false));
        toggle(33, Material.TNT, "Blast Protection legs", blast);
        toggle(37, Material.SHIELD, "Shield", shield);
        toggle(38, Material.GOLDEN_APPLE, "Golden apples", gapple);
        toggle(39, Material.ENDER_PEARL, "Ender pearls", pearl);
        toggle(40, Material.COBWEB, "Cobwebs", cobweb);
        toggle(41, Material.BOW, "Bow", bow);
        toggle(42, Material.SPLASH_POTION, "Healing potions", healing);
        toggle(43, Material.SUGAR, "Speed potion", swiftness);
        toggle(44, Material.BLAZE_POWDER, "Strength potion", strength);
        inv.setItem(49, item(Material.EMERALD_BLOCK, "▶ Start Training", true));
    }

    private void toggle(int slot, Material m, String name, boolean on) {
        inv.setItem(slot, item(m, name + ": " + (on ? "ON" : "OFF"), on));
    }

    private static ItemStack item(Material material, String name, boolean selected) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(meta -> {
            meta.displayName(Component.text(name, selected ? NamedTextColor.GREEN : NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            if (!name.isBlank()) meta.lore(List.of(Component.text("Left / Right click", NamedTextColor.DARK_GRAY)));
            if (selected) meta.setEnchantmentGlintOverride(true);
        });
        return stack;
    }

    private static int cycle(int value, int size, int step) { return Math.floorMod(value + step, size); }

    /** Returns true when Start was clicked. */
    boolean click(int slot, int step) {
        if (slot >= 2 && slot <= 6) level = Level.values()[slot - 2];
        else if (slot >= 11 && slot <= 15) mode = Mode.values()[slot - 11];
        else switch (slot) {
            case 20 -> myTotems = cycle(myTotems, TOTEMS.length, step);
            case 22 -> health = cycle(health, HEALTH.length, step);
            case 24 -> botTotems = cycle(botTotems, TOTEMS.length, step);
            case 30 -> tier = cycle(tier, TIERS.length, step);
            case 31 -> protection = cycle(protection, 5, step);
            case 32 -> sharpness = cycle(sharpness, 6, step);
            case 33 -> blast = !blast;
            case 37 -> shield = !shield;
            case 38 -> gapple = !gapple;
            case 39 -> pearl = !pearl;
            case 40 -> cobweb = !cobweb;
            case 41 -> bow = !bow;
            case 42 -> healing = !healing;
            case 43 -> swiftness = !swiftness;
            case 44 -> strength = !strength;
            case 49 -> { return true; }
            default -> { }
        }
        draw();
        return false;
    }
}
