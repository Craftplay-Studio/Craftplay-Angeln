package de.craftplay.angeln;

import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.Bukkit;

import java.util.Locale;

/** Zugriff auf die Vault-Wirtschaft. Der Anbieter wird bei jedem Aufruf gesucht, weil er sich spät anmelden kann. */
public final class Economy {
    private final boolean vault = Bukkit.getPluginManager().getPlugin("Vault") != null;

    public boolean available() {
        return vault && Vault.find() != null;
    }

    public boolean has(OfflinePlayer player, double amount) {
        return amount <= 0 || available() && Vault.find().has(player, amount);
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        return amount <= 0 || available() && Vault.find().depositPlayer(player, amount).transactionSuccess();
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        return amount <= 0 || available() && Vault.find().withdrawPlayer(player, amount).transactionSuccess();
    }

    public String format(double amount) {
        return available() ? Vault.find().format(amount) : String.format(Locale.GERMANY, "%,.2f", amount);
    }

    /** Eigene Klasse, damit das Plugin auch ohne Vault lädt. */
    private static final class Vault {
        static net.milkbowl.vault.economy.Economy find() {
            RegisteredServiceProvider<net.milkbowl.vault.economy.Economy> provider =
                    Bukkit.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            return provider == null ? null : provider.getProvider();
        }
    }
}
