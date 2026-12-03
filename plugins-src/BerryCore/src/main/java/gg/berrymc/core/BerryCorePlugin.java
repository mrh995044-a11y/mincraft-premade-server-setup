package gg.berrymc.core;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.milkbowl.vault.chat.Chat;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class BerryCorePlugin extends JavaPlugin {

    private Economy economy;
    private Chat vaultChat;
    private AuthManager authManager;
    private ScoreboardManager scoreboardManager;
    private AirdropManager airdropManager;
    private PerkManager perkManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        setupVault();
        this.authManager = new AuthManager(this);
        this.perkManager = new PerkManager(this);
        this.scoreboardManager = new ScoreboardManager(this, perkManager);
        this.airdropManager = new AirdropManager(this);

        getServer().getPluginManager().registerEvents(authManager, this);
        getServer().getPluginManager().registerEvents(perkManager, this);
        getServer().getPluginManager().registerEvents(scoreboardManager, this);

        NextCommand nextCmd = new NextCommand(this);
        Objects.requireNonNull(getCommand("next")).setExecutor(nextCmd);
        Objects.requireNonNull(getCommand("register")).setExecutor(authManager);
        Objects.requireNonNull(getCommand("login")).setExecutor(authManager);
        Objects.requireNonNull(getCommand("dance")).setExecutor(perkManager);
        Objects.requireNonNull(getCommand("chatcolor")).setExecutor(perkManager);
        Objects.requireNonNull(getCommand("jm")).setExecutor(perkManager);
        Objects.requireNonNull(getCommand("resetstats")).setExecutor(perkManager);
        Objects.requireNonNull(getCommand("editbwshop")).setExecutor(perkManager);
        Objects.requireNonNull(getCommand("airdrop")).setExecutor(airdropManager);

        scoreboardManager.start();
        airdropManager.start();
        getLogger().info("BerryCore enabled (Scoreboard/TAB, /next Velocity Hop, Perks, Auth & 60m Airdrop).");
    }

    @Override
    public void onDisable() {
        if (airdropManager != null) {
            airdropManager.stop();
        }
        if (scoreboardManager != null) {
            scoreboardManager.stop();
        }
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, "BungeeCord");
    }

    public void sendToProxyServer(Player player, String targetServer) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("Connect");
        out.writeUTF(targetServer);
        player.sendPluginMessage(this, "BungeeCord", out.toByteArray());
    }

    private void setupVault() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return;
        }
        RegisteredServiceProvider<Economy> ecoRsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (ecoRsp != null) {
            this.economy = ecoRsp.getProvider();
        }
        RegisteredServiceProvider<Chat> chatRsp = getServer().getServicesManager().getRegistration(Chat.class);
        if (chatRsp != null) {
            this.vaultChat = chatRsp.getProvider();
        }
    }

    public Economy getEconomy() { return economy; }
    public Chat getVaultChat() { return vaultChat; }
    public AuthManager getAuthManager() { return authManager; }
    public PerkManager getPerkManager() { return perkManager; }
}
