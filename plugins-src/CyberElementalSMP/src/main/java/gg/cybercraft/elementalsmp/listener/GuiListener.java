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
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Random;
import java.util.UUID;

public final class GuiListener implements Listener {

    private final ElementalSmpPlugin plugin;
    private final Random random = new Random();
    private static final Element[] BASE_ELEMENTS = {
            Element.FIRE, Element.WATER, Element.EARTH, Element.AIR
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
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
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
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        if (holder.getType() == GuiHolder.GuiType.SELECT && !holder.isRerollMode()) {
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            if (!data.hasElement() && plugin.isEnabledWorld(player.getWorld())) {
                plugin.sendPrefixed(player, plugin.getConfig().getString("messages.closed-without-select",
                        "&eReminder: Run &f/element &eto choose your Element before jumping into &dThe Elemental Drop&e!"));
            }
        }
    }

    private void handleSelectClick(Player player, GuiHolder holder, int slot) {
        if (slot == 36) {
            player.closeInventory();
            Bukkit.dispatchCommand(player, "lobby");
            return;
        }
        if (slot == 40) {
            plugin.getElementGui().openRecipesGui(player);
            return;
        }
        Element chosen;
        if (slot == 4) {
            chosen = BASE_ELEMENTS[random.nextInt(BASE_ELEMENTS.length)];
        } else {
            chosen = switch (slot) {
                case 10 -> Element.FIRE;
                case 12 -> Element.WATER;
                case 14 -> Element.EARTH;
                case 16 -> Element.AIR;
                case 28 -> Element.LIGHTNING;
                case 30 -> Element.ICE;
                case 32 -> Element.LIGHT;
                case 34 -> Element.SHADOW;
                default -> null;
            };
        }
        if (chosen == null) {
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (!data.hasUnlocked(chosen)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            plugin.sendPrefixed(player, chosen.getColoredName() + " &cis locked! See &f/element recipes &cor master all 4 base elements.");
            return;
        }
        if (chosen == Element.SHADOW && plugin.getConfig().getBoolean("shadow.unique-one-of-one", true)) {
            UUID other = plugin.getDataManager().findShadowHolderExcept(player.getUniqueId());
            if (other != null) {
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                String holderName = Bukkit.getOfflinePlayer(other).getName();
                plugin.sendPrefixed(player, "&5Shadow &cis the One-of-One Ultimate Element, held by &f"
                        + (holderName != null ? holderName : "another player") + "&c!");
                return;
            }
        }

        if (holder.isRerollMode()) {
            if (!plugin.getElementGui().consumeOneToken(player, data)) {
                plugin.sendPrefixed(player, "&cYou no longer have an Elemental Swapper!");
                player.closeInventory();
                return;
            }
            if (plugin.getConfig().getBoolean("reroll.reset-level-on-reroll", true)) {
                data.setLevel(1);
            }
        } else if (data.hasElement()) {
            plugin.sendPrefixed(player, "&cYou already chose an element! Craft or buy an Elemental Swapper.");
            player.closeInventory();
            return;
        }

        plugin.getAbilityService().clearPassives(player);
        plugin.getCooldownManager().clear(player.getUniqueId());
        data.setElement(chosen);
        data.setMana(plugin.getAbilityService().getMaxMana(player, data));
        plugin.getDataManager().saveAsync();

        player.closeInventory();
        plugin.getAbilityService().applyPassives(player, data);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.15f);

        plugin.sendPrefixed(player, "&aYou bonded with " + chosen.getColoredName()
                + "&a! &7Jump into &dThe Elemental Drop &7pit at the center of Sky Temple to begin Survival!");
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
            case 25 -> plugin.getElementGui().openRecipesGui(player);
            case 31 -> {
                int totalTokens = plugin.getItemManager().countCustomItems(player, ItemManager.ID_REROLL) + data.getRerollTokens();
                if (totalTokens <= 0) {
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

    private void handleUpgradeClick(Player player, int slot, boolean useEssence) {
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

        if (useEssence) {
            if (!plugin.getItemManager().consumeCustomItems(player, ItemManager.ID_CORE_FRAGMENT, 1)) {
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                plugin.sendPrefixed(player, "&cYou need &61x Elemental Essence &c(right-click in hand or here)!");
                return;
            }
            applyTierUpgrade(player, data, targetTier, "&61x Elemental Essence");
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
            plugin.sendPrefixed(player, "&cNeed &f" + plugin.formatMoney(cost) + " &c(or Right-Click with 1x Elemental Essence)!");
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
        if (data.hasMasteredAllBase() && !data.hasUnlocked(Element.SHADOW)) {
            data.unlockElement(Element.SHADOW);
            plugin.sendPrefixed(player, "&5&l★ ALL 4 BASE ELEMENTS MASTERED! SECRET SHADOW ELEMENT UNLOCKED! ★");
        }
        plugin.getDataManager().saveAsync();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.25f);
        plugin.sendPrefixed(player, "&aUpgraded to &eTier " + targetTier + " &ausing " + paidWith + "&a!");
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
                : plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);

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
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
            plugin.sendPrefixed(player, "&dPurchased &f1x Elemental Swapper &dfor &a" + plugin.formatMoney(price) + "&d!");
            plugin.getElementGui().openShopGui(player);
        } else {
            PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
            data.setRerollTokens(data.getRerollTokens() + 1);
            plugin.getDataManager().saveAsync();
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0f, 1.1f);
            plugin.getElementGui().openSelectGui(player, true);
        }
    }

    private void giveItem(Player player, ItemStack item) {
        var leftover = player.getInventory().addItem(item);
        for (ItemStack rem : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rem);
        }
    }
}
