package com.dravorax.specialtoolsdx;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Objects;
import java.util.logging.Level;

public class SpecialToolsDX extends JavaPlugin {
    private volatile Rules rules;

    @Override public void onEnable() {
        try {
            saveDefaultConfig();
            readConfig();
            Threads threads = new Threads(this);
            Tools tools = new Tools(this);
            Mining mining = new Mining(this, tools, threads);
            Toolbox commands = new Toolbox(this, tools, threads, mining);
            var command = Objects.requireNonNull(getCommand("specialtoolsdx"));
            command.setExecutor(commands);
            command.setTabCompleter(commands);
            var manager = getServer().getPluginManager();
            manager.registerEvents(mining, this);
            manager.registerEvents(commands, this);
            getLogger().info("Licensed to DravoraX | " + threads.label());
        } catch (Exception error) {
            getLogger().log(Level.SEVERE, "Could not start SpecialToolsDX", error);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    synchronized void readConfig() throws Exception {
        rules = Rules.read(new File(getDataFolder(), "config.yml"));
    }

    Rules rules() { return rules; }
}
