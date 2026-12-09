package launcher;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MojangAPI {
    public static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    public static final String TEMURIN_JRE8_URL = "https://github.com/adoptium/temurin8-binaries/releases/download/jdk8u512-b09/OpenJDK8U-jre_x64_windows_hotspot_8u512b09.zip";
    public static final String LAUNCHWRAPPER_1_12_URL = "https://libraries.minecraft.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar";

    // Verified Forge downloads for ALL supported versions up to 1.12.2 (29 versions)
    public static final Map<String, String> FORGE_INSTALLERS = new LinkedHashMap<>();
    public static final Map<String, String> FORGE_LABELS = new LinkedHashMap<>();

    // Verified OptiFine official downloads up to 1.12.2 (15 versions)
    public static final Map<String, String> OPTIFINE_FILES = new LinkedHashMap<>();
    public static final Map<String, String> OPTIFINE_LABELS = new LinkedHashMap<>();

    static {
        addForge("1.12.2", "14.23.5.2859", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.12.2-14.23.5.2859/forge-1.12.2-14.23.5.2859-installer.jar");
        addForge("1.12.1", "14.22.1.2478", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.12.1-14.22.1.2478/forge-1.12.1-14.22.1.2478-installer.jar");
        addForge("1.12",   "14.21.1.2387", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.12-14.21.1.2387/forge-1.12-14.21.1.2387-installer.jar");
        addForge("1.11.2", "13.20.1.2588", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.11.2-13.20.1.2588/forge-1.11.2-13.20.1.2588-installer.jar");
        addForge("1.11",   "13.19.1.2189", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.11-13.19.1.2189/forge-1.11-13.19.1.2189-installer.jar");
        addForge("1.10.2", "12.18.3.2511", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.10.2-12.18.3.2511/forge-1.10.2-12.18.3.2511-installer.jar");
        addForge("1.10",   "12.18.0.2000", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.10-12.18.0.2000-1.10.0/forge-1.10-12.18.0.2000-1.10.0-installer.jar");
        addForge("1.9.4",  "12.17.0.2317", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.9.4-12.17.0.2317-1.9.4/forge-1.9.4-12.17.0.2317-1.9.4-installer.jar");
        addForge("1.9",    "12.16.1.1887", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.9-12.16.1.1887/forge-1.9-12.16.1.1887-installer.jar");
        addForge("1.8.9",  "11.15.1.2318", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-installer.jar");
        addForge("1.8.8",  "11.15.0.1655", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.8.8-11.15.0.1655/forge-1.8.8-11.15.0.1655-installer.jar");
        addForge("1.8",    "11.14.4.1563", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.8-11.14.4.1563/forge-1.8-11.14.4.1563-installer.jar");
        addForge("1.7.10", "10.13.4.1614", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-installer.jar");
        addForge("1.7.2",  "10.12.2.1161", "https://maven.minecraftforge.net/net/minecraftforge/forge/1.7.2-10.12.2.1161-mc172/forge-1.7.2-10.12.2.1161-mc172-installer.jar");
        addForge("1.6.4",  "9.11.1.1345",  "https://maven.minecraftforge.net/net/minecraftforge/forge/1.6.4-9.11.1.1345/forge-1.6.4-9.11.1.1345-installer.jar");
        addForge("1.6.2",  "9.10.1.871",   "https://maven.minecraftforge.net/net/minecraftforge/forge/1.6.2-9.10.1.871/forge-1.6.2-9.10.1.871-installer.jar");
        addForge("1.6.1",  "8.9.0.775",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.6.1-8.9.0.775/forge-1.6.1-8.9.0.775-installer.jar");
        addForge("1.5.2",  "7.8.1.738",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.5.2-7.8.1.738/forge-1.5.2-7.8.1.738-universal.zip");
        addForge("1.5.1",  "7.7.2.682",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.5.1-7.7.2.682/forge-1.5.1-7.7.2.682-universal.zip");
        addForge("1.4.7",  "6.6.2.534",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.4.7-6.6.2.534/forge-1.4.7-6.6.2.534-universal.zip");
        addForge("1.4.6",  "6.5.0.489",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.4.6-6.5.0.489/forge-1.4.6-6.5.0.489-universal.zip");
        addForge("1.4.5",  "6.4.2.448",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.4.5-6.4.2.448/forge-1.4.5-6.4.2.448-universal.zip");
        addForge("1.4.4",  "6.3.0.378",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.4.4-6.3.0.378/forge-1.4.4-6.3.0.378-universal.zip");
        addForge("1.4.2",  "6.0.1.355",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.4.2-6.0.1.355/forge-1.4.2-6.0.1.355-universal.zip");
        addForge("1.3.2",  "4.3.5.318",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.3.2-4.3.5.318/forge-1.3.2-4.3.5.318-universal.zip");
        addForge("1.2.5",  "3.4.9.171",    "https://maven.minecraftforge.net/net/minecraftforge/forge/1.2.5-3.4.9.171/forge-1.2.5-3.4.9.171-client.zip");
        addForge("1.2.4",  "2.0.0.68",     "https://maven.minecraftforge.net/net/minecraftforge/forge/1.2.4-2.0.0.68/forge-1.2.4-2.0.0.68-client.zip");
        addForge("1.2.3",  "1.4.1.64",     "https://maven.minecraftforge.net/net/minecraftforge/forge/1.2.3-1.4.1.64/forge-1.2.3-1.4.1.64-client.zip");
        addForge("1.1",    "1.3.4.29",     "https://maven.minecraftforge.net/net/minecraftforge/forge/1.1-1.3.4.29/forge-1.1-1.3.4.29-client.zip");

        addOptiFine("1.12.2", "HD U G5", "OptiFine_1.12.2_HD_U_G5.jar");
        addOptiFine("1.12.1", "HD U G5", "OptiFine_1.12.1_HD_U_G5.jar");
        addOptiFine("1.12",   "HD U G5", "OptiFine_1.12_HD_U_G5.jar");
        addOptiFine("1.11.2", "HD U G5", "OptiFine_1.11.2_HD_U_G5.jar");
        addOptiFine("1.11",   "HD U G5", "OptiFine_1.11_HD_U_G5.jar");
        addOptiFine("1.10.2", "HD U I5", "OptiFine_1.10.2_HD_U_I5.jar");
        addOptiFine("1.10",   "HD U I5", "OptiFine_1.10_HD_U_I5.jar");
        addOptiFine("1.9.4",  "HD U I5", "OptiFine_1.9.4_HD_U_I5.jar");
        addOptiFine("1.9.2",  "HD U E3", "OptiFine_1.9.2_HD_U_E3.jar");
        addOptiFine("1.9",    "HD U I5", "OptiFine_1.9.0_HD_U_I5.jar");
        addOptiFine("1.8.9",  "HD U M5", "OptiFine_1.8.9_HD_U_M5.jar");
        addOptiFine("1.8.8",  "HD U I7", "OptiFine_1.8.8_HD_U_I7.jar");
        addOptiFine("1.8",    "HD U I7", "OptiFine_1.8.0_HD_U_I7.jar");
        addOptiFine("1.7.10", "HD U E7", "OptiFine_1.7.10_HD_U_E7.jar");
        addOptiFine("1.7.2",  "HD U F7", "OptiFine_1.7.2_HD_U_F7.jar");
    }

    private static void addForge(String mc, String label, String url) {
        FORGE_INSTALLERS.put(mc, url);
        FORGE_LABELS.put(mc, label);
    }

    private static void addOptiFine(String mc, String label, String fileName) {
        OPTIFINE_FILES.put(mc, fileName);
        OPTIFINE_LABELS.put(mc, label);
    }

    public static boolean hasForge(String mcVersion) {
        return mcVersion != null && FORGE_INSTALLERS.containsKey(mcVersion);
    }

    public static String getForgeUrl(String mcVersion) {
        return mcVersion != null ? FORGE_INSTALLERS.get(mcVersion) : null;
    }

    public static String getForgeLabel(String mcVersion) {
        return mcVersion != null ? FORGE_LABELS.get(mcVersion) : null;
    }

    public static boolean hasOptiFine(String mcVersion) {
        return mcVersion != null && OPTIFINE_FILES.containsKey(mcVersion);
    }

    public static String getOptiFineFileName(String mcVersion) {
        return mcVersion != null ? OPTIFINE_FILES.get(mcVersion) : null;
    }

    public static String getOptiFineLabel(String mcVersion) {
        return mcVersion != null ? OPTIFINE_LABELS.get(mcVersion) : null;
    }

    public interface ProgressListener {
        void onProgress(String status, int percent);
    }

    public static final String INFDEV_TEMPLATE_JSON_URL = "https://piston-meta.mojang.com/v1/packages/51a5c512af384d3d2a79a3efb93f7d4b9a1c6ec2/inf-20100618.json";
    public static final String MC151_TEMPLATE_JSON_URL = "https://piston-meta.mojang.com/v1/packages/3c514114d9c2a3ea78f72c4f9fb4eeb56747135a/1.5.1.json";
    public static final String APRIL_15W14A_JSON_URL = "https://piston-meta.mojang.com/v1/packages/e9349d236c0f4b8760f75621b3eaad538055c759/15w14a.json";

    public static class VersionInfo {
        public final String id;
        public final String type;
        public final String url;
        public final String baseVersion;
        public final String customJarUrl;
        public final boolean forgeSupported;
        public final boolean optiFineSupported;

        public VersionInfo(String id, String type, String url) {
            this(id, type, url, id, null);
        }

        public VersionInfo(String id, String type, String url, String baseVersion, String customJarUrl) {
            this.id = id;
            this.type = type;
            this.url = url;
            this.baseVersion = baseVersion;
            this.customJarUrl = customJarUrl;
            this.forgeSupported = "release".equalsIgnoreCase(type) && hasForge(baseVersion);
            this.optiFineSupported = "release".equalsIgnoreCase(type) && hasOptiFine(baseVersion);
        }

        @Override
        public String toString() {
            if ("april_fools".equalsIgnoreCase(type)) {
                return id + "  (April Fools)";
            }
            if ("old_beta".equalsIgnoreCase(type)) {
                return id + "  (Beta)";
            }
            if ("old_alpha".equalsIgnoreCase(type)) {
                if (id.startsWith("c")) return id + "  (Classic)";
                if (id.startsWith("in-")) return id + "  (Indev)";
                if (id.startsWith("inf")) return id + "  (Infdev)";
                if (id.startsWith("rd")) return id + "  (Pre-Classic)";
                return id + "  (Alpha)";
            }
            if ("local".equalsIgnoreCase(type)) {
                return id + "  (Local)";
            }
            return id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            VersionInfo that = (VersionInfo) o;
            return Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id);
        }
    }

    public static boolean isAtMost1_12_2(String id) {
        if (id == null) return false;
        String lower = id.trim().toLowerCase();
        String clean = lower.split("-")[0].trim();
        if (clean.startsWith("b") || clean.startsWith("a") || clean.startsWith("c")
                || lower.startsWith("inf") || lower.startsWith("in-") || clean.startsWith("rd")
                || lower.startsWith("2.0-") || lower.equals("15w14a")) {
            return true;
        }
        try {
            String[] parts = clean.split("\\.");
            if (parts.length < 2) return false;
            int major = Integer.parseInt(parts[0]);
            if (major != 1) return false;
            int minor = Integer.parseInt(parts[1]);
            if (minor < 12) return true;
            if (minor > 12) return false;
            if (parts.length == 2) return true;
            int patch = Integer.parseInt(parts[2]);
            return patch <= 2;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isAtMost1_9(String id) {
        return isAtMost1_12_2(id);
    }

    public static boolean isLegacyTexturePackVersion(String versionId) {
        if (versionId == null) return false;
        String lower = versionId.trim().toLowerCase();
        if (lower.startsWith("b") || lower.startsWith("a") || lower.startsWith("c")
                || lower.startsWith("inf") || lower.startsWith("in-") || lower.startsWith("rd")
                || lower.startsWith("2.0-")) {
            return true;
        }
        try {
            String clean = lower.split("-")[0].trim();
            String[] parts = clean.split("\\.");
            if (parts.length >= 2) {
                int major = Integer.parseInt(parts[0]);
                int minor = Integer.parseInt(parts[1]);
                return major == 1 && minor <= 5;
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String httpGet(String urlStr) throws IOException {
        return httpGet(urlStr, null);
    }

    public static String httpGet(String urlStr, String referer) throws IOException {
        URI uri = URI.create(urlStr);
        HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        if (referer != null) {
            conn.setRequestProperty("Referer", referer);
        }
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);

        int code = conn.getResponseCode();
        if (code >= 300 && code < 400) {
            String redirectUrl = conn.getHeaderField("Location");
            if (redirectUrl != null) {
                if (!redirectUrl.startsWith("http")) {
                    redirectUrl = uri.resolve(redirectUrl).toString();
                }
                return httpGet(redirectUrl, referer);
            }
        }
        if (code != 200) {
            throw new IOException("HTTP error code: " + code + " for URL: " + urlStr);
        }

        try (InputStream in = conn.getInputStream();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            return out.toString("UTF-8");
        }
    }

    public static void downloadFile(String urlStr, File destFile, String expectedSha1, ProgressListener listener, String statusText) throws IOException {
        downloadFile(urlStr, destFile, expectedSha1, listener, statusText, null);
    }

    public static void downloadFile(String urlStr, File destFile, String expectedSha1, ProgressListener listener, String statusText, String referer) throws IOException {
        if (destFile.exists() && expectedSha1 != null && !expectedSha1.isEmpty()) {
            if (verifySha1(destFile, expectedSha1)) {
                return;
            }
        }

        File parent = destFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        File tempFile = new File(destFile.getAbsolutePath() + ".tmp");
        URI uri = URI.create(urlStr);
        HttpURLConnection conn = (HttpURLConnection) uri.toURL().openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        if (referer != null) {
            conn.setRequestProperty("Referer", referer);
        }
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        int code = conn.getResponseCode();
        if (code >= 300 && code < 400) {
            String redirectUrl = conn.getHeaderField("Location");
            if (redirectUrl != null) {
                if (!redirectUrl.startsWith("http")) {
                    redirectUrl = uri.resolve(redirectUrl).toString();
                }
                downloadFile(redirectUrl, destFile, expectedSha1, listener, statusText, referer);
                return;
            }
        }
        if (code != 200) {
            throw new IOException("HTTP error " + code + " downloading " + urlStr);
        }

        long totalBytes = conn.getContentLengthLong();
        long downloadedBytes = 0;

        try (InputStream in = conn.getInputStream();
             OutputStream out = new FileOutputStream(tempFile)) {
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
                downloadedBytes += r;
                if (listener != null) {
                    if (totalBytes > 0) {
                        int percent = (int) ((downloadedBytes * 100) / totalBytes);
                        listener.onProgress(statusText + " (" + (downloadedBytes / 1024) + " KB / " + (totalBytes / 1024) + " KB)", percent);
                    } else if (statusText != null) {
                        listener.onProgress(statusText + " (" + (downloadedBytes / 1024) + " KB)", 50);
                    }
                }
            }
        }

        if (expectedSha1 != null && !expectedSha1.isEmpty()) {
            if (!verifySha1(tempFile, expectedSha1)) {
                tempFile.delete();
                throw new IOException("SHA1 mismatch for " + destFile.getName());
            }
        }

        if (destFile.exists()) {
            destFile.delete();
        }
        if (!tempFile.renameTo(destFile)) {
            Files.move(tempFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void downloadOptiFine(String mcVersion, File destFile, ProgressListener listener) throws IOException {
        String fileName = getOptiFineFileName(mcVersion);
        if (fileName == null) {
            throw new IOException("OptiFine не поддерживается для версии " + mcVersion);
        }
        String adloadUrl = "https://optifine.net/adloadx?f=" + fileName;
        if (listener != null) {
            listener.onProgress("Поиск OptiFine для " + mcVersion + "...", 25);
        }
        String html = httpGet(adloadUrl);
        Matcher m = Pattern.compile("downloadx\\?f=[^\"'\\s<>]+").matcher(html);
        if (!m.find()) {
            throw new IOException("Не удалось получить ссылку на скачивание OptiFine (" + fileName + ")");
        }
        String relLink = m.group(0).replace("&amp;", "&");
        String downloadUrl = "https://optifine.net/" + relLink;

        downloadFile(downloadUrl, destFile, null, listener, "Скачивание OptiFine " + getOptiFineLabel(mcVersion), adloadUrl);

        // Verify valid JAR magic bytes (PK\x03\x04)
        byte[] header = new byte[4];
        try (InputStream in = new FileInputStream(destFile)) {
            if (in.read(header) < 4 || header[0] != 'P' || header[1] != 'K') {
                destFile.delete();
                throw new IOException("Скачанный файл OptiFine повреждён (не JAR)");
            }
        }
    }

    private static boolean verifySha1(File file, String expectedSha1) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            try (InputStream in = new FileInputStream(file)) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) != -1) {
                    md.update(buf, 0, r);
                }
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString().equalsIgnoreCase(expectedSha1);
        } catch (Exception e) {
            return false;
        }
    }

    public static List<VersionInfo> fetchVersionList(File gameDir) {
        return fetchVersionList(gameDir, false, false);
    }

    @SuppressWarnings("unchecked")
    public static List<VersionInfo> fetchVersionList(File gameDir, boolean showOldVersions, boolean showAprilFools) {
        List<VersionInfo> list = new ArrayList<>();
        Set<String> addedIds = new HashSet<>();

        String infdevTplUrl = INFDEV_TEMPLATE_JSON_URL;
        String mc151TplUrl = MC151_TEMPLATE_JSON_URL;
        String april15w14aUrl = APRIL_15W14A_JSON_URL;
        boolean addedInfdevIndevBlock = false;

        try {
            String jsonStr = httpGet(MANIFEST_URL);
            Map<String, Object> manifest = SimpleJson.parseObject(jsonStr);
            List<Object> versions = (List<Object>) manifest.get("versions");
            if (versions != null) {
                for (Object item : versions) {
                    if (item instanceof Map) {
                        Map<String, Object> vm = (Map<String, Object>) item;
                        String vid = (String) vm.get("id");
                        String vurl = (String) vm.get("url");
                        if ("inf-20100618".equalsIgnoreCase(vid) && vurl != null) {
                            infdevTplUrl = vurl;
                        } else if ("1.5.1".equalsIgnoreCase(vid) && vurl != null) {
                            mc151TplUrl = vurl;
                        } else if ("15w14a".equalsIgnoreCase(vid) && vurl != null) {
                            april15w14aUrl = vurl;
                        }
                    }
                }

                for (Object item : versions) {
                    if (item instanceof Map) {
                        Map<String, Object> vm = (Map<String, Object>) item;
                        String id = (String) vm.get("id");
                        String type = (String) vm.get("type");
                        String url = (String) vm.get("url");

                        if (showOldVersions && "inf-20100618".equalsIgnoreCase(id) && !addedInfdevIndevBlock) {
                            addInfdevLaterVersions(list, addedIds, infdevTplUrl);
                        }

                        boolean isRelease = "release".equalsIgnoreCase(type);
                        boolean isOld = "old_beta".equalsIgnoreCase(type) || "old_alpha".equalsIgnoreCase(type);

                        if ((isRelease || (showOldVersions && isOld)) && isAtMost1_12_2(id)) {
                            if (addedIds.add(id)) {
                                list.add(new VersionInfo(id, type, url));
                            }
                        }

                        if (showOldVersions && "inf-20100618".equalsIgnoreCase(id) && !addedInfdevIndevBlock) {
                            addInfdevEarlierVersions(list, addedIds, infdevTplUrl);
                            addIndevVersions(list, addedIds, infdevTplUrl);
                            addedInfdevIndevBlock = true;
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to fetch version manifest: " + e.getMessage());
            String[][] fallbacks = {
                    {"1.12.2", "release", "https://piston-meta.mojang.com/v1/packages/1.12.2/1.12.2.json"},
                    {"1.11.2", "release", "https://piston-meta.mojang.com/v1/packages/1.11.2/1.11.2.json"},
                    {"1.10.2", "release", "https://piston-meta.mojang.com/v1/packages/1.10.2/1.10.2.json"},
                    {"1.9.4",  "release", "https://piston-meta.mojang.com/v1/packages/1.9.4/1.9.4.json"},
                    {"1.8.9",  "release", "https://piston-meta.mojang.com/v1/packages/1.8.9/1.8.9.json"},
                    {"1.7.10", "release", "https://piston-meta.mojang.com/v1/packages/1.7.10/1.7.10.json"},
                    {"1.6.4",  "release", "https://piston-meta.mojang.com/v1/packages/1.6.4/1.6.4.json"},
                    {"1.5.2",  "release", "https://piston-meta.mojang.com/v1/packages/7c703b41bfdd51c89f5c4f2bb734d0b1684c3c3a/1.5.2.json"},
                    {"1.2.5",  "release", "https://piston-meta.mojang.com/v1/packages/1.2.5/1.2.5.json"},
                    {"b1.8.1", "old_beta", "https://piston-meta.mojang.com/v1/packages/b1.8.1/b1.8.1.json"},
                    {"b1.7.3", "old_beta", "https://piston-meta.mojang.com/v1/packages/44f6969326bd45aa00dcd3c4ca3a7c05ebb24c04/b1.7.3.json"},
                    {"a1.2.6", "old_alpha", "https://piston-meta.mojang.com/v1/packages/a1.2.6/a1.2.6.json"},
                    {"c0.30_01c", "old_alpha", "https://piston-meta.mojang.com/v1/packages/c0.30_01c/c0.30_01c.json"}
            };
            for (String[] fb : fallbacks) {
                boolean isRel = "release".equalsIgnoreCase(fb[1]);
                if (isRel || showOldVersions) {
                    if (addedIds.add(fb[0])) {
                        list.add(new VersionInfo(fb[0], fb[1], fb[2]));
                    }
                }
            }
        }

        if (showOldVersions && !addedInfdevIndevBlock) {
            addInfdevLaterVersions(list, addedIds, infdevTplUrl);
            if (addedIds.add("inf-20100618")) {
                list.add(new VersionInfo("inf-20100618", "old_alpha", infdevTplUrl));
            }
            addInfdevEarlierVersions(list, addedIds, infdevTplUrl);
            addIndevVersions(list, addedIds, infdevTplUrl);
        }

        if (showAprilFools) {
            addAprilFoolsVersions(list, addedIds, mc151TplUrl, april15w14aUrl);
        }

        // Scan locally installed custom versions (skip generated forge/optifine sub-profiles and hidden old/april versions)
        if (gameDir != null) {
            File versionsDir = new File(gameDir, "versions");
            if (versionsDir.exists() && versionsDir.isDirectory()) {
                File[] subDirs = versionsDir.listFiles(File::isDirectory);
                if (subDirs != null) {
                    Arrays.sort(subDirs, Comparator.comparing(File::getName));
                    for (File dir : subDirs) {
                        String name = dir.getName();
                        String lower = name.toLowerCase();
                        if (lower.contains("forge") || lower.contains("optifine")) {
                            continue;
                        }
                        if (!showOldVersions && (lower.startsWith("b1.") || lower.startsWith("a1.")
                                || lower.startsWith("c0.") || lower.startsWith("inf")
                                || lower.startsWith("in-") || lower.startsWith("rd-"))) {
                            continue;
                        }
                        if (!showAprilFools && (lower.startsWith("2.0-") || lower.equals("15w14a"))) {
                            continue;
                        }
                        File jsonFile = new File(dir, name + ".json");
                        if (jsonFile.exists() && isAtMost1_12_2(name) && addedIds.add(name)) {
                            list.add(new VersionInfo(name, "local", null));
                        }
                    }
                }
            }
        }

        return list;
    }

    private static void addInfdevLaterVersions(List<VersionInfo> list, Set<String> addedIds, String tplUrl) {
        String[] ids = {
                "inf-20100630-1835",
                "inf-20100630-1340",
                "inf-20100629",
                "inf-20100627",
                "inf-20100625-1917",
                "inf-20100625-0922",
                "inf-20100624"
        };
        for (String id : ids) {
            if (addedIds.add(id)) {
                list.add(new VersionInfo(id, "old_alpha", tplUrl, id,
                        "https://vault.omniarchive.uk/archive/java/client-infdev/" + id + ".jar"));
            }
        }
    }

    private static void addInfdevEarlierVersions(List<VersionInfo> list, Set<String> addedIds, String tplUrl) {
        String[] ids = {
                "inf-20100617-1531",
                "inf-20100617-1205",
                "inf-20100616-1808",
                "inf-20100615",
                "inf-20100611",
                "inf-20100608",
                "inf-20100607",
                "inf-20100420",
                "inf-20100415",
                "inf-20100414",
                "inf-20100413-1953",
                "inf-20100330-1611",
                "inf-20100327",
                "inf-20100325-1640",
                "inf-20100321-1857",
                "inf-20100320",
                "inf-20100316",
                "inf-20100313",
                "inf-20100227-1433"
        };
        for (String id : ids) {
            if (addedIds.add(id)) {
                list.add(new VersionInfo(id, "old_alpha", tplUrl, id,
                        "https://vault.omniarchive.uk/archive/java/client-infdev/" + id + ".jar"));
            }
        }
    }

    private static void addIndevVersions(List<VersionInfo> list, Set<String> addedIds, String tplUrl) {
        String[] ids = {
                "in-20100223",
                "in-20100219",
                "in-20100218-0016",
                "in-20100214",
                "in-20100213",
                "in-20100212-1622",
                "in-20100212-1210",
                "in-20100207-1703",
                "in-20100207-1101",
                "in-20100206-2103",
                "in-20100202-2330",
                "in-20100201-2227",
                "in-20100201-0025",
                "in-20100131-2244",
                "in-20100130",
                "in-20100129-1452",
                "in-20100128-2304",
                "in-20100125",
                "in-20100124-2310",
                "in-20100110",
                "in-20100104-2258",
                "in-20091231-2255",
                "in-20091223-1459"
        };
        for (String id : ids) {
            if (addedIds.add(id)) {
                list.add(new VersionInfo(id, "old_alpha", tplUrl, id,
                        "https://vault.omniarchive.uk/archive/java/client-indev/" + id + ".jar"));
            }
        }
    }

    private static void addAprilFoolsVersions(List<VersionInfo> list, Set<String> addedIds, String mc151Url, String april15w14aUrl) {
        if (addedIds.add("15w14a")) {
            list.add(new VersionInfo("15w14a", "april_fools", april15w14aUrl));
        }
        String[] mc20Ids = {"2.0-red", "2.0-blue", "2.0-purple", "2.0-preview"};
        for (String id : mc20Ids) {
            if (addedIds.add(id)) {
                list.add(new VersionInfo(id, "april_fools", mc151Url, id,
                        "https://vault.omniarchive.uk/archive/java/client-april-fools/" + id + ".jar"));
            }
        }
    }

    public static boolean isLibraryAllowed(Map<String, Object> libMap) {
        @SuppressWarnings("unchecked")
        List<Object> rules = (List<Object>) libMap.get("rules");
        if (rules == null || rules.isEmpty()) {
            return true;
        }

        boolean allowed = false;
        for (Object rObj : rules) {
            if (!(rObj instanceof Map)) continue;
            @SuppressWarnings("unchecked")
            Map<String, Object> rule = (Map<String, Object>) rObj;
            String action = (String) rule.get("action");
            @SuppressWarnings("unchecked")
            Map<String, Object> osMap = (Map<String, Object>) rule.get("os");

            if (osMap == null) {
                allowed = "allow".equals(action);
            } else {
                String osName = (String) osMap.get("name");
                if ("windows".equalsIgnoreCase(osName)) {
                    allowed = "allow".equals(action);
                }
            }
        }
        return allowed;
    }

    public static void unzipNatives(File jarFile, File nativesDir) throws IOException {
        if (!nativesDir.exists()) {
            nativesDir.mkdirs();
        }
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(jarFile))) {
            ZipEntry entry;
            byte[] buf = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.startsWith("META-INF/") || entry.isDirectory()) {
                    continue;
                }
                if (name.endsWith(".dll")) {
                    File outFile = new File(nativesDir, new File(name).getName());
                    long entrySize = entry.getSize();
                    if (outFile.exists() && outFile.length() > 0 && (entrySize <= 0 || outFile.length() == entrySize)) {
                        continue;
                    }
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buf)) > 0) {
                            fos.write(buf, 0, len);
                        }
                    } catch (IOException lockedEx) {
                        if (!(outFile.exists() && outFile.length() > 0)) {
                            throw lockedEx;
                        }
                    }
                }
            }
        }
    }

    public static void extractZip(File zipFile, File targetDir, ProgressListener listener, String statusText) throws IOException {
        if (!targetDir.exists()) {
            targetDir.mkdirs();
        }
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            byte[] buf = new byte[16384];
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                int firstSlash = name.indexOf('/');
                if (firstSlash != -1 && name.length() > firstSlash + 1) {
                    name = name.substring(firstSlash + 1);
                }
                File outFile = new File(targetDir, name);
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buf)) > 0) {
                            fos.write(buf, 0, len);
                        }
                    }
                }
            }
        }
    }

    public static boolean isWindows64Bit() {
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String envArch = System.getenv("PROCESSOR_ARCHITECTURE");
        String envWow = System.getenv("PROCESSOR_ARCHITEW6432");
        return arch.contains("64")
                || "64".equals(System.getProperty("sun.arch.data.model"))
                || (envArch != null && envArch.toLowerCase(Locale.ROOT).contains("64"))
                || (envWow != null && envWow.toLowerCase(Locale.ROOT).contains("64"));
    }

    public static boolean isJavaExecutable64Bit(String javaExe) {
        if (javaExe == null || javaExe.trim().isEmpty()) {
            return "64".equals(System.getProperty("sun.arch.data.model"));
        }
        String norm = javaExe.replace('\\', '/').toLowerCase(Locale.ROOT);
        if (norm.contains("/runtime/jre-8/")) {
            return true; // Bundled Adoptium Temurin JRE 8 is x64
        }
        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            File currentBin = new File(javaHome, "bin/java.exe");
            if (currentBin.getAbsolutePath().equalsIgnoreCase(new File(javaExe).getAbsolutePath())) {
                return "64".equals(System.getProperty("sun.arch.data.model"));
            }
        }
        try {
            ProcessBuilder pb = new ProcessBuilder(javaExe, "-version");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    out.append(line).append('\n');
                }
            }
            p.waitFor();
            String text = out.toString().toLowerCase(Locale.ROOT);
            if (text.contains("64-bit") || text.contains("amd64") || text.contains("x86_64") || text.contains("server vm")) {
                return true;
            }
            if (text.contains("client vm") || text.contains("32-bit") || text.contains("x86")) {
                return false;
            }
        } catch (Exception ignored) {}
        return isWindows64Bit();
    }

    public static String resolveJavaExecutable(String versionId, File gameDir, String configuredJavaPath, ProgressListener listener) throws IOException {
        if (configuredJavaPath != null && !configuredJavaPath.trim().isEmpty() && !"auto".equalsIgnoreCase(configuredJavaPath.trim())) {
            File custom = new File(configuredJavaPath);
            if (custom.exists()) {
                return custom.getAbsolutePath();
            }
        }

        // All versions <= 1.12.2 (Alpha, Beta, Release, Forge, OptiFine) require Java 8.
        // On 64-bit Windows, refuse 32-bit system Java 8 (capped at ~1 GB RAM and causes Forge/OptiFine crashes)
        // and automatically use/download 64-bit Adoptium Temurin JRE 8 instead.
        String currentJavaVer = System.getProperty("java.version", "");
        boolean isCurrentJava8 = currentJavaVer.startsWith("1.8");
        boolean isCurrent64 = "64".equals(System.getProperty("sun.arch.data.model"));
        boolean want64 = isWindows64Bit();
        boolean isSystemJavaSuitable = isCurrentJava8 && (!want64 || isCurrent64);

        if (!isSystemJavaSuitable && want64) {
            File runtimeDir = new File(gameDir, "runtime/jre-8");
            File jreExe = new File(runtimeDir, "bin/java.exe");
            if (jreExe.exists()) {
                return jreExe.getAbsolutePath();
            }

            File zipFile = new File(gameDir, "runtime/temurin8.zip");
            if (listener != null) {
                listener.onProgress(I18n.isEn() ? "Downloading 64-bit Java 8 JRE..." : "Скачивание 64-битной Java 8 JRE...", 0);
            }
            downloadFile(TEMURIN_JRE8_URL, zipFile, null, listener,
                    I18n.isEn() ? "Downloading Java 8 (64-bit)" : "Скачивание Java 8 (64-bit)");

            if (listener != null) {
                listener.onProgress(I18n.isEn() ? "Extracting Java 8 JRE..." : "Распаковка Java 8 JRE...", 95);
            }
            extractZip(zipFile, runtimeDir, listener, I18n.isEn() ? "Extracting Java 8" : "Распаковка Java 8");
            zipFile.delete();

            if (jreExe.exists()) {
                return jreExe.getAbsolutePath();
            }
        }

        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            File binJava = new File(javaHome, "bin/java.exe");
            if (binJava.exists()) {
                return binJava.getAbsolutePath();
            }
        }
        return "java";
    }
}
