package serverlauncher;

import launcher.MojangAPI;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ServerProcessManager {

    public enum ServerState {
        STOPPED,
        DOWNLOADING,
        STARTING,
        RUNNING,
        STOPPING
    }

    public interface LogListener {
        void onLog(String line);
    }

    public interface StateListener {
        void onStateChanged(ServerState newState);
    }

    private final List<LogListener> logListeners = new CopyOnWriteArrayList<>();
    private final List<StateListener> stateListeners = new CopyOnWriteArrayList<>();

    private volatile ServerState currentState = ServerState.STOPPED;
    private Process currentProcess = null;
    private BufferedWriter processWriter = null;
    private File currentServerDir = null;

    public void addLogListener(LogListener l) {
        logListeners.add(l);
    }

    public void addStateListener(StateListener l) {
        stateListeners.add(l);
    }

    public ServerState getCurrentState() {
        return currentState;
    }

    public File getCurrentServerDir() {
        return currentServerDir;
    }

    private void setState(ServerState state) {
        this.currentState = state;
        for (StateListener sl : stateListeners) {
            sl.onStateChanged(state);
        }
    }

    private void log(String line) {
        for (LogListener ll : logListeners) {
            ll.onLog(line);
        }
    }

    public static boolean supportsForgeServer(ServerCatalog.ServerEntry entry) {
        if (entry == null) return false;
        if (!MojangAPI.hasForge(entry.id)) return false;
        String url = MojangAPI.getForgeUrl(entry.id);
        return url != null && url.toLowerCase(Locale.ROOT).endsWith(".jar");
    }

    public static File findInstalledForgeServerJar(File serverDir) {
        if (serverDir == null || !serverDir.exists() || !serverDir.isDirectory()) return null;
        File[] files = serverDir.listFiles();
        if (files == null) return null;
        File best = null;
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (!n.endsWith(".jar")) continue;
            if (n.contains("installer") || n.startsWith("minecraft_server")) continue;
            if (n.startsWith("forge-") || n.startsWith("minecraftforge-")) {
                best = f;
                if (n.contains("universal")) return f;
            }
        }
        return best;
    }

    public synchronized void startServer(ServerCatalog.ServerEntry entry, ServerConfig config) {
        if (currentState != ServerState.STOPPED) {
            log("[Launcher] Error: Server is already running or busy (" + currentState + ")");
            return;
        }

        new Thread(() -> {
            try {
                File serversRoot = new File(config.serversBaseDir);
                if (!serversRoot.exists()) {
                    serversRoot.mkdirs();
                }

                boolean wantForge = entry != null && config.useForge && supportsForgeServer(entry);
                String folderName = entry != null
                        ? sanitizeFolderName(entry.id) + (wantForge ? "-forge" : "")
                        : "custom";
                File serverDir = new File(serversRoot, folderName);
                if (!serverDir.exists()) {
                    serverDir.mkdirs();
                }
                currentServerDir = serverDir;

                String javaCmd = ServerConfig.getEffectiveJavaPath(config.javaPath);
                File jarFile = new File(serverDir, "server.jar");

                // Check if custom jar, Forge server, or vanilla server
                if (entry == null) {
                    if (config.customJarPath == null || config.customJarPath.trim().isEmpty()) {
                        log("[Launcher] Error: Custom server JAR path is not set!");
                        setState(ServerState.STOPPED);
                        return;
                    }
                    File customJar = new File(config.customJarPath);
                    if (!customJar.exists()) {
                        log("[Launcher] Error: Custom JAR not found: " + customJar.getAbsolutePath());
                        setState(ServerState.STOPPED);
                        return;
                    }
                    jarFile = customJar;
                } else if (wantForge) {
                    File forgeJar = findInstalledForgeServerJar(serverDir);
                    if (forgeJar == null || forgeJar.length() < 10_000) {
                        setState(ServerState.DOWNLOADING);
                        String forgeUrl = MojangAPI.getForgeUrl(entry.id);
                        String forgeLabel = MojangAPI.getForgeLabel(entry.id);
                        File installerJar = new File(serverDir, "forge-installer-" + entry.id + ".jar");
                        log("[Launcher] Downloading Forge " + forgeLabel + " server installer...");
                        downloadServerJar(forgeUrl, installerJar);

                        log("[Launcher] Running Forge server installer (--installServer)...");
                        ProcessBuilder instPb = new ProcessBuilder(javaCmd, "-jar", installerJar.getAbsolutePath(), "--installServer");
                        instPb.directory(serverDir);
                        instPb.redirectErrorStream(true);
                        Process instProc = instPb.start();
                        try (BufferedReader r = new BufferedReader(new InputStreamReader(instProc.getInputStream(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = r.readLine()) != null) {
                                log("[ForgeInstall] " + line);
                            }
                        }
                        int instCode = instProc.waitFor();
                        installerJar.delete();
                        if (instCode != 0) {
                            throw new IOException("Forge installer exited with code " + instCode);
                        }
                        forgeJar = findInstalledForgeServerJar(serverDir);
                        if (forgeJar == null) {
                            throw new IOException("Forge server JAR was not created in " + serverDir.getAbsolutePath());
                        }
                        log("[Launcher] Forge server installed: " + forgeJar.getName());
                    }
                    new File(serverDir, "mods").mkdirs();
                    jarFile = forgeJar;
                } else if (!jarFile.exists() || jarFile.length() < 1024) {
                    // Download vanilla jar
                    setState(ServerState.DOWNLOADING);
                    log("[Launcher] Downloading server for " + entry.displayName + "...");
                    downloadServerJar(entry.downloadUrl, jarFile);
                    log("[Launcher] Download finished: " + (jarFile.length() / 1024) + " KB");
                }

                // EULA
                boolean reqEula = entry != null && entry.requiresEula;
                if (reqEula) {
                    writeEula(serverDir);
                }

                // Server.properties
                updateServerProperties(serverDir, config, entry);

                // Start process
                setState(ServerState.STARTING);
                log("[Launcher] Using Java runtime: " + javaCmd);

                List<String> cmd = new ArrayList<>();
                cmd.add(javaCmd);
                cmd.add("-Xms" + config.ramMb + "M");
                cmd.add("-Xmx" + config.ramMb + "M");
                if (wantForge) {
                    cmd.add("-Dfml.ignoreInvalidMinecraftCertificates=true");
                    cmd.add("-Dfml.ignorePatchDiscrepancies=true");
                }
                cmd.add("-jar");
                cmd.add(jarFile.getAbsolutePath());
                if (config.nogui) {
                    cmd.add("nogui");
                }

                log("[Launcher] Starting server: " + String.join(" ", cmd));
                log("[Launcher] Working directory: " + serverDir.getAbsolutePath());

                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(serverDir);
                pb.redirectErrorStream(true);

                currentProcess = pb.start();
                processWriter = new BufferedWriter(new OutputStreamWriter(currentProcess.getOutputStream(), StandardCharsets.UTF_8));

                // Process output reading thread
                Thread outputReader = new Thread(() -> {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(currentProcess.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            log(line);
                            if (currentState == ServerState.STARTING) {
                                String lower = line.toLowerCase();
                                if (lower.contains("done (") || lower.contains("done!") || lower.contains("listening on") || lower.contains("ready for connections")) {
                                    setState(ServerState.RUNNING);
                                }
                            }
                        }
                    } catch (IOException e) {
                        // stream closed
                    }
                }, "Server-Output-Reader");
                outputReader.setDaemon(true);
                outputReader.start();

                int exitCode = currentProcess.waitFor();
                log("[Launcher] Server stopped with exit code " + exitCode);
            } catch (Exception e) {
                log("[Launcher] Server process error: " + e.getMessage());
                e.printStackTrace();
            } finally {
                currentProcess = null;
                processWriter = null;
                setState(ServerState.STOPPED);
            }
        }, "Server-Launcher-Thread").start();
    }

    public synchronized void sendCommand(String command) {
        if (currentProcess == null || processWriter == null || !currentProcess.isAlive()) {
            log("[Launcher] Cannot send command: Server is not running.");
            return;
        }
        try {
            log("> " + command);
            processWriter.write(command + "\n");
            processWriter.flush();
        } catch (IOException e) {
            log("[Launcher] Failed to send command: " + e.getMessage());
        }
    }

    public synchronized void stopServer() {
        if (currentProcess == null || !currentProcess.isAlive()) {
            setState(ServerState.STOPPED);
            return;
        }
        setState(ServerState.STOPPING);
        log("[Launcher] Sending 'stop' command to server...");
        sendCommand("stop");

        new Thread(() -> {
            try {
                for (int i = 0; i < 15; i++) {
                    if (currentProcess == null || !currentProcess.isAlive()) {
                        return;
                    }
                    Thread.sleep(1000);
                }
                if (currentProcess != null && currentProcess.isAlive()) {
                    log("[Launcher] Server did not stop within 15 seconds. You may use Force Kill.");
                }
            } catch (InterruptedException ignored) {}
        }).start();
    }

    public synchronized void killServer() {
        if (currentProcess != null && currentProcess.isAlive()) {
            log("[Launcher] Force killing server process...");
            currentProcess.destroyForcibly();
        }
        setState(ServerState.STOPPED);
    }

    private void downloadServerJar(String urlStr, File targetJar) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        int code = conn.getResponseCode();
        if (code >= 300 && code < 400) {
            String redirect = conn.getHeaderField("Location");
            if (redirect != null) {
                downloadServerJar(redirect, targetJar);
                return;
            }
        }
        if (code != 200) {
            throw new IOException("HTTP " + code + " for " + urlStr);
        }

        long total = conn.getContentLengthLong();
        boolean isZip = urlStr.toLowerCase().endsWith(".zip");

        if (isZip) {
            // Extract jar from zip
            File tempZip = new File(targetJar.getParentFile(), "download_temp.zip");
            saveStreamToFile(conn.getInputStream(), tempZip, total);
            boolean extracted = false;
            try (ZipInputStream zis = new ZipInputStream(new FileInputStream(tempZip))) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.getName().endsWith(".jar")) {
                        try (FileOutputStream fos = new FileOutputStream(targetJar)) {
                            byte[] buf = new byte[8192];
                            int read;
                            while ((read = zis.read(buf)) != -1) {
                                fos.write(buf, 0, read);
                            }
                        }
                        extracted = true;
                        break;
                    }
                }
            }
            tempZip.delete();
            if (!extracted) {
                throw new IOException("No .jar found inside downloaded zip: " + urlStr);
            }
        } else {
            saveStreamToFile(conn.getInputStream(), targetJar, total);
        }
    }

    private void saveStreamToFile(InputStream in, File target, long total) throws IOException {
        try (InputStream is = in; FileOutputStream fos = new FileOutputStream(target)) {
            byte[] buf = new byte[8192];
            int read;
            long current = 0;
            int lastPercent = -1;
            while ((read = is.read(buf)) != -1) {
                fos.write(buf, 0, read);
                current += read;
                if (total > 0) {
                    int percent = (int) ((current * 100) / total);
                    if (percent != lastPercent && percent % 20 == 0) {
                        log("[Launcher] Downloading: " + percent + "% (" + (current / 1024) + " KB / " + (total / 1024) + " KB)");
                        lastPercent = percent;
                    }
                }
            }
        }
    }

    private void writeEula(File serverDir) {
        File eulaFile = new File(serverDir, "eula.txt");
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(eulaFile), StandardCharsets.UTF_8))) {
            bw.write("# Generated by Minecraft Server Launcher\n");
            bw.write("# https://account.mojang.com/documents/minecraft_eula\n");
            bw.write("eula=true\n");
        } catch (IOException e) {
            log("[Launcher] Warning: Could not write eula.txt: " + e.getMessage());
        }
    }

    public static boolean isLegacyDeadAuth(ServerCatalog.ServerEntry entry) {
        if (entry == null) return false;
        String cat = entry.category;
        if ("Beta".equals(cat) || "Alpha".equals(cat) || "Classic".equals(cat)) {
            return true;
        }
        String id = entry.id;
        if (id.startsWith("2.0-")) {
            return true;
        }
        if ("Release".equals(cat)) {
            if (id.startsWith("1.0") || id.equals("1.1") || id.startsWith("1.2")
                    || id.startsWith("1.3") || id.startsWith("1.4") || id.startsWith("1.5")
                    || id.startsWith("1.6")) {
                return true;
            }
        }
        return false;
    }

    private void updateServerProperties(File serverDir, ServerConfig config, ServerCatalog.ServerEntry entry) {
        String versionName = entry != null ? entry.displayName : "Custom";
        File propFile = new File(serverDir, "server.properties");
        Map<String, String> props = new LinkedHashMap<>();

        if (propFile.exists()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(propFile), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int eq = line.indexOf('=');
                    if (eq > 0) {
                        String k = line.substring(0, eq).trim();
                        String v = line.substring(eq + 1).trim();
                        props.put(k, v);
                    }
                }
            } catch (Exception ignored) {}
        }

        boolean effectiveOnlineMode = config.onlineMode;
        if (effectiveOnlineMode && isLegacyDeadAuth(entry)) {
            effectiveOnlineMode = false;
            log("[Launcher] ВНИМАНИЕ: Для " + versionName + " автоматически включен offline-режим (online-mode=false).");
            log("[Launcher] Старые серверы авторизации minecraft.net больше не работают и вызывают NullPointerException при входе.");
        }

        // Apply launcher settings
        props.put("server-port", String.valueOf(config.port));
        props.put("online-mode", String.valueOf(effectiveOnlineMode));
        props.put("max-players", String.valueOf(config.maxPlayers));

        // Default retro fields if absent
        props.putIfAbsent("motd", "Retro Minecraft Server (" + versionName + ")");
        props.putIfAbsent("pvp", "true");
        props.putIfAbsent("spawn-animals", "true");
        props.putIfAbsent("spawn-monsters", "true");
        props.putIfAbsent("difficulty", "1");
        props.putIfAbsent("gamemode", "0");
        props.putIfAbsent("level-name", "world");

        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(propFile), StandardCharsets.UTF_8))) {
            writer.write("# Minecraft server properties\n");
            writer.write("# Configured by Minecraft Server Launcher\n");
            for (Map.Entry<String, String> e : props.entrySet()) {
                writer.write(e.getKey() + "=" + e.getValue() + "\n");
            }
        } catch (IOException e) {
            log("[Launcher] Warning: Could not write server.properties: " + e.getMessage());
        }
    }

    private static String sanitizeFolderName(String id) {
        return id.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
