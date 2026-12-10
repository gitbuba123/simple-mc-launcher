package launcher;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class GameLauncher {

    private static final String MANAGED_OPTIFINE_PREFIX = "_launcher_OptiFine_";

    public interface LaunchCallback {
        void onStatus(String status, int percent);
        void onError(String error, Throwable t);
        void onSuccess();
        default void onGameExited(int exitCode) {}
        default void onGameCrashed(int exitCode, File logOrCrashFile, File logsFolder, String snippet) {}
    }

    public static void launch(Config config, MojangAPI.VersionInfo verInfo, LaunchCallback callback) {
        launch(config, verInfo, config.isUseForge() && verInfo.forgeSupported,
                config.isUseOptiFine() && verInfo.optiFineSupported, callback);
    }

    @SuppressWarnings("unchecked")
    public static void launch(Config config, MojangAPI.VersionInfo verInfo,
                              boolean withForge, boolean withOptiFine, LaunchCallback callback) {
        new Thread(() -> {
            try {
                File gameDir = new File(config.getGameDir());
                if (!gameDir.exists()) {
                    gameDir.mkdirs();
                }
                File instanceDir = config.getActiveInstanceDir();
                if (!instanceDir.exists()) {
                    instanceDir.mkdirs();
                }

                String baseVersionId = verInfo.baseVersion;
                boolean enableForge = withForge && MojangAPI.hasForge(baseVersionId);
                boolean enableOptiFine = enableForge && withOptiFine && MojangAPI.hasOptiFine(baseVersionId);

                String displayLabel = baseVersionId
                        + (enableForge ? " + Forge" : "")
                        + (enableOptiFine ? " + OptiFine" : "");
                callback.onStatus("Подготовка " + displayLabel + "...", 5);

                // Clean up stale launcher-managed OptiFine jars in active profile mods/ and mods/<ver>/
                File modsRootDir = new File(instanceDir, "mods");
                File versionModsDir = new File(modsRootDir, baseVersionId);
                cleanupManagedOptiFine(modsRootDir);
                cleanupManagedOptiFine(versionModsDir);

                // 1. Download Base Vanilla Version JSON and Client Jar
                File versionsDir = new File(gameDir, "versions");
                File baseDir = new File(versionsDir, baseVersionId);
                baseDir.mkdirs();
                File baseJsonFile = new File(baseDir, baseVersionId + ".json");
                File baseClientJar = new File(baseDir, baseVersionId + ".jar");

                if (config.isForceUpdate() || !baseJsonFile.exists() || baseJsonFile.length() == 0) {
                    callback.onStatus("Скачивание описания " + baseVersionId + "...", 10);
                    String vanillaUrl = verInfo.url;
                    if (vanillaUrl == null || vanillaUrl.isEmpty()) {
                        List<MojangAPI.VersionInfo> all = MojangAPI.fetchVersionList(gameDir, true, true);
                        for (MojangAPI.VersionInfo v : all) {
                            if (v.id.equalsIgnoreCase(baseVersionId)) {
                                vanillaUrl = v.url;
                                break;
                            }
                        }
                    }
                    if (vanillaUrl != null) {
                        MojangAPI.downloadFile(vanillaUrl, baseJsonFile, null,
                                (s, p) -> callback.onStatus(s, Math.min(14, 10 + p / 25)), "Версия " + baseVersionId);
                    }
                }

                if (!baseJsonFile.exists()) {
                    throw new IOException("Не удалось найти описание версии: " + baseVersionId);
                }

                String baseJsonStr = new String(Files.readAllBytes(baseJsonFile.toPath()), StandardCharsets.UTF_8);
                Map<String, Object> baseData = SimpleJson.parseObject(baseJsonStr);

                // Download base client jar if missing
                if (verInfo.customJarUrl != null && !verInfo.customJarUrl.isEmpty()) {
                    if (config.isForceUpdate() || !baseClientJar.exists() || baseClientJar.length() == 0) {
                        callback.onStatus("Скачивание Minecraft " + baseVersionId + "...", 15);
                        MojangAPI.downloadFile(verInfo.customJarUrl, baseClientJar, null,
                                (s, p) -> callback.onStatus(s, 15 + p / 10), "Скачивание клиента");
                    }
                } else {
                    Map<String, Object> baseDownloads = (Map<String, Object>) baseData.get("downloads");
                    if (baseDownloads != null && baseDownloads.containsKey("client")) {
                        Map<String, Object> clientObj = (Map<String, Object>) baseDownloads.get("client");
                        String clientUrl = (String) clientObj.get("url");
                        String clientSha1 = (String) clientObj.get("sha1");

                        if (config.isForceUpdate() || !baseClientJar.exists()) {
                            callback.onStatus("Скачивание Minecraft " + baseVersionId + "...", 15);
                            MojangAPI.downloadFile(clientUrl, baseClientJar, clientSha1,
                                    (s, p) -> callback.onStatus(s, 15 + p / 10), "Скачивание клиента");
                        }
                    }
                }

                // Resolve Java 8 early (needed for OptiFine Patcher or Forge installer fallback)
                callback.onStatus(I18n.isEn() ? "Checking Java 8 (64-bit)..." : "Проверка Java 8 (64-bit)...", 22);
                String javaExe = MojangAPI.resolveJavaExecutable(baseVersionId, gameDir, config.getJavaPath(),
                        (s, p) -> callback.onStatus(s, p));
                boolean targetJava64 = MojangAPI.isJavaExecutable64Bit(javaExe);
                String targetArch = targetJava64 ? "64" : "32";

                // 2. Handle Forge Installation if enabled
                File targetJsonFile = baseJsonFile;
                File targetVersionDir = baseDir;
                String activeVersionId = baseVersionId;
                File effectiveClientJar = baseClientJar;
                File librariesDir = new File(gameDir, "libraries");

                if (enableForge) {
                    String forgeUrl = MojangAPI.getForgeUrl(baseVersionId);
                    String forgeLabel = MojangAPI.getForgeLabel(baseVersionId);
                    callback.onStatus("Подготовка Forge " + forgeLabel + "...", 25);

                    if (forgeUrl != null && forgeUrl.endsWith(".zip")) {
                        // Legacy JAR-mod Forge (1.1 - 1.5.2): merge into unsigned client jar
                        File forgeLibDir = new File(librariesDir, "net/minecraftforge/forge/" + baseVersionId);
                        forgeLibDir.mkdirs();
                        File legacyForgeZip = new File(forgeLibDir, "forge-" + baseVersionId + ".zip");
                        if (config.isForceUpdate() || !legacyForgeZip.exists() || legacyForgeZip.length() == 0) {
                            callback.onStatus("Скачивание Forge " + forgeLabel + "...", 28);
                            MojangAPI.downloadFile(forgeUrl, legacyForgeZip, null,
                                    (s, p) -> callback.onStatus(s, 28 + p / 10), "Forge " + forgeLabel);
                        }
                        File mergedDir = new File(versionsDir, baseVersionId + "-forge-" + forgeLabel);
                        mergedDir.mkdirs();
                        File mergedJar = new File(mergedDir, baseVersionId + "-forge-" + forgeLabel + ".jar");
                        if (config.isForceUpdate() || !mergedJar.exists() || mergedJar.length() == 0) {
                            callback.onStatus("Сборка клиента с Forge " + forgeLabel + "...", 36);
                            mergeLegacyJarMod(baseClientJar, legacyForgeZip, mergedJar);
                        }
                        effectiveClientJar = mergedJar;
                        targetVersionDir = mergedDir;
                        activeVersionId = baseVersionId + "-forge-" + forgeLabel;
                    } else if (forgeUrl != null) {
                        // Modern / LaunchWrapper Forge installer JAR (1.6.1 - 1.12.2)
                        File installedForgeDir = findInstalledForgeDir(versionsDir, baseVersionId, forgeLabel);
                        if (config.isForceUpdate() || installedForgeDir == null) {
                            File runtimeDir = new File(gameDir, "runtime");
                            runtimeDir.mkdirs();
                            File installerJar = new File(runtimeDir, "forge-installer-" + baseVersionId + "-" + forgeLabel + ".jar");

                            if (config.isForceUpdate() || !installerJar.exists() || installerJar.length() == 0) {
                                callback.onStatus("Скачивание Forge " + forgeLabel + "...", 27);
                                MojangAPI.downloadFile(forgeUrl, installerJar, null,
                                        (s, p) -> callback.onStatus(s, 27 + p / 10), "Forge " + forgeLabel);
                            }

                            callback.onStatus("Установка Forge " + forgeLabel + "...", 37);
                            installedForgeDir = installForgeSilently(installerJar, gameDir, versionsDir, librariesDir, javaExe, baseVersionId, forgeLabel, callback);
                        }

                        if (installedForgeDir == null) {
                            throw new IOException("Не удалось установить Forge " + forgeLabel + " для " + baseVersionId);
                        }
                        activeVersionId = installedForgeDir.getName();
                        targetVersionDir = installedForgeDir;
                        targetJsonFile = new File(installedForgeDir, activeVersionId + ".json");
                    }
                }

                // 3. Handle OptiFine preparation if enabled
                File standaloneOptiFineJar = null;
                File launchWrapper112Jar = null;
                if (enableOptiFine) {
                    String ofFileName = MojangAPI.getOptiFineFileName(baseVersionId);
                    String ofLabel = MojangAPI.getOptiFineLabel(baseVersionId);
                    File ofDir = new File(librariesDir, "optifine/OptiFine/" + baseVersionId);
                    ofDir.mkdirs();
                    File rawOptiFineJar = new File(ofDir, ofFileName);

                    if (config.isForceUpdate() || !rawOptiFineJar.exists() || rawOptiFineJar.length() < 100_000) {
                        callback.onStatus("Скачивание OptiFine " + ofLabel + "...", 40);
                        MojangAPI.downloadOptiFine(baseVersionId, rawOptiFineJar,
                                (s, p) -> callback.onStatus(s, 40 + p / 15));
                    }

                    if (enableForge) {
                        // With Forge: place raw OptiFine JAR into version-isolated mods/<mcVersion>/
                        // Forge 1.7.2 - 1.12.2 scans mods/<mcVersion>/ only for that exact Minecraft version.
                        versionModsDir.mkdirs();
                        if (!hasUserOptiFineForVersion(modsRootDir, baseVersionId)
                                && !hasUserOptiFineForVersion(versionModsDir, baseVersionId)) {
                            File managedMod = new File(versionModsDir, MANAGED_OPTIFINE_PREFIX + baseVersionId + "_" + ofFileName);
                            Files.copy(rawOptiFineJar.toPath(), managedMod.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }
                    } else {
                        // Standalone OptiFine: patch vanilla jar using optifine.Patcher and launch via LaunchWrapper
                        File patchedJar = new File(ofDir, "OptiFine-" + baseVersionId + "-patched.jar");
                        if (config.isForceUpdate() || !patchedJar.exists() || patchedJar.length() < 100_000) {
                            callback.onStatus("Патчинг OptiFine " + ofLabel + "...", 43);
                            runOptiFinePatcher(javaExe, rawOptiFineJar, baseClientJar, patchedJar);
                        }
                        standaloneOptiFineJar = patchedJar;

                        launchWrapper112Jar = new File(librariesDir, "net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar");
                        if (!launchWrapper112Jar.exists() || launchWrapper112Jar.length() == 0) {
                            callback.onStatus("Скачивание LaunchWrapper 1.12...", 44);
                            MojangAPI.downloadFile(MojangAPI.LAUNCHWRAPPER_1_12_URL, launchWrapper112Jar, null, null, "LaunchWrapper");
                        }
                    }
                }

                // 4. Load active version data
                String activeJsonStr = new String(Files.readAllBytes(targetJsonFile.toPath()), StandardCharsets.UTF_8);
                Map<String, Object> verData = SimpleJson.parseObject(activeJsonStr);

                // 5. Download Libraries & Natives (isolated per architecture so 32-bit & 64-bit DLLs never mix)
                File nativesDir = new File(targetVersionDir, "natives-" + targetArch);
                nativesDir.mkdirs();

                List<Object> allLibs = new ArrayList<>();
                // Put Forge/child libraries FIRST so Forge overrides take precedence over vanilla libraries
                List<Object> targetLibs = (List<Object>) verData.get("libraries");
                if (targetLibs != null) allLibs.addAll(targetLibs);
                if (verData.containsKey("inheritsFrom")) {
                    List<Object> baseLibs = (List<Object>) baseData.get("libraries");
                    if (baseLibs != null) allLibs.addAll(baseLibs);
                }

                List<File> classpathFiles = new ArrayList<>();
                Set<String> seenArtifacts = new HashSet<>();
                Set<String> seenPaths = new HashSet<>();

                if (standaloneOptiFineJar != null && standaloneOptiFineJar.exists()) {
                    addClasspathUnique(classpathFiles, seenPaths, standaloneOptiFineJar);
                }
                if (launchWrapper112Jar != null && launchWrapper112Jar.exists()) {
                    addClasspathUnique(classpathFiles, seenPaths, launchWrapper112Jar);
                    seenArtifacts.add("net.minecraft:launchwrapper");
                }

                int libCount = allLibs.size();
                int curLib = 0;

                for (Object libObj : allLibs) {
                    if (!(libObj instanceof Map)) continue;
                    curLib++;
                    Map<String, Object> libMap = (Map<String, Object>) libObj;
                    if (!MojangAPI.isLibraryAllowed(libMap)) {
                        continue;
                    }
                    if (Boolean.FALSE.equals(libMap.get("clientreq"))) {
                        continue;
                    }

                    String libName = (String) libMap.get("name");
                    String artifactKey = extractArtifactKey(libName);

                    Map<String, Object> libDownloads = (Map<String, Object>) libMap.get("downloads");
                    if (libDownloads != null) {
                        // Standard Artifact
                        if (libDownloads.containsKey("artifact")) {
                            Map<String, Object> art = (Map<String, Object>) libDownloads.get("artifact");
                            String path = (String) art.get("path");
                            String url = (String) art.get("url");
                            String sha1 = (String) art.get("sha1");
                            if (path != null) {
                                File libFile = new File(librariesDir, path);
                                if (url != null && !url.isEmpty() && (config.isForceUpdate() || !libFile.exists() || libFile.length() == 0)) {
                                    int pct = 45 + (int) ((curLib * 30.0) / Math.max(1, libCount));
                                    callback.onStatus("Библиотека: " + libFile.getName(), pct);
                                    downloadLibraryWithMirrors(url, path, libFile, sha1);
                                }
                                if (libFile.exists() && libFile.length() > 0) {
                                    if (artifactKey == null || seenArtifacts.add(artifactKey)) {
                                        addClasspathUnique(classpathFiles, seenPaths, libFile);
                                    }
                                }
                            }
                        }

                        // Classifiers (Natives)
                        Map<String, Object> natives = (Map<String, Object>) libMap.get("natives");
                        if (natives != null && natives.containsKey("windows")) {
                            String nativeClassifier = (String) natives.get("windows");
                            if (nativeClassifier != null) {
                                nativeClassifier = nativeClassifier.replace("${arch}", targetArch);
                                Map<String, Object> classifiers = (Map<String, Object>) libDownloads.get("classifiers");
                                if (classifiers != null && classifiers.containsKey(nativeClassifier)) {
                                    Map<String, Object> natObj = (Map<String, Object>) classifiers.get(nativeClassifier);
                                    String natPath = (String) natObj.get("path");
                                    String natUrl = (String) natObj.get("url");
                                    String natSha1 = (String) natObj.get("sha1");
                                    if (natPath != null && natUrl != null) {
                                        File natJar = new File(librariesDir, natPath);
                                        if (config.isForceUpdate() || !natJar.exists() || natJar.length() == 0) {
                                            callback.onStatus("Нативные файлы: " + natJar.getName(), 75);
                                            MojangAPI.downloadFile(natUrl, natJar, natSha1, null, "Нативные библиотеки");
                                        }
                                        if (natJar.exists()) {
                                            MojangAPI.unzipNatives(natJar, nativesDir);
                                        }
                                    }
                                }
                            }
                        }
                    } else if (libName != null) {
                        // Forge Maven coordinate format (group:artifact:version[:classifier])
                        String relPath = mavenCoordToPath(libName);
                        if (relPath != null) {
                            File libFile = new File(librariesDir, relPath);
                            if (!libFile.exists() || libFile.length() == 0) {
                                String repoUrl = (String) libMap.get("url");
                                int pct = 45 + (int) ((curLib * 30.0) / Math.max(1, libCount));
                                callback.onStatus("Библиотека: " + libFile.getName(), pct);
                                String primaryUrl = null;
                                if (repoUrl != null && !repoUrl.isEmpty()) {
                                    repoUrl = repoUrl.replace("http://files.minecraftforge.net/maven", "https://maven.minecraftforge.net");
                                    if (!repoUrl.endsWith("/")) repoUrl += "/";
                                    primaryUrl = repoUrl + relPath;
                                }
                                downloadLibraryWithMirrors(primaryUrl, relPath, libFile, null);
                            }
                            if (libFile.exists() && libFile.length() > 0) {
                                if (artifactKey == null || seenArtifacts.add(artifactKey)) {
                                    addClasspathUnique(classpathFiles, seenPaths, libFile);
                                }
                            }
                        }
                    }
                }

                // Add base (or merged legacy-forge) client jar to classpath
                addClasspathUnique(classpathFiles, seenPaths, effectiveClientJar);

                boolean useRetroFix = (baseVersionId.startsWith("in-") || baseVersionId.startsWith("inf-"));
                if (useRetroFix) {
                    File retroFixJar = ensureRetroFixJar(new File(librariesDir, "local/retrofix/1.0/retrofix-1.0.jar"));
                    if (retroFixJar != null && retroFixJar.exists()) {
                        addClasspathUnique(classpathFiles, seenPaths, retroFixJar);
                    } else {
                        useRetroFix = false;
                    }
                }

                // 6. Download Asset Index & Resources (Sounds, Music, Icons, Lang)
                File assetsDir = new File(gameDir, "assets");
                String gameAssetsPath = assetsDir.getAbsolutePath();
                Map<String, Object> assetIndex = (Map<String, Object>) verData.get("assetIndex");
                if (assetIndex == null) {
                    assetIndex = (Map<String, Object>) baseData.get("assetIndex");
                }
                String assetIndexId = "legacy";
                if (assetIndex != null) {
                    assetIndexId = (String) assetIndex.get("id");
                    String assetIndexUrl = (String) assetIndex.get("url");
                    if (assetIndexId != null && assetIndexUrl != null) {
                        File indexFile = new File(assetsDir, "indexes/" + assetIndexId + ".json");
                        if (config.isForceUpdate() || !indexFile.exists()) {
                            callback.onStatus("Скачивание индекса ресурсов (" + assetIndexId + ")...", 78);
                            MojangAPI.downloadFile(assetIndexUrl, indexFile, null, null, "Ресурсы");
                        }
                        if (indexFile.exists()) {
                            gameAssetsPath = syncAssets(instanceDir, assetsDir, indexFile, assetIndexId, callback);
                        }
                    }
                }

                // 7. Build Classpath
                StringBuilder cp = new StringBuilder();
                for (int i = 0; i < classpathFiles.size(); i++) {
                    if (i > 0) cp.append(File.pathSeparator);
                    cp.append(classpathFiles.get(i).getAbsolutePath());
                }

                // 8. Main Class
                String mainClass;
                if (standaloneOptiFineJar != null) {
                    mainClass = "net.minecraft.launchwrapper.Launch";
                } else {
                    mainClass = (String) verData.get("mainClass");
                    if (mainClass == null || mainClass.trim().isEmpty()) {
                        mainClass = (String) baseData.get("mainClass");
                    }
                    if (mainClass == null || mainClass.trim().isEmpty()) {
                        mainClass = "net.minecraft.client.main.Main";
                    }
                }

                // 9. Assemble Auth & Arguments (Offline or Ely.by)
                String username;
                String playerUuid;
                String accessToken;
                boolean attachElyAgent;

                if (config.isElyMode()) {
                    callback.onStatus("Проверка сессии Ely.by...", 95);
                    if (!ElyAuthService.validateOrRefresh(config)) {
                        throw new IOException("Сессия Ely.by истекла. Нажмите «Выйти» и войдите в аккаунт Ely.by заново.");
                    }
                    username = config.getElyUsername().trim();
                    playerUuid = config.getElyUuid().trim();
                    accessToken = config.getElyAccessToken().trim();
                    attachElyAgent = true;
                } else {
                    username = config.getUsername().trim();
                    if (username.isEmpty()) {
                        username = "Player";
                    }
                    playerUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8)).toString();
                    accessToken = "0";
                    attachElyAgent = config.isUseElySkins();
                }

                File authlibInjectorJar = null;
                if (attachElyAgent && hasAuthlibInClasspath(classpathFiles)) {
                    try {
                        authlibInjectorJar = ElyAuthService.ensureAuthlibInjector(gameDir, (s, p) -> callback.onStatus(s, 96));
                    } catch (IOException ex) {
                        if (config.isElyMode()) {
                            throw ex;
                        }
                        System.err.println("Could not load authlib-injector for offline skins: " + ex.getMessage());
                    }
                }

                Map<String, String> vars = new HashMap<>();
                vars.put("${auth_player_name}", username);
                vars.put("${version_name}", activeVersionId);
                vars.put("${game_directory}", instanceDir.getAbsolutePath());
                vars.put("${assets_root}", assetsDir.getAbsolutePath());
                vars.put("${game_assets}", gameAssetsPath);
                vars.put("${assets_index_name}", assetIndexId);
                vars.put("${auth_uuid}", playerUuid);
                vars.put("${auth_access_token}", accessToken);
                vars.put("${user_type}", "mojang");
                vars.put("${version_type}", "release");
                vars.put("${auth_session}", accessToken);
                vars.put("${user_properties}", "{}");

                PerformanceProfile.HardwareInfo detectedHw = PerformanceProfile.detectHardware();
                PerformanceProfile.HardwareInfo launchHw = new PerformanceProfile.HardwareInfo(
                        detectedHw.totalRamMb, detectedHw.cpuCores, targetJava64);
                List<String> perfJvmArgs = PerformanceProfile.buildJvmArgs(config, launchHw, enableForge);

                List<String> command = new ArrayList<>();
                command.add(javaExe);
                File lanAgentJar = ensureBundledJar("/resources/lan-offline-agent.jar",
                        new File(gameDir, "runtime/lan-offline-agent.jar"));
                if (lanAgentJar != null && lanAgentJar.exists()) {
                    command.add("-javaagent:" + lanAgentJar.getAbsolutePath());
                }
                if (authlibInjectorJar != null && authlibInjectorJar.exists()) {
                    command.add("-javaagent:" + authlibInjectorJar.getAbsolutePath() + "=" + ElyAuthService.ELY_API_ROOT);
                    command.add("-Dauthlibinjector.side=client");
                }
                command.addAll(perfJvmArgs);
                command.add("-Djava.library.path=" + nativesDir.getAbsolutePath());
                command.add("-Dminecraft.launcher.brand=minecraft-sp-classic");
                command.add("-Dminecraft.launcher.version=2.0");
                // Fix for Forge 1.6.4-1.7.10 with newer Java 8 updates & Log4J safety
                command.add("-Dfml.ignoreInvalidMinecraftCertificates=true");
                command.add("-Dfml.ignorePatchDiscrepancies=true");

                command.add("-cp");
                command.add(cp.toString());
                command.add(mainClass);

                // Game Arguments
                String mcArgs = (String) verData.get("minecraftArguments");
                if ((mcArgs == null || mcArgs.isEmpty()) && baseData.containsKey("minecraftArguments")) {
                    mcArgs = (String) baseData.get("minecraftArguments");
                }
                if (mcArgs != null && !mcArgs.isEmpty()) {
                    for (Map.Entry<String, String> e : vars.entrySet()) {
                        mcArgs = mcArgs.replace(e.getKey(), e.getValue());
                    }
                    String[] parts = mcArgs.split("\\s+");
                    for (String p : parts) {
                        if (!p.isEmpty()) {
                            if (useRetroFix && "net.minecraft.launchwrapper.AlphaVanillaTweaker".equals(p)) {
                                command.add("retrofix.RetroTweaker");
                            } else {
                                command.add(p);
                            }
                        }
                    }
                } else if (verData.containsKey("arguments")) {
                    Map<String, Object> argsObj = (Map<String, Object>) verData.get("arguments");
                    if (argsObj != null && argsObj.containsKey("game")) {
                        List<Object> gameArgs = (List<Object>) argsObj.get("game");
                        for (Object o : gameArgs) {
                            if (o instanceof String) {
                                String s = (String) o;
                                for (Map.Entry<String, String> e : vars.entrySet()) {
                                    s = s.replace(e.getKey(), e.getValue());
                                }
                                if (useRetroFix && "net.minecraft.launchwrapper.AlphaVanillaTweaker".equals(s)) {
                                    command.add("retrofix.RetroTweaker");
                                } else {
                                    command.add(s);
                                }
                            }
                        }
                    }
                }

                if (standaloneOptiFineJar != null) {
                    command.add("--tweakClass");
                    command.add("optifine.OptiFineTweaker");
                }

                callback.onStatus("Запуск " + displayLabel + "...", 98);
                System.out.println("Executing command: " + String.join(" ", command));

                ProcessBuilder pb = new ProcessBuilder(command);
                pb.directory(instanceDir);
                File logFile = new File(instanceDir, "launcher_game.log");
                long logStartOffset = logFile.exists() ? logFile.length() : 0L;
                long launchStartTime = System.currentTimeMillis();
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));

                Process gameProc = pb.start();
                callback.onStatus("Игра запущена (" + displayLabel + ")", 100);
                callback.onSuccess();

                // Watch game process in background to restore launcher and notify user on crash
                Thread watcher = new Thread(() -> {
                    try {
                        int exitCode = gameProc.waitFor();
                        callback.onGameExited(exitCode);
                        File crashReport = findNewestCrashReport(new File(instanceDir, "crash-reports"), launchStartTime - 2000L);
                        String tail = readLogTail(logFile, logStartOffset);
                        boolean looksLikeCrash = exitCode != 0
                                || crashReport != null
                                || tail.contains("#@!@# Game crashed!")
                                || tail.contains("Unable to launch")
                                || tail.contains("Could not find or load main class");

                        if (looksLikeCrash) {
                            File targetLog = crashReport != null ? crashReport : logFile;
                            File logsDir = crashReport != null ? crashReport.getParentFile() : new File(instanceDir, "logs");
                            if (!logsDir.exists()) {
                                logsDir = instanceDir;
                            }
                            String snippet = extractCrashSnippet(crashReport, tail);
                            callback.onGameCrashed(exitCode, targetLog, logsDir, snippet);
                        }
                    } catch (InterruptedException ignored) {}
                }, "GameProcessWatcher");
                watcher.setDaemon(true);
                watcher.start();

            } catch (Throwable t) {
                t.printStackTrace();
                callback.onError(t.getMessage(), t);
            }
        }).start();
    }

    private static boolean hasAuthlibInClasspath(List<File> classpathFiles) {
        for (File f : classpathFiles) {
            if (f != null && f.getName().toLowerCase(Locale.ROOT).contains("authlib")) {
                return true;
            }
        }
        return false;
    }

    private static void addClasspathUnique(List<File> list, Set<String> seenPaths, File file) {
        String key = file.getAbsolutePath().toLowerCase(Locale.ROOT);
        if (seenPaths.add(key)) {
            list.add(file);
        }
    }

    private static String extractArtifactKey(String mavenCoord) {
        if (mavenCoord == null) return null;
        String[] parts = mavenCoord.split(":");
        if (parts.length < 2) return null;
        if (parts.length >= 4) {
            return parts[0] + ":" + parts[1] + ":" + parts[3];
        }
        return parts[0] + ":" + parts[1];
    }

    private static String mavenCoordToPath(String coord) {
        if (coord == null) return null;
        String ext = "jar";
        int atIdx = coord.indexOf('@');
        if (atIdx != -1) {
            ext = coord.substring(atIdx + 1);
            coord = coord.substring(0, atIdx);
        }
        String[] parts = coord.split(":");
        if (parts.length < 3) return null;
        String group = parts[0].replace('.', '/');
        String artifact = parts[1];
        String version = parts[2];
        String fileName = (parts.length >= 4 && !parts[3].isEmpty())
                ? artifact + "-" + version + "-" + parts[3] + "." + ext
                : artifact + "-" + version + "." + ext;
        return group + "/" + artifact + "/" + version + "/" + fileName;
    }

    private static void downloadLibraryWithMirrors(String primaryUrl, String relPath, File destFile, String expectedSha1) {
        List<String> urls = new ArrayList<>();
        if (primaryUrl != null && !primaryUrl.isEmpty()) {
            urls.add(primaryUrl);
        }
        if (relPath != null && !relPath.isEmpty()) {
            urls.add("https://maven.minecraftforge.net/" + relPath);
            urls.add("https://libraries.minecraft.net/" + relPath);
            urls.add("https://repo1.maven.org/maven2/" + relPath);
        }
        for (int i = 0; i < urls.size(); i++) {
            String u = urls.get(i);
            try {
                MojangAPI.downloadFile(u, destFile, i == 0 ? expectedSha1 : null, null, null);
                if (destFile.exists() && destFile.length() > 0) {
                    return;
                }
            } catch (Exception e) {
                System.err.println("Mirror failed (" + u + "): " + e.getMessage());
            }
        }
    }

    private static File findInstalledForgeDir(File versionsDir, String baseVersionId, String forgeLabel) {
        if (!versionsDir.exists()) return null;
        File[] subDirs = versionsDir.listFiles(File::isDirectory);
        if (subDirs == null) return null;
        String baseLower = baseVersionId.toLowerCase(Locale.ROOT);
        String labelLower = forgeLabel != null ? forgeLabel.toLowerCase(Locale.ROOT) : "";

        for (File d : subDirs) {
            String dLower = d.getName().toLowerCase(Locale.ROOT);
            if (dLower.contains("forge") && dLower.startsWith(baseLower + "-")
                    && (labelLower.isEmpty() || dLower.contains(labelLower))) {
                File jFile = new File(d, d.getName() + ".json");
                if (jFile.exists() && jFile.length() > 0) {
                    return d;
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static File installForgeSilently(File installerJar, File gameDir, File versionsDir, File librariesDir,
                                             String javaExe, String baseVersionId, String forgeLabel,
                                             LaunchCallback callback) throws IOException, InterruptedException {
        try (ZipFile zf = new ZipFile(installerJar)) {
            ZipEntry versionJsonEntry = zf.getEntry("version.json");
            ZipEntry installProfileEntry = zf.getEntry("install_profile.json");

            if (versionJsonEntry != null) {
                // Modern spec-0/1 installer (e.g. 1.12.2-14.23.5.2859)
                Map<String, Object> profile = installProfileEntry != null
                        ? SimpleJson.parseObject(readZipEntryUtf8(zf, installProfileEntry))
                        : Collections.emptyMap();
                List<Object> processors = (List<Object>) profile.get("processors");

                if (processors == null || processors.isEmpty()) {
                    // Pure Java instant silent installation!
                    String versionJsonStr = readZipEntryUtf8(zf, versionJsonEntry);
                    Map<String, Object> verMap = SimpleJson.parseObject(versionJsonStr);
                    String id = (String) verMap.get("id");
                    if (id == null || id.isEmpty()) {
                        id = baseVersionId + "-forge-" + forgeLabel;
                    }
                    File targetDir = new File(versionsDir, id);
                    targetDir.mkdirs();
                    Files.write(new File(targetDir, id + ".json").toPath(), versionJsonStr.getBytes(StandardCharsets.UTF_8));

                    // Extract all maven/ entries into libraries/
                    Enumeration<? extends ZipEntry> entries = zf.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry e = entries.nextElement();
                        if (!e.isDirectory() && e.getName().startsWith("maven/")) {
                            String rel = e.getName().substring("maven/".length());
                            if (!rel.isEmpty()) {
                                File out = new File(librariesDir, rel);
                                extractSingleEntry(zf, e, out);
                            }
                        }
                    }
                    return targetDir;
                }
            } else if (installProfileEntry != null) {
                // Legacy Forge installer (1.6.1 - 1.12.1): install_profile.json has install + versionInfo
                Map<String, Object> profile = SimpleJson.parseObject(readZipEntryUtf8(zf, installProfileEntry));
                Map<String, Object> installObj = (Map<String, Object>) profile.get("install");
                Map<String, Object> versionInfo = (Map<String, Object>) profile.get("versionInfo");
                if (installObj != null && versionInfo != null) {
                    String targetId = (String) installObj.get("target");
                    if (targetId == null || targetId.isEmpty()) {
                        targetId = (String) versionInfo.get("id");
                    }
                    String filePath = (String) installObj.get("filePath");
                    String mavenPath = mavenCoordToPath((String) installObj.get("path"));

                    if (filePath != null && mavenPath != null) {
                        ZipEntry universalEntry = zf.getEntry(filePath);
                        if (universalEntry != null) {
                            extractSingleEntry(zf, universalEntry, new File(librariesDir, mavenPath));
                        }
                    }

                    File targetDir = new File(versionsDir, targetId);
                    targetDir.mkdirs();
                    String verJson = SimpleJson.toJson(versionInfo);
                    Files.write(new File(targetDir, targetId + ".json").toPath(), verJson.getBytes(StandardCharsets.UTF_8));
                    return targetDir;
                }
            }
        }

        // Fallback: headless --installClient (for any unusual Forge installer with processors)
        File profilesFile = new File(gameDir, "launcher_profiles.json");
        if (!profilesFile.exists()) {
            Files.write(profilesFile.toPath(), "{\"profiles\":{}}".getBytes(StandardCharsets.UTF_8));
        }
        ProcessBuilder pb = new ProcessBuilder(javaExe, "-jar", installerJar.getAbsolutePath(), "--installClient", gameDir.getAbsolutePath());
        pb.directory(gameDir);
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.contains("Downloading") || line.contains("Extracting") || line.contains("Building")) {
                    String shortLine = line.length() > 46 ? line.substring(0, 46) + "..." : line;
                    callback.onStatus("Forge: " + shortLine, 39);
                }
            }
        }
        proc.waitFor();
        return findInstalledForgeDir(versionsDir, baseVersionId, forgeLabel);
    }

    private static String readZipEntryUtf8(ZipFile zf, ZipEntry entry) throws IOException {
        try (InputStream in = zf.getInputStream(entry);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            return out.toString("UTF-8");
        }
    }

    private static void extractSingleEntry(ZipFile zf, ZipEntry entry, File destFile) throws IOException {
        File parent = destFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (InputStream in = zf.getInputStream(entry);
             FileOutputStream out = new FileOutputStream(destFile)) {
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
        }
    }

    private static void mergeLegacyJarMod(File baseClientJar, File modZip, File outputJar) throws IOException {
        File temp = new File(outputJar.getAbsolutePath() + ".tmp");
        Set<String> written = new HashSet<>();
        byte[] buf = new byte[16384];

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(temp))) {
            // 1. Write all mod entries first (overrides vanilla)
            try (ZipInputStream modIn = new ZipInputStream(new FileInputStream(modZip))) {
                ZipEntry e;
                while ((e = modIn.getNextEntry()) != null) {
                    String name = e.getName();
                    if (name.startsWith("META-INF/")) continue;
                    if (!written.add(name)) continue;
                    zos.putNextEntry(new ZipEntry(name));
                    if (!e.isDirectory()) {
                        int r;
                        while ((r = modIn.read(buf)) > 0) zos.write(buf, 0, r);
                    }
                    zos.closeEntry();
                }
            }
            // 2. Write remaining vanilla entries (excluding META-INF signatures)
            try (ZipInputStream baseIn = new ZipInputStream(new FileInputStream(baseClientJar))) {
                ZipEntry e;
                while ((e = baseIn.getNextEntry()) != null) {
                    String name = e.getName();
                    if (name.startsWith("META-INF/")) continue;
                    if (!written.add(name)) continue;
                    zos.putNextEntry(new ZipEntry(name));
                    if (!e.isDirectory()) {
                        int r;
                        while ((r = baseIn.read(buf)) > 0) zos.write(buf, 0, r);
                    }
                    zos.closeEntry();
                }
            }
        }
        Files.move(temp.toPath(), outputJar.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void runOptiFinePatcher(String javaExe, File installerJar, File baseClientJar, File outPatchedJar) throws IOException, InterruptedException {
        File tempOut = new File(outPatchedJar.getAbsolutePath() + ".tmp");
        ProcessBuilder pb = new ProcessBuilder(
                javaExe,
                "-cp", installerJar.getAbsolutePath(),
                "optifine.Patcher",
                baseClientJar.getAbsolutePath(),
                installerJar.getAbsolutePath(),
                tempOut.getAbsolutePath()
        );
        pb.redirectErrorStream(true);
        Process p = pb.start();
        StringBuilder out = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) {
                out.append(line).append('\n');
            }
        }
        int exit = p.waitFor();
        if (exit != 0 || !tempOut.exists() || tempOut.length() < 100_000) {
            tempOut.delete();
            throw new IOException("Ошибка патчинга OptiFine (код " + exit + "): " + out.toString().trim());
        }
        Files.move(tempOut.toPath(), outPatchedJar.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void cleanupManagedOptiFine(File modsDir) {
        if (!modsDir.exists() || !modsDir.isDirectory()) return;
        File[] files = modsDir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile() && f.getName().startsWith(MANAGED_OPTIFINE_PREFIX)) {
                f.delete();
            }
        }
    }

    private static boolean hasUserOptiFineForVersion(File modsDir, String mcVersion) {
        File[] files = modsDir.listFiles();
        if (files == null) return false;
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (!n.startsWith(MANAGED_OPTIFINE_PREFIX.toLowerCase(Locale.ROOT))
                    && n.contains("optifine") && n.endsWith(".jar") && n.contains(mcVersion.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static String syncAssets(File gameDir, File assetsDir, File indexFile, String assetIndexId, LaunchCallback callback) {
        try {
            String jsonStr = new String(Files.readAllBytes(indexFile.toPath()), StandardCharsets.UTF_8);
            Map<String, Object> indexData = SimpleJson.parseObject(jsonStr);
            boolean isVirtual = Boolean.TRUE.equals(indexData.get("virtual"));
            boolean mapToResources = Boolean.TRUE.equals(indexData.get("map_to_resources"));

            Map<String, Object> objects = (Map<String, Object>) indexData.get("objects");
            if (objects == null || objects.isEmpty()) {
                return assetsDir.getAbsolutePath();
            }

            File objectsDir = new File(assetsDir, "objects");
            File virtualDir = new File(assetsDir, "virtual/" + assetIndexId);
            File resourcesDir = new File(gameDir, "resources");

            Map<String, Long> missingHashes = new LinkedHashMap<>();
            for (Object valObj : objects.values()) {
                if (!(valObj instanceof Map)) continue;
                Map<String, Object> val = (Map<String, Object>) valObj;
                String hash = (String) val.get("hash");
                if (hash == null || hash.length() < 2) continue;
                long size = val.get("size") instanceof Number ? ((Number) val.get("size")).longValue() : -1L;

                File objFile = new File(objectsDir, hash.substring(0, 2) + "/" + hash);
                if (!objFile.exists() || (size > 0 && objFile.length() != size)) {
                    missingHashes.put(hash, size);
                }
            }

            if (!missingHashes.isEmpty()) {
                int total = missingHashes.size();
                AtomicInteger done = new AtomicInteger(0);
                ExecutorService pool = Executors.newFixedThreadPool(12);
                List<Future<?>> futures = new ArrayList<>();

                callback.onStatus("Скачивание звуков и ресурсов (0/" + total + ")...", 80);

                for (Map.Entry<String, Long> entry : missingHashes.entrySet()) {
                    final String hash = entry.getKey();
                    final long expectedSize = entry.getValue();
                    futures.add(pool.submit(() -> {
                        String sub = hash.substring(0, 2);
                        File objFile = new File(objectsDir, sub + "/" + hash);
                        String url = "https://resources.download.minecraft.net/" + sub + "/" + hash;
                        try {
                            MojangAPI.downloadFile(url, objFile, null, null, null);
                            if (expectedSize > 0 && objFile.exists() && objFile.length() != expectedSize) {
                                MojangAPI.downloadFile(url, objFile, null, null, null);
                            }
                        } catch (Exception e) {
                            System.err.println("Asset download failed (" + hash + "): " + e.getMessage());
                        }
                        int count = done.incrementAndGet();
                        if (count == total || count % 15 == 0) {
                            int pct = 80 + (int) ((count * 14.0) / total);
                            callback.onStatus("Скачивание звуков и ресурсов (" + count + "/" + total + ")...", pct);
                        }
                    }));
                }

                for (Future<?> f : futures) {
                    try {
                        f.get();
                    } catch (Exception ignored) {}
                }
                pool.shutdown();
            }

            if (mapToResources || isVirtual) {
                for (Map.Entry<String, Object> entry : objects.entrySet()) {
                    String key = entry.getKey();
                    if (!(entry.getValue() instanceof Map)) continue;
                    Map<String, Object> val = (Map<String, Object>) entry.getValue();
                    String hash = (String) val.get("hash");
                    if (hash == null || hash.length() < 2) continue;

                    File objFile = new File(objectsDir, hash.substring(0, 2) + "/" + hash);
                    if (!objFile.exists()) continue;

                    if (mapToResources) {
                        File resTarget = new File(resourcesDir, key);
                        copyIfNeeded(objFile, resTarget);
                        if (key.startsWith("icons/")) {
                            copyIfNeeded(objFile, new File(assetsDir, key));
                        }
                    }
                    if (isVirtual) {
                        File virtTarget = new File(virtualDir, key);
                        copyIfNeeded(objFile, virtTarget);
                    }
                }
            }

            return isVirtual ? virtualDir.getAbsolutePath() : assetsDir.getAbsolutePath();
        } catch (Exception e) {
            System.err.println("Failed to sync assets: " + e.getMessage());
            return assetsDir.getAbsolutePath();
        }
    }

    private static void copyIfNeeded(File src, File dst) {
        try {
            if (dst.exists() && dst.length() == src.length()) {
                return;
            }
            File parent = dst.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not copy asset " + dst.getName() + ": " + e.getMessage());
        }
    }

    private static File ensureRetroFixJar(File targetJar) {
        return ensureBundledJar("/resources/retrofix-1.0.jar", targetJar);
    }

    private static File ensureBundledJar(String resourcePath, File targetJar) {
        try (InputStream in = GameLauncher.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return targetJar.exists() ? targetJar : null;
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            byte[] expected = baos.toByteArray();
            if (targetJar.exists() && targetJar.length() == expected.length) {
                byte[] current = Files.readAllBytes(targetJar.toPath());
                if (Arrays.equals(current, expected)) {
                    return targetJar;
                }
            }
            File parent = targetJar.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            Files.write(targetJar.toPath(), expected);
            return targetJar;
        } catch (Exception e) {
            System.err.println("Could not prepare resource jar " + resourcePath + ": " + e.getMessage());
            return targetJar.exists() ? targetJar : null;
        }
    }

    private static File findNewestCrashReport(File crashReportsDir, long minTimestamp) {
        if (crashReportsDir == null || !crashReportsDir.exists() || !crashReportsDir.isDirectory()) {
            return null;
        }
        File[] files = crashReportsDir.listFiles((dir, name) -> name.endsWith(".txt"));
        if (files == null || files.length == 0) {
            return null;
        }
        File newest = null;
        for (File f : files) {
            if (f.lastModified() >= minTimestamp) {
                if (newest == null || f.lastModified() > newest.lastModified()) {
                    newest = f;
                }
            }
        }
        return newest;
    }

    private static String readLogTail(File logFile, long offset) {
        if (logFile == null || !logFile.exists() || logFile.length() <= offset) {
            return "";
        }
        try (RandomAccessFile raf = new RandomAccessFile(logFile, "r")) {
            long start = Math.max(offset, logFile.length() - 65536L);
            raf.seek(start);
            byte[] buf = new byte[(int) (logFile.length() - start)];
            int read = raf.read(buf);
            return read > 0 ? new String(buf, 0, read, StandardCharsets.UTF_8) : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static String extractCrashSnippet(File crashReport, String logTail) {
        try {
            if (crashReport != null && crashReport.exists()) {
                List<String> lines = Files.readAllLines(crashReport.toPath(), StandardCharsets.UTF_8);
                StringBuilder sb = new StringBuilder();
                int limit = Math.min(lines.size(), 22);
                for (int i = 0; i < limit; i++) {
                    sb.append(lines.get(i)).append('\n');
                }
                return sb.toString().trim();
            }
        } catch (Exception ignored) {}

        if (logTail == null || logTail.trim().isEmpty()) {
            return "Лог пуст. Откройте файл логов для подробностей.";
        }
        String[] lines = logTail.split("\\r?\\n");
        int start = Math.max(0, lines.length - 18);
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString().trim();
    }
}
