package launcher;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ProfileManager {

    public static final String DEFAULT_ID = "default";
    private static final String PROFILE_FILE = "profile.properties";
    private static final String INSTANCES_DIR = "instances";

    public static class Profile {
        public final String id;
        public String name;
        public String version;
        public boolean useForge;
        public boolean useOptiFine;
        public int ramMb; // 0 = auto
        public String performancePreset;
        public String customJvmArgs;

        public Profile(String id, String name, String version, boolean useForge, boolean useOptiFine,
                       int ramMb, String performancePreset, String customJvmArgs) {
            this.id = id;
            this.name = name;
            this.version = (version == null || version.trim().isEmpty()) ? "1.12.2" : version.trim();
            this.useForge = useForge;
            this.useOptiFine = useForge && useOptiFine;
            this.ramMb = ramMb;
            this.performancePreset = (performancePreset == null || performancePreset.trim().isEmpty()) ? "auto" : performancePreset.trim();
            this.customJvmArgs = customJvmArgs != null ? customJvmArgs.trim() : "";
        }

        public boolean isDefault() {
            return DEFAULT_ID.equals(id);
        }

        public String getDisplayName() {
            if (isDefault()) {
                return I18n.t("prof.default_name");
            }
            return name != null && !name.trim().isEmpty() ? name : id;
        }

        public String getBadgesText() {
            StringBuilder sb = new StringBuilder(version);
            if (useForge) sb.append(" + Forge");
            if (useForge && useOptiFine) sb.append(" + OF");
            return sb.toString();
        }

        @Override
        public String toString() {
            if (isDefault()) {
                return getDisplayName();
            }
            return getDisplayName() + "  [" + version + (useForge ? " Forge" : "") + "]";
        }
    }

    public static File getInstancesRoot(File baseGameDir) {
        return new File(baseGameDir, INSTANCES_DIR);
    }

    public static File getInstanceDir(File baseGameDir, String profileId) {
        if (profileId == null || profileId.trim().isEmpty() || DEFAULT_ID.equals(profileId)) {
            return baseGameDir;
        }
        return new File(getInstancesRoot(baseGameDir), sanitizeId(profileId));
    }

    public static List<Profile> listProfiles(File baseGameDir, Config config) {
        List<Profile> list = new ArrayList<>();
        list.add(buildDefaultProfile(baseGameDir, config));

        File root = getInstancesRoot(baseGameDir);
        if (root.exists() && root.isDirectory()) {
            File[] dirs = root.listFiles(File::isDirectory);
            if (dirs != null) {
                Arrays.sort(dirs, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
                for (File d : dirs) {
                    File pf = new File(d, PROFILE_FILE);
                    if (pf.exists()) {
                        Profile p = readProfileFile(d.getName(), pf);
                        if (p != null) {
                            list.add(p);
                        }
                    }
                }
            }
        }
        return list;
    }

    public static Profile buildDefaultProfile(Config config) {
        return buildDefaultProfile(new File(config.getGameDir()), config);
    }

    public static Profile buildDefaultProfile(File baseGameDir, Config config) {
        File defMeta = new File(getInstancesRoot(baseGameDir), "_default.properties");
        if (defMeta.exists()) {
            Profile loaded = readProfileFile(DEFAULT_ID, defMeta);
            if (loaded != null) {
                loaded.name = I18n.t("prof.default_name");
                return loaded;
            }
        }
        return new Profile(
                DEFAULT_ID,
                I18n.t("prof.default_name"),
                config.getVersion(),
                config.isUseForge(),
                config.isUseOptiFine(),
                config.getRamMb(),
                config.getPerformancePreset(),
                config.getCustomJvmArgs()
        );
    }

    public static Profile findProfile(File baseGameDir, String id, Config config) {
        if (id == null || id.trim().isEmpty() || DEFAULT_ID.equals(id)) {
            return buildDefaultProfile(baseGameDir, config);
        }
        File dir = getInstanceDir(baseGameDir, id);
        File pf = new File(dir, PROFILE_FILE);
        if (pf.exists()) {
            Profile p = readProfileFile(dir.getName(), pf);
            if (p != null) return p;
        }
        return buildDefaultProfile(baseGameDir, config);
    }

    public static void saveProfile(File baseGameDir, Profile profile, Config config) throws IOException {
        if (profile == null) return;
        if (profile.isDefault()) {
            File root = getInstancesRoot(baseGameDir);
            if (!root.exists()) root.mkdirs();
            writeProfileFile(new File(root, "_default.properties"), profile);
            config.setVersion(profile.version);
            config.setUseForge(profile.useForge);
            config.setUseOptiFine(profile.useForge && profile.useOptiFine);
            config.setRamMb(profile.ramMb);
            config.setPerformancePreset(profile.performancePreset);
            config.setCustomJvmArgs(profile.customJvmArgs);
            config.save();
            return;
        }
        File dir = getInstanceDir(baseGameDir, profile.id);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        writeProfileFile(new File(dir, PROFILE_FILE), profile);
    }

    public static Profile createProfile(File baseGameDir, String name, String version,
                                        boolean useForge, boolean useOptiFine,
                                        int ramMb, String performancePreset, String customJvmArgs) throws IOException {
        String cleanName = (name == null || name.trim().isEmpty()) ? "New Profile" : name.trim();
        String id = generateUniqueId(baseGameDir, cleanName);
        File dir = getInstanceDir(baseGameDir, id);
        dir.mkdirs();
        new File(dir, "mods").mkdirs();
        new File(dir, "resourcepacks").mkdirs();

        Profile p = new Profile(id, cleanName, version, useForge, useOptiFine, ramMb, performancePreset, customJvmArgs);
        writeProfileFile(new File(dir, PROFILE_FILE), p);
        return p;
    }

    public static Profile duplicateProfile(File baseGameDir, Profile source, String newName, boolean copySaves) throws IOException {
        Profile created = createProfile(baseGameDir, newName, source.version, source.useForge, source.useOptiFine,
                source.ramMb, source.performancePreset, source.customJvmArgs);
        File srcDir = getInstanceDir(baseGameDir, source.id);
        File dstDir = getInstanceDir(baseGameDir, created.id);

        String[] dirsToCopy = copySaves
                ? new String[]{"mods", "config", "resourcepacks", "texturepacks", "shaderpacks", "saves"}
                : new String[]{"mods", "config", "resourcepacks", "texturepacks", "shaderpacks"};
        for (String sub : dirsToCopy) {
            File s = new File(srcDir, sub);
            if (s.exists() && s.isDirectory()) {
                copyDirectory(s, new File(dstDir, sub));
            }
        }
        for (String fn : new String[]{"options.txt", "optionsof.txt", "servers.dat"}) {
            File sf = new File(srcDir, fn);
            if (sf.exists() && sf.isFile()) {
                Files.copy(sf.toPath(), new File(dstDir, fn).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return created;
    }

    public static void renameProfile(File baseGameDir, Profile profile, String newName) throws IOException {
        if (profile == null || profile.isDefault()) return;
        String clean = newName != null ? newName.trim() : "";
        if (clean.isEmpty()) return;
        profile.name = clean;
        File dir = getInstanceDir(baseGameDir, profile.id);
        writeProfileFile(new File(dir, PROFILE_FILE), profile);
    }

    public static void deleteProfile(File baseGameDir, Profile profile) {
        if (profile == null || profile.isDefault()) return;
        File dir = getInstanceDir(baseGameDir, profile.id);
        if (dir.exists()) {
            deleteRecursively(dir);
        }
    }

    public static int countProfileMods(File baseGameDir, Profile profile) {
        File modsDir = new File(getInstanceDir(baseGameDir, profile.id), "mods");
        if (!modsDir.exists() || !modsDir.isDirectory()) return 0;
        File[] files = modsDir.listFiles();
        if (files == null) return 0;
        int count = 0;
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName();
            if (n.startsWith("_launcher_OptiFine_")) continue;
            String lower = n.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".jar") || lower.endsWith(".zip")
                    || lower.endsWith(".jar.disabled") || lower.endsWith(".zip.disabled")) {
                count++;
            }
        }
        return count;
    }

    public static void exportProfileZip(File baseGameDir, Profile profile, File outZip, boolean includeSaves) throws IOException {
        File instDir = getInstanceDir(baseGameDir, profile.id);
        File parent = outZip.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outZip), StandardCharsets.UTF_8)) {
            // 1. Write fresh profile.properties inside ZIP root
            Properties props = profileToProperties(profile);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (OutputStreamWriter w = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {
                props.store(w, "Simple Minecraft Launcher Modpack Profile");
            }
            zos.putNextEntry(new ZipEntry(PROFILE_FILE));
            zos.write(baos.toByteArray());
            zos.closeEntry();

            // 2. Pack selected subdirectories (skipping heavy game files, logs, caches, managed OptiFine)
            List<String> folders = new ArrayList<>(Arrays.asList("mods", "config", "resourcepacks", "texturepacks", "shaderpacks"));
            if (includeSaves) {
                folders.add("saves");
            }
            byte[] buf = new byte[16384];
            for (String sub : folders) {
                File dir = new File(instDir, sub);
                if (dir.exists() && dir.isDirectory()) {
                    zipDirectoryRecursive(dir, sub, zos, buf);
                }
            }

            // 3. Pack lightweight client config files if present
            for (String fn : new String[]{"options.txt", "optionsof.txt", "servers.dat"}) {
                File f = new File(instDir, fn);
                if (f.exists() && f.isFile()) {
                    zos.putNextEntry(new ZipEntry(fn));
                    try (InputStream in = new FileInputStream(f)) {
                        int r;
                        while ((r = in.read(buf)) != -1) zos.write(buf, 0, r);
                    }
                    zos.closeEntry();
                }
            }
        }
    }

    public static Profile importProfileZip(File baseGameDir, File inZip) throws IOException {
        if (inZip == null || !inZip.exists() || !inZip.isFile()) {
            throw new IOException("ZIP file not found");
        }

        // Pass 1: Look for profile.properties inside ZIP
        Properties meta = null;
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(inZip), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory() && PROFILE_FILE.equalsIgnoreCase(entry.getName().replace('\\', '/'))) {
                    meta = new Properties();
                    meta.load(new InputStreamReader(zis, StandardCharsets.UTF_8));
                    break;
                }
            }
        }

        String fallbackName = inZip.getName();
        if (fallbackName.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            fallbackName = fallbackName.substring(0, fallbackName.length() - 4);
        }

        String name = meta != null ? meta.getProperty("name", fallbackName) : fallbackName;
        String version = meta != null ? meta.getProperty("version", "1.12.2") : "1.12.2";
        if (!MojangAPI.isAtMost1_12_2(version)) {
            version = "1.12.2";
        }
        boolean useForge = meta != null ? Boolean.parseBoolean(meta.getProperty("useForge", "true")) : true;
        boolean useOptiFine = meta != null && Boolean.parseBoolean(meta.getProperty("useOptiFine", "false"));
        int ramMb = 0;
        if (meta != null) {
            try { ramMb = Integer.parseInt(meta.getProperty("ramMb", "0")); } catch (Exception ignored) {}
        }
        String preset = meta != null ? meta.getProperty("performancePreset", "auto") : "auto";
        String jvm = meta != null ? meta.getProperty("customJvmArgs", "") : "";

        Profile created = createProfile(baseGameDir, name, version, useForge, useOptiFine, ramMb, preset, jvm);
        File targetDir = getInstanceDir(baseGameDir, created.id);
        Path targetRoot = targetDir.toPath().toAbsolutePath().normalize();

        // Pass 2: Extract entries safely (with zip-slip protection)
        byte[] buf = new byte[16384];
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(inZip), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName().replace('\\', '/');
                while (entryName.startsWith("/")) entryName = entryName.substring(1);
                if (entryName.isEmpty() || entryName.contains("..")) continue;
                if (PROFILE_FILE.equalsIgnoreCase(entryName)) continue;

                // If ZIP has bare .jar mod files at root without profile.properties, put them into mods/
                if (meta == null && !entryName.contains("/") && entryName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                    entryName = "mods/" + entryName;
                }

                Path dest = targetRoot.resolve(entryName).normalize();
                if (!dest.startsWith(targetRoot)) continue;

                if (entry.isDirectory()) {
                    Files.createDirectories(dest);
                } else {
                    if (dest.getParent() != null) {
                        Files.createDirectories(dest.getParent());
                    }
                    try (OutputStream out = Files.newOutputStream(dest)) {
                        int r;
                        while ((r = zis.read(buf)) != -1) out.write(buf, 0, r);
                    }
                }
            }
        }
        return created;
    }

    private static void zipDirectoryRecursive(File dir, String zipPrefix, ZipOutputStream zos, byte[] buf) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            String name = child.getName();
            if (name.startsWith("_launcher_OptiFine_") || "session.lock".equalsIgnoreCase(name)) {
                continue;
            }
            String entryPath = zipPrefix + "/" + name;
            if (child.isDirectory()) {
                zipDirectoryRecursive(child, entryPath, zos, buf);
            } else {
                zos.putNextEntry(new ZipEntry(entryPath));
                try (InputStream in = new FileInputStream(child)) {
                    int r;
                    while ((r = in.read(buf)) != -1) zos.write(buf, 0, r);
                }
                zos.closeEntry();
            }
        }
    }

    private static Profile readProfileFile(String id, File file) {
        Properties props = new Properties();
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            props.load(r);
            String name = props.getProperty("name", id);
            String version = props.getProperty("version", "1.12.2");
            if (!MojangAPI.isAtMost1_12_2(version)) {
                version = "1.12.2";
            }
            boolean useForge = Boolean.parseBoolean(props.getProperty("useForge", "false"));
            boolean useOptiFine = useForge && Boolean.parseBoolean(props.getProperty("useOptiFine", "false"));
            int ramMb = 0;
            try { ramMb = Integer.parseInt(props.getProperty("ramMb", "0")); } catch (Exception ignored) {}
            String preset = props.getProperty("performancePreset", "auto");
            String jvm = props.getProperty("customJvmArgs", "");
            return new Profile(id, name, version, useForge, useOptiFine, ramMb, preset, jvm);
        } catch (Exception e) {
            return null;
        }
    }

    private static Properties profileToProperties(Profile p) {
        Properties props = new Properties();
        props.setProperty("name", p.getDisplayName());
        props.setProperty("version", p.version);
        props.setProperty("useForge", String.valueOf(p.useForge));
        props.setProperty("useOptiFine", String.valueOf(p.useForge && p.useOptiFine));
        props.setProperty("ramMb", String.valueOf(p.ramMb));
        props.setProperty("performancePreset", p.performancePreset != null ? p.performancePreset : "auto");
        props.setProperty("customJvmArgs", p.customJvmArgs != null ? p.customJvmArgs : "");
        return props;
    }

    private static void writeProfileFile(File file, Profile p) throws IOException {
        Properties props = profileToProperties(p);
        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            props.store(w, "Simple Minecraft Launcher Profile");
        }
    }

    private static String generateUniqueId(File baseGameDir, String name) {
        String slug = sanitizeId(name);
        if (slug.isEmpty() || DEFAULT_ID.equalsIgnoreCase(slug)) {
            slug = "pack";
        }
        File root = getInstancesRoot(baseGameDir);
        String candidate = slug;
        int idx = 2;
        while (new File(root, candidate).exists()) {
            candidate = slug + "_" + idx;
            idx++;
        }
        return candidate;
    }

    public static String sanitizeId(String raw) {
        if (raw == null) return "pack";
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toLowerCase(Locale.ROOT).toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                sb.append('_');
            }
        }
        String res = sb.toString().replaceAll("_+", "_").replaceAll("^_|_$", "");
        if (res.length() > 36) res = res.substring(0, 36);
        if (res.isEmpty()) {
            res = "pack_" + Long.toString(Math.abs(raw.hashCode()), 36);
        }
        return res;
    }

    private static void copyDirectory(File src, File dst) throws IOException {
        if (!dst.exists()) dst.mkdirs();
        File[] children = src.listFiles();
        if (children == null) return;
        for (File c : children) {
            if (c.getName().startsWith("_launcher_OptiFine_") || "session.lock".equalsIgnoreCase(c.getName())) {
                continue;
            }
            File target = new File(dst, c.getName());
            if (c.isDirectory()) {
                copyDirectory(c, target);
            } else {
                Files.copy(c.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void deleteRecursively(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursively(c);
            }
        }
        f.delete();
    }
}
