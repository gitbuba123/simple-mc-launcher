package serverlauncher;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public class ServerConfig {
    private static final String CONFIG_FILE = "server_launcher.properties";

    public String selectedVersion = "1.12.2";
    public int ramMb = 2048;
    public int port = 25565;
    public boolean onlineMode = false;
    public int maxPlayers = 20;
    public boolean nogui = true;
    public boolean showOldVersions = false;
    public boolean useForge = false;
    public String javaPath = "";
    public String customJarPath = "";
    public String serversBaseDir = "servers";

    public void load() {
        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            return;
        }
        Properties props = new Properties();
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            props.load(reader);
            selectedVersion = props.getProperty("selectedVersion", selectedVersion);
            ramMb = parseInt(props.getProperty("ramMb"), ramMb);
            port = parseInt(props.getProperty("port"), port);
            onlineMode = Boolean.parseBoolean(props.getProperty("onlineMode", String.valueOf(onlineMode)));
            maxPlayers = parseInt(props.getProperty("maxPlayers"), maxPlayers);
            nogui = Boolean.parseBoolean(props.getProperty("nogui", String.valueOf(nogui)));
            showOldVersions = Boolean.parseBoolean(props.getProperty("showOldVersions", String.valueOf(showOldVersions)));
            useForge = Boolean.parseBoolean(props.getProperty("useForge", String.valueOf(useForge)));
            javaPath = props.getProperty("javaPath", javaPath);
            customJarPath = props.getProperty("customJarPath", customJarPath);
            serversBaseDir = props.getProperty("serversBaseDir", serversBaseDir);
        } catch (Exception e) {
            System.err.println("Failed to load server config: " + e.getMessage());
        }
    }

    public void save() {
        Properties props = new Properties();
        props.setProperty("selectedVersion", selectedVersion != null ? selectedVersion : "1.7.10");
        props.setProperty("ramMb", String.valueOf(ramMb));
        props.setProperty("port", String.valueOf(port));
        props.setProperty("onlineMode", String.valueOf(onlineMode));
        props.setProperty("maxPlayers", String.valueOf(maxPlayers));
        props.setProperty("nogui", String.valueOf(nogui));
        props.setProperty("showOldVersions", String.valueOf(showOldVersions));
        props.setProperty("useForge", String.valueOf(useForge));
        props.setProperty("javaPath", javaPath != null ? javaPath : "");
        props.setProperty("customJarPath", customJarPath != null ? customJarPath : "");
        props.setProperty("serversBaseDir", serversBaseDir != null ? serversBaseDir : "servers");

        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(CONFIG_FILE), StandardCharsets.UTF_8)) {
            props.store(writer, "Minecraft Server Launcher Configuration");
        } catch (Exception e) {
            System.err.println("Failed to save server config: " + e.getMessage());
        }
    }

    private static int parseInt(String val, int def) {
        if (val == null || val.trim().isEmpty()) return def;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static String getEffectiveJavaPath(String customJava) {
        if (customJava != null && !customJava.trim().isEmpty()) {
            File f = new File(customJava.trim());
            if (f.exists()) {
                return f.getAbsolutePath();
            }
        }
        // Check portable 64-bit Adoptium Java 8 in APPDATA/.minecraft/runtime/jre-8/bin/java.exe
        String appData = System.getenv("APPDATA");
        if (appData != null) {
            File jre8 = new File(appData, ".minecraft/runtime/jre-8/bin/java.exe");
            if (jre8.exists()) {
                return jre8.getAbsolutePath();
            }
        }
        try {
            File mcDir = new File(launcher.Config.getDefaultGameDir());
            return launcher.MojangAPI.resolveJavaExecutable("1.12.2", mcDir, "auto", null);
        } catch (Exception ignored) {}
        // Fallback to system java
        return "java";
    }
}
