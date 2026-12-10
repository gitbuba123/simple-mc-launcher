package launcher;

import java.io.*;
import java.nio.file.Paths;
import java.util.Properties;

public class Config {
    private static final String CONFIG_FILE_NAME = "launcher_classic.properties";

    private String username = "Player";
    private String authMode = "offline"; // "offline" or "ely"
    private boolean useElySkins = true;
    private String elyUsername = "";
    private String elyUuid = "";
    private String elyAccessToken = "";
    private String elyClientToken = "";
    private String version = "1.12.2";
    private boolean useForge = false;
    private boolean useOptiFine = false;
    private boolean showOldVersions = false;
    private boolean showAprilFools = false;
    private boolean forceUpdate = false;
    private int ramMb = 0; // 0 = auto-select based on PC hardware
    private String performancePreset = "auto";
    private String customJvmArgs = "";
    private String javaPath = "auto";
    private String gameDir = getDefaultGameDir();
    private boolean showLogo = true;
    private boolean minimizeOnLaunch = true;
    private String language = I18n.detectDefaultLang();
    private String activeProfileId = ProfileManager.DEFAULT_ID;
    private String curseForgeApiKey = "";

    public static String getDefaultGameDir() {
        String appdata = System.getenv("APPDATA");
        if (appdata != null) {
            return Paths.get(appdata, ".minecraft").toString();
        }
        String userHome = System.getProperty("user.home", ".");
        return Paths.get(userHome, ".minecraft").toString();
    }

    private File getConfigFile() {
        return new File(gameDir, CONFIG_FILE_NAME);
    }

    public void load() {
        File file = getConfigFile();
        if (!file.exists()) {
            I18n.setLanguage(language);
            return;
        }

        Properties props = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            props.load(in);
            username = props.getProperty("username", username);
            authMode = props.getProperty("authMode", authMode);
            useElySkins = Boolean.parseBoolean(props.getProperty("useElySkins", "true"));
            elyUsername = props.getProperty("elyUsername", "");
            elyUuid = props.getProperty("elyUuid", "");
            elyAccessToken = props.getProperty("elyAccessToken", "");
            elyClientToken = props.getProperty("elyClientToken", "");
            if ("ely".equalsIgnoreCase(authMode) && !hasElySession()) {
                authMode = "offline";
            }
            String savedVer = props.getProperty("version", version);

            boolean migratedForge = false;
            if (savedVer != null && savedVer.endsWith("-Forge")) {
                savedVer = savedVer.substring(0, savedVer.length() - "-Forge".length());
                migratedForge = true;
            }
            if (savedVer == null || !MojangAPI.isAtMost1_12_2(savedVer)) {
                savedVer = "1.12.2";
                migratedForge = false;
            }
            version = savedVer;

            if (props.containsKey("useForge")) {
                useForge = Boolean.parseBoolean(props.getProperty("useForge", "false"));
            } else {
                useForge = migratedForge;
            }
            useOptiFine = useForge && Boolean.parseBoolean(props.getProperty("useOptiFine", "false"));
            showOldVersions = Boolean.parseBoolean(props.getProperty("showOldVersions", "false"));
            showAprilFools = Boolean.parseBoolean(props.getProperty("showAprilFools", "false"));
            forceUpdate = Boolean.parseBoolean(props.getProperty("forceUpdate", "false"));
            try {
                ramMb = Integer.parseInt(props.getProperty("ramMb", String.valueOf(ramMb)));
            } catch (NumberFormatException ignored) {}
            performancePreset = props.getProperty("performancePreset", performancePreset);
            customJvmArgs = props.getProperty("customJvmArgs", customJvmArgs);
            javaPath = props.getProperty("javaPath", javaPath);
            gameDir = props.getProperty("gameDir", gameDir);
            showLogo = Boolean.parseBoolean(props.getProperty("showLogo", "true"));
            minimizeOnLaunch = Boolean.parseBoolean(props.getProperty("minimizeOnLaunch", "true"));
            language = props.getProperty("language", language);
            activeProfileId = props.getProperty("activeProfileId", ProfileManager.DEFAULT_ID);
            curseForgeApiKey = props.getProperty("curseForgeApiKey", "");
            I18n.setLanguage(language);
        } catch (IOException e) {
            System.err.println("Could not load config: " + e.getMessage());
        }
    }

    public void save() {
        File dir = new File(gameDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File file = getConfigFile();
        Properties props = new Properties();
        props.setProperty("username", username);
        props.setProperty("authMode", authMode);
        props.setProperty("useElySkins", String.valueOf(useElySkins));
        props.setProperty("elyUsername", elyUsername != null ? elyUsername : "");
        props.setProperty("elyUuid", elyUuid != null ? elyUuid : "");
        props.setProperty("elyAccessToken", elyAccessToken != null ? elyAccessToken : "");
        props.setProperty("elyClientToken", elyClientToken != null ? elyClientToken : "");
        props.setProperty("version", version);
        props.setProperty("useForge", String.valueOf(useForge));
        props.setProperty("useOptiFine", String.valueOf(useOptiFine));
        props.setProperty("showOldVersions", String.valueOf(showOldVersions));
        props.setProperty("showAprilFools", String.valueOf(showAprilFools));
        props.setProperty("forceUpdate", String.valueOf(forceUpdate));
        props.setProperty("ramMb", String.valueOf(ramMb));
        props.setProperty("performancePreset", performancePreset);
        props.setProperty("customJvmArgs", customJvmArgs);
        props.setProperty("javaPath", javaPath);
        props.setProperty("gameDir", gameDir);
        props.setProperty("showLogo", String.valueOf(showLogo));
        props.setProperty("minimizeOnLaunch", String.valueOf(minimizeOnLaunch));
        props.setProperty("language", language != null ? language : I18n.detectDefaultLang());
        props.setProperty("activeProfileId", activeProfileId != null ? activeProfileId : ProfileManager.DEFAULT_ID);
        props.setProperty("curseForgeApiKey", curseForgeApiKey != null ? curseForgeApiKey : "");

        try (OutputStream out = new FileOutputStream(file)) {
            props.store(out, "Classic Minecraft Launcher Configuration");
        } catch (IOException e) {
            System.err.println("Could not save config: " + e.getMessage());
        }
    }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getAuthMode() { return authMode; }
    public void setAuthMode(String authMode) { this.authMode = authMode; }

    public boolean isElyMode() {
        return "ely".equalsIgnoreCase(authMode) && hasElySession();
    }

    public boolean hasElySession() {
        return elyUsername != null && !elyUsername.trim().isEmpty()
                && elyUuid != null && !elyUuid.trim().isEmpty()
                && elyAccessToken != null && !elyAccessToken.trim().isEmpty();
    }

    public void clearElySession() {
        this.authMode = "offline";
        this.elyUsername = "";
        this.elyUuid = "";
        this.elyAccessToken = "";
    }

    public boolean isUseElySkins() { return useElySkins; }
    public void setUseElySkins(boolean useElySkins) { this.useElySkins = useElySkins; }

    public String getElyUsername() { return elyUsername; }
    public void setElyUsername(String elyUsername) { this.elyUsername = elyUsername; }

    public String getElyUuid() { return elyUuid; }
    public void setElyUuid(String elyUuid) { this.elyUuid = elyUuid; }

    public String getElyAccessToken() { return elyAccessToken; }
    public void setElyAccessToken(String elyAccessToken) { this.elyAccessToken = elyAccessToken; }

    public String getElyClientToken() { return elyClientToken; }
    public void setElyClientToken(String elyClientToken) { this.elyClientToken = elyClientToken; }

    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }

    public boolean isUseForge() { return useForge; }
    public void setUseForge(boolean useForge) { this.useForge = useForge; }

    public boolean isUseOptiFine() { return useOptiFine; }
    public void setUseOptiFine(boolean useOptiFine) { this.useOptiFine = useOptiFine; }

    public boolean isShowOldVersions() { return showOldVersions; }
    public void setShowOldVersions(boolean showOldVersions) { this.showOldVersions = showOldVersions; }

    public boolean isShowAprilFools() { return showAprilFools; }
    public void setShowAprilFools(boolean showAprilFools) { this.showAprilFools = showAprilFools; }

    public boolean isForceUpdate() { return forceUpdate; }
    public void setForceUpdate(boolean forceUpdate) { this.forceUpdate = forceUpdate; }

    public int getRamMb() { return ramMb; }
    public void setRamMb(int ramMb) { this.ramMb = ramMb; }

    public String getPerformancePreset() { return performancePreset; }
    public void setPerformancePreset(String performancePreset) {
        this.performancePreset = (performancePreset == null || performancePreset.trim().isEmpty()) ? "auto" : performancePreset.trim();
    }

    public String getCustomJvmArgs() { return customJvmArgs; }
    public void setCustomJvmArgs(String customJvmArgs) {
        this.customJvmArgs = customJvmArgs != null ? customJvmArgs.trim() : "";
    }

    public String getJavaPath() { return javaPath; }
    public void setJavaPath(String javaPath) { this.javaPath = javaPath; }

    public String getGameDir() { return gameDir; }
    public void setGameDir(String gameDir) { this.gameDir = gameDir; }

    public boolean isShowLogo() { return showLogo; }
    public void setShowLogo(boolean showLogo) { this.showLogo = showLogo; }

    public boolean isMinimizeOnLaunch() { return minimizeOnLaunch; }
    public void setMinimizeOnLaunch(boolean minimizeOnLaunch) { this.minimizeOnLaunch = minimizeOnLaunch; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) {
        this.language = "en".equalsIgnoreCase(language) ? "en" : "ru";
        I18n.setLanguage(this.language);
    }

    public String getActiveProfileId() {
        return (activeProfileId == null || activeProfileId.trim().isEmpty()) ? ProfileManager.DEFAULT_ID : activeProfileId;
    }

    public void setActiveProfileId(String id) {
        this.activeProfileId = (id == null || id.trim().isEmpty()) ? ProfileManager.DEFAULT_ID : id.trim();
    }

    public File getActiveInstanceDir() {
        return ProfileManager.getInstanceDir(new File(gameDir), getActiveProfileId());
    }

    public String getCurseForgeApiKey() { return curseForgeApiKey != null ? curseForgeApiKey : ""; }
    public void setCurseForgeApiKey(String key) { this.curseForgeApiKey = key != null ? key.trim() : ""; }
}
