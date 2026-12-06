package gg.cybercraft.elementalsmp.listener;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.gui.GuiHolder;
import gg.cybercraft.elementalsmp.manager.ItemManager;
import gg.cybercraft.elementalsmp.model.Element;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class GuiListener implements Listener {

    private final ElementalSmpPlugin plugin;
    private final Random random = new Random();
    private static final Element[] STARTER_ELEMENTS = {
            Element.FIRE, Element.WATER, Element.EARTH, Element.AIR, Element.LIGHTNING, Element.ICE
    };

    public GuiListener(ElementalSmpPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryHolder topHolder = event.getView().getTopInventory().getHolder();
        if (!(topHolder instanceof GuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null
                || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }

        int slot = event.getRawSlot();
        switch (holder.getType()) {
            case SELECT -> handleSelectClick(player, holder, slot);
            case MAIN -> handleMainClick(player, slot);
            case UPGRADE -> handleUpgradeClick(player, slot, event.isRightClick());
            case SHOP -> handleShopClick(player, slot);
            case RECIPES -> {
                if (slot == 40) {
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
                    plugin.getElementGui().openMainGui(player);
                }
            }
            case FORGE -> handleForgeClick(player, slot);
        }
    }

    private void handleSelectClick(Player player, GuiHolder holder, int slot) {
        if (slot == 36) {
            player.closeInventory();
            player.performCommand("lobby");
            return;
        }
        if (slot == 40) {
            plugin.getElementGui().openRecipesGui(player);
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (holder.isRerollMode()) {
            if (slot != 4) {
                return;
            }
            if (!plugin.getElementGui().consumeOneToken(player, data)) {
                plugin.sendPrefixed(player, "&cYou need a &bReroll Scroll &cto reroll your element!");
                player.closeInventory();
                return;
            }
            Element current = data.getElement();
            List<Element> pool = new ArrayList<>();
            for (Element candidate : STARTER_ELEMENTS) {
                if (candidate != current) pool.add(candidate);
            }
            Element rolled = pool.get(random.nextInt(pool.size()));
            boolean keepTier = !plugin.getConfig().getBoolean("reroll.reset-level-on-reroll", false);
            int savedTier = keepTier ? data.getLevel() : 1;

            plugin.getAbilityService().clearPassives(player);
            plugin.getCooldownManager().clear(player.getUniqueId());
            data.setElement(rolled);
            data.setLevel(savedTier);
            data.setMana(plugin.getAbilityService().getMaxMana(player, data));
            plugin.getDataManager().saveAsync();

            player.closeInventory();
            plugin.getItemManager().syncRelicInInventory(player, rolled, data.getLevel());
            plugin.getAbilityService().applyPassives(player, data);
            plugin.getAbilityService().spawnScrollRitualVfx(player.getLocation());
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
            plugin.sendPrefixed(player, "&bReroll Scroll &8» &aYou bonded with " + rolled.getColoredName()
                    + " &8(&eTier " + data.getLevel() + " Core preserved&8)&a!");
            return;
        }

        if (!data.hasElement()) {
            Element chosen = switch (slot) {
                case 4 -> STARTER_ELEMENTS[random.nextInt(STARTER_ELEMENTS.length)];
                case 10 -> Element.FIRE;
                case 11 -> Element.WATER;
                case 12 -> Element.EARTH;
                case 14 -> Element.AIR;
                case 15 -> Element.LIGHTNING;
                case 16 -> Element.ICE;
                default -> null;
            };
            if (chosen == null) {
                return;
            }
            data.setElement(chosen);
            data.setLevel(1);
            if (!data.isGraceInitialized()) {
                data.setGraceInitialized(true);
                long graceSecs = plugin.getConfig().getLong("grace-period-seconds", 172800L);
                if (graceSecs > 0L) {
                    data.setGraceUntilMillis(System.currentTimeMillis() + (graceSecs * 1000L));
                }
            }
            data.setMana(plugin.getAbilityService().getMaxMana(player, data));
            plugin.getDataManager().saveAsync();

            player.closeInventory();
            plugin.getItemManager().syncRelicInInventory(player, chosen, 1);
            plugin.getAbilityService().applyPassives(player, data);
            plugin.getAbilityService().spawnElementBondVfx(player.getLocation(), chosen);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.15f);
            player.showTitle(net.kyori.adventure.title.Title.title(
                    plugin.color(chosen.getColoredName() + " &8[&eTier 1&8]"),
                    plugin.color("&aStarter Element Chosen! &748h Grace Active &8• &fWalk South Portal"),
                    net.kyori.adventure.title.Title.Times.times(
                            java.time.Duration.ofMillis(150),
                            java.time.Duration.ofSeconds(3),
                            java.time.Duration.ofMillis(400))));
            plugin.sendPrefixed(player, "&aBonded with " + chosen.getColoredName()
                    + " &8(&eTier 1&8)! &7Passive: &e" + chosen.getPassiveName()
                    + " &8| &7Hub: &b/element &8| &7Wilderness: &d/element rtp");
            return;
        }

        if (slot == 4 || (slot >= 10 && slot <= 16)) {
            player.closeInventory();
            plugin.getElementGui().openMainGui(player);
        }
    }

    private void handleMainClick(Player player, int slot) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        switch (slot) {
            case 19 -> { player.closeInventory(); plugin.getAbilityService().activateSkill(player, data, 1); }
            case 20 -> { player.closeInventory(); plugin.getAbilityService().activateSkill(player, data, 2); }
            case 21 -> { player.closeInventory(); plugin.getAbilityService().activateSkill(player, data, 3); }
            case 23 -> plugin.getElementGui().openUpgradeGui(player);
            case 24 -> plugin.getElementGui().openShopGui(player);
            case 25 -> plugin.getElementGui().openForgeGui(player);
            case 34 -> plugin.getElementGui().openRecipesGui(player);
            case 31 -> {
                int scrolls = plugin.getItemManager().countCustomItems(player, ItemManager.ID_REROLL) + data.getRerollTokens();
                if (scrolls <= 0) {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                    plugin.getElementGui().openShopGui(player);
                    return;
                }
                plugin.getElementGui().openSelectGui(player, true);
            }
            case 36 -> {
                player.closeInventory();
                Bukkit.dispatchCommand(player, "lobby");
            }
            case 39 -> {
                player.closeInventory();
                Bukkit.dispatchCommand(player, "element quests");
            }
            case 41 -> {
                player.closeInventory();
                Bukkit.dispatchCommand(player, "element guide");
            }
            default -> { }
        }
    }

    private void handleUpgradeClick(Player player, int slot, boolean payWithMoney) {
        if (slot == 22) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
            plugin.getElementGui().openMainGui(player);
            return;
        }
        int targetTier = switch (slot) {
            case 13 -> 2;
            case 15 -> 3;
            default -> -1;
        };
        if (targetTier == -1) {
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        int current = data.getLevel();
        if (current >= targetTier) {
            plugin.sendPrefixed(player, "&aYou already unlocked Tier " + targetTier + "!");
            return;
        }
        if (current + 1 != targetTier) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, "&cYou must unlock Tier " + (targetTier - 1) + " first!");
            return;
        }

        if (!payWithMoney) {
            if (!plugin.getItemManager().consumeCustomItems(player, ItemManager.ID_CORE_FRAGMENT, 1)) {
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                plugin.sendPrefixed(player, "&cYou need &61x Elemental Core &c(or Right-Click to buy with Coins)!");
                return;
            }
            applyTierUpgrade(player, data, targetTier, "&61x Elemental Core");
            return;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            plugin.sendPrefixed(player, "&cVault economy unavailable.");
            return;
        }
        double cost = plugin.getUpgradeCost(targetTier);
        if (!econ.has(player, cost)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, "&cNeed &f" + plugin.formatMoney(cost) + " &c(or Left-Click with 1x Elemental Core)!");
            return;
        }
        EconomyResponse resp = econ.withdrawPlayer(player, cost);
        if (!resp.transactionSuccess()) {
            plugin.sendPrefixed(player, "&cPayment failed: " + resp.errorMessage);
            return;
        }
        applyTierUpgrade(player, data, targetTier, plugin.formatMoney(cost));
    }

    private void applyTierUpgrade(Player player, PlayerData data, int targetTier, String paidWith) {
        data.setLevel(targetTier);
        data.setMana(plugin.getAbilityService().getMaxMana(player, data));
        plugin.getItemManager().syncRelicInInventory(player, data.getElement(), targetTier);
        plugin.getDataManager().saveAsync();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.25f);
        plugin.sendPrefixed(player, "&aUpgraded to &eTier " + targetTier + " Core &ausing " + paidWith + "&a!");
        plugin.getElementGui().openUpgradeGui(player);
    }

    private void handleShopClick(Player player, int slot) {
        if (slot == 22) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
            plugin.getElementGui().openMainGui(player);
            return;
        }
        if (slot != 11 && slot != 13 && slot != 15) {
            return;
        }
        Economy econ = plugin.getEconomy();
        if (econ == null) {
            plugin.sendPrefixed(player, "&cVault economy unavailable.");
            return;
        }
        double price = (slot == 13)
                ? plugin.getConfig().getDouble("economy.mana-crystal-price", 2500.0)
                : plugin.getConfig().getDouble("economy.reroll-token-price", 25000.0);
        if (!econ.has(player, price)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, "&cYou need &f" + plugin.formatMoney(price) + " &cfor that!");
            return;
        }
        EconomyResponse resp = econ.withdrawPlayer(player, price);
        if (!resp.transactionSuccess()) {
            plugin.sendPrefixed(player, "&cPayment failed: " + resp.errorMessage);
            return;
        }

        if (slot == 13) {
            giveItem(player, plugin.getItemManager().createItem(ItemManager.ID_MANA_CRYSTAL, 2));
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.3f);
            plugin.sendPrefixed(player, "&bPurchased &f2x Mana Crystals &bfor &a" + plugin.formatMoney(price) + "&b!");
            plugin.getElementGui().openShopGui(player);
        } else if (slot == 11) {
            giveItem(player, plugin.getItemManager().createItem(ItemManager.ID_REROLL, 1));
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.3f);
            plugin.sendPrefixed(player, "&bPurchased &f1x Reroll Scroll &bfor &a" + plugin.formatMoney(price) + "&b!");
            plugin.getElementGui().openShopGui(player);
        } else {
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            data.setRerollTokens(data.getRerollTokens() + 1);
            plugin.getDataManager().saveAsync();
            plugin.getElementGui().openSelectGui(player, true);
        }
    }

    private void handleForgeClick(Player player, int slot) {
        if (slot == 31) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.0f);
            plugin.getElementGui().openMainGui(player);
            return;
        }
        record ForgeRecipe(String itemId, int cores, double price) {}
        ForgeRecipe recipe = switch (slot) {
            case 10 -> new ForgeRecipe(ItemManager.ID_WEAPON_INFERNO, 2, 40000);
            case 11 -> new ForgeRecipe(ItemManager.ID_WEAPON_TIDAL, 2, 40000);
            case 12 -> new ForgeRecipe(ItemManager.ID_WEAPON_TECTONIC, 2, 45000);
            case 13 -> new ForgeRecipe(ItemManager.ID_WEAPON_STORM, 2, 40000);
            case 14 -> new ForgeRecipe(ItemManager.ID_WEAPON_VOID, 2, 45000);
            case 15 -> new ForgeRecipe(ItemManager.ID_NATURE_CORE, 2, 30000);
            case 16 -> new ForgeRecipe(ItemManager.ID_TALISMAN, 1, 20000);
            case 20 -> new ForgeRecipe(ItemManager.ID_STORM_CORE, 2, 25000);
            case 21 -> new ForgeRecipe(ItemManager.ID_FROST_CORE, 2, 25000);
            default -> null;
        };
        if (recipe == null) return;

        int haveCores = plugin.getItemManager().countCustomItems(player, ItemManager.ID_CORE_FRAGMENT);
        if (haveCores < recipe.cores()) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, "&cNeed &6" + recipe.cores() + "x Elemental Cores &c(have " + haveCores + ")!");
            return;
        }
        Economy econ = plugin.getEconomy();
        if (econ == null || !econ.has(player, recipe.price())) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, "&cNeed &a" + plugin.formatMoney(recipe.price()) + " &cto forge this!");
            return;
        }
        if (!plugin.getItemManager().consumeCustomItems(player, ItemManager.ID_CORE_FRAGMENT, recipe.cores())) return;
        EconomyResponse resp = econ.withdrawPlayer(player, recipe.price());
        if (!resp.transactionSuccess()) {
            giveItem(player, plugin.getItemManager().createItem(ItemManager.ID_CORE_FRAGMENT, recipe.cores()));
            plugin.sendPrefixed(player, "&cPayment failed: " + resp.errorMessage);
            return;
        }
        giveItem(player, plugin.getItemManager().createItem(recipe.itemId(), 1));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.15f);
        plugin.sendPrefixed(player, "&6&l⚒ FORGED! &aCrafted your Mythic Elemental gear!");
        plugin.getElementGui().openForgeGui(player);
    }

    private void giveItem(Player player, ItemStack stack) {
        var leftover = player.getInventory().addItem(stack);
        for (ItemStack rem : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
    }
}
