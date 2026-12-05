package gg.cybercraft.elementalsmp.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class GuiHolder implements InventoryHolder {

    public enum GuiType {
        SELECT,
        MAIN,
        UPGRADE,
        SHOP,
        RECIPES,
        FORGE
    }

    private final GuiType type;
    private final boolean rerollMode;
    private Inventory inventory;

    public GuiHolder(GuiType type, boolean rerollMode) {
        this.type = type;
        this.rerollMode = rerollMode;
    }

    public GuiType getType() {
        return type;
    }

    public boolean isRerollMode() {
        return rerollMode;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
