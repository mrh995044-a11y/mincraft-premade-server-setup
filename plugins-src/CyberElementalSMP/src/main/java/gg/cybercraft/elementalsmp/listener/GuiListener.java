package gg.cybercraft.elementalsmp.listener;

import gg.cybercraft.elementalsmp.ElementalSmpPlugin;
import gg.cybercraft.elementalsmp.data.PlayerData;
import gg.cybercraft.elementalsmp.gui.GuiHolder;
import gg.cybercraft.elementalsmp.model.Element;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class GuiListener implements Listener {

    private final ElementalSmpPlugin plugin;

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
            case UPGRADE -> handleUpgradeClick(player, slot);
            case SHOP -> handleShopClick(player, slot);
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
                        "&eReminder: Run &f/element &eto choose your Element!"));
            }
        }
    }

    private void handleSelectClick(Player player, GuiHolder holder, int slot) {
        Element chosen = switch (slot) {
            case 10 -> Element.FIRE;
            case 12 -> Element.WATER;
            case 14 -> Element.EARTH;
            case 16 -> Element.AIR;
            default -> null;
        };
        if (chosen == null) {
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (holder.isRerollMode()) {
            if (!plugin.getElementGui().consumeOneToken(player, data)) {
                plugin.sendPrefixed(player, "&cYou no longer have a Reroll Token!");
                player.closeInventory();
                return;
            }
            if (plugin.getConfig().getBoolean("reroll.reset-level-on-reroll", true)) {
                data.setLevel(1);
            }
        } else if (data.hasElement()) {
            plugin.sendPrefixed(player, "&cYou already chose an element! Use a Reroll Token from &f/element shop&c.");
            player.closeInventory();
            return;
        }

        plugin.getAbilityService().clearPassives(player);
        plugin.getCooldownManager().clear(player.getUniqueId());
        data.setElement(chosen);
        plugin.getDataManager().saveAsync();

        player.closeInventory();
        plugin.getAbilityService().applyPassives(player, data);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.15F);

        String msg = plugin.getConfig().getString("messages.element-selected",
                "&aYou have chosen the %element% &aelement!")
                .replace("%element%", chosen.getColoredName());
        plugin.sendPrefixed(player, msg);
    }

    private void handleMainClick(Player player, int slot) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.0F);
        switch (slot) {
            case 13 -> plugin.getElementGui().openUpgradeGui(player);
            case 15 -> plugin.getElementGui().openShopGui(player);
            case 22 -> {
                PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
                int totalTokens = plugin.getElementGui().countHeldTokens(player) + data.getRerollTokens();
                if (totalTokens <= 0) {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8F, 1.0F);
                    plugin.getElementGui().openShopGui(player);
                    return;
                }
                plugin.getElementGui().openSelectGui(player, true);
            }
            default -> {
            }
        }
    }

    private void handleUpgradeClick(Player player, int slot) {
        if (slot == 22) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.0F);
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
            plugin.sendPrefixed(player, "&aYou already unlocked Level " + targetTier + "!");
            return;
        }
        if (current + 1 != targetTier) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8F, 1.0F);
            plugin.sendPrefixed(player, "&cYou must unlock Level " + (targetTier - 1) + " first!");
            return;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            plugin.sendPrefixed(player, "&cVault economy provider unavailable.");
            return;
        }

        double cost = plugin.getUpgradeCost(targetTier);
        if (!econ.has(player, cost)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8F, 1.0F);
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.not-enough-money",
                    "&cYou need &f%cost% &cfor that!")
                    .replace("%cost%", plugin.formatMoney(cost)));
            return;
        }

        EconomyResponse resp = econ.withdrawPlayer(player, cost);
        if (!resp.transactionSuccess()) {
            plugin.sendPrefixed(player, "&cPayment failed: " + resp.errorMessage);
            return;
        }

        data.setLevel(targetTier);
        plugin.getDataManager().saveAsync();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.25F);
        plugin.sendPrefixed(player, plugin.getConfig().getString("messages.upgraded",
                "&aUpgraded your Element to &eLevel %level% &afor &f%cost%&a!")
                .replace("%level%", String.valueOf(targetTier))
                .replace("%cost%", plugin.formatMoney(cost)));
        plugin.getElementGui().openUpgradeGui(player);
    }

    private void handleShopClick(Player player, int slot) {
        if (slot == 22) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.0F);
            plugin.getElementGui().openMainGui(player);
            return;
        }
        if (slot != 11 && slot != 15) {
            return;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            plugin.sendPrefixed(player, "&cVault economy provider unavailable.");
            return;
        }

        double price = plugin.getConfig().getDouble("economy.reroll-token-price", 15000.0);
        if (!econ.has(player, price)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8F, 1.0F);
            plugin.sendPrefixed(player, plugin.getConfig().getString("messages.not-enough-money",
                    "&cYou need &f%cost% &cfor that!")
                    .replace("%cost%", plugin.formatMoney(price)));
            return;
        }

        EconomyResponse resp = econ.withdrawPlayer(player, price);
        if (!resp.transactionSuccess()) {
            plugin.sendPrefixed(player, "&cPayment failed: " + resp.errorMessage);
            return;
        }

        PlayerData data = plugin.getDataManager().getOrCreate(player.getUniqueId());
        if (slot == 11) {
            ItemStack token = plugin.getElementGui().createRerollToken(1);
            var leftover = player.getInventory().addItem(token);
            if (!leftover.isEmpty()) {
                data.setRerollTokens(data.getRerollTokens() + 1);
                plugin.getDataManager().saveAsync();
                plugin.sendPrefixed(player, "&aInventory full — stored your Reroll Token safely in &f/element&a!");
            } else {
                plugin.sendPrefixed(player, plugin.getConfig().getString("messages.token-bought",
                        "&aPurchased an &dElement Reroll Token &afor &f%cost%&a!")
                        .replace("%cost%", plugin.formatMoney(price)));
            }
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.1F);
            plugin.getElementGui().openShopGui(player);
        } else {
            // Store token safely before opening selection so Esc never wastes money
            data.setRerollTokens(data.getRerollTokens() + 1);
            plugin.getDataManager().saveAsync();
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.1F);
            plugin.getElementGui().openSelectGui(player, true);
        }
    }
}
