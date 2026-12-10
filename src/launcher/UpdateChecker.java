package launcher;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class UpdateChecker {

    public static final String CURRENT_VERSION = "1.3.0";
    public static final String REPO_API_LATEST = "https://api.github.com/repos/gitbuba123/simple-mc-launcher/releases/latest";
    public static final String RELEASES_PAGE_URL = "https://github.com/gitbuba123/simple-mc-launcher/releases";

    public static class UpdateInfo {
        public final String tagName;
        public final String version;
        public final String htmlUrl;
        public final String zipDownloadUrl;

        public UpdateInfo(String tagName, String version, String htmlUrl, String zipDownloadUrl) {
            this.tagName = tagName;
            this.version = version;
            this.htmlUrl = htmlUrl;
            this.zipDownloadUrl = zipDownloadUrl;
        }
    }

    @SuppressWarnings("unchecked")
    public static UpdateInfo checkForUpdate() throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(REPO_API_LATEST).toURL().openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "simple-mc-launcher/" + CURRENT_VERSION);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);

        int code = conn.getResponseCode();
        if (code != 200) {
            throw new IOException("GitHub API HTTP " + code);
        }

        String body;
        try (InputStream in = conn.getInputStream(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = in.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            body = baos.toString("UTF-8");
        }

        Map<String, Object> root = SimpleJson.parseObject(body);
        String tag = (String) root.get("tag_name");
        String htmlUrl = (String) root.get("html_url");
        if (tag == null || tag.trim().isEmpty()) {
            return null;
        }
        String cleanVer = normalizeVersion(tag);
        if (compareVersions(cleanVer, CURRENT_VERSION) <= 0) {
            return null;
        }

        String zipUrl = null;
        Object assetsObj = root.get("assets");
        if (assetsObj instanceof List) {
            for (Object item : (List<Object>) assetsObj) {
                if (!(item instanceof Map)) continue;
                Map<String, Object> asset = (Map<String, Object>) item;
                String name = (String) asset.get("name");
                String dl = (String) asset.get("browser_download_url");
                if (name != null && dl != null && name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    zipUrl = dl;
                    if ("minecraftlauncher.zip".equalsIgnoreCase(name)) {
                        break;
                    }
                }
            }
        }
        return new UpdateInfo(tag.trim(), cleanVer, htmlUrl != null ? htmlUrl : RELEASES_PAGE_URL, zipUrl);
    }

    public static File resolveLauncherDir() {
        try {
            URI uri = UpdateChecker.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            File loc = new File(uri);
            if (loc.isFile() && loc.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                return loc.getParentFile();
            }
        } catch (Exception ignored) {}
        return new File(System.getProperty("user.dir", "."));
    }

    public static void downloadAndApplyUpdate(UpdateInfo info, MojangAPI.ProgressListener progress) throws IOException {
        if (info == null || info.zipDownloadUrl == null || info.zipDownloadUrl.isEmpty()) {
            throw new IOException(I18n.isEn()
                    ? "Release archive (MinecraftLauncher.zip) not found yet. Try again in a minute."
                    : "Архив обновления (MinecraftLauncher.zip) еще не загружен. Попробуйте через минуту.");
        }

        File launcherDir = resolveLauncherDir();
        if (!launcherDir.exists()) {
            launcherDir.mkdirs();
        }

        File tmpZip = new File(launcherDir, "update_download.zip");
        try {
            MojangAPI.downloadFile(info.zipDownloadUrl, tmpZip, null, progress,
                    I18n.isEn() ? "Downloading " + info.tagName : "Скачивание " + info.tagName);

            File clientNew = new File(launcherDir, "MinecraftLauncher.jar.new");
            File serverTarget = new File(launcherDir, "MinecraftServerLauncher.jar");
            File serverNew = new File(launcherDir, "MinecraftServerLauncher.jar.new");
            boolean gotClient = false;

            if (progress != null) {
                progress.onProgress(I18n.isEn() ? "Extracting update..." : "Распаковка обновления...", 92);
            }

            try (ZipInputStream zis = new ZipInputStream(new FileInputStream(tmpZip))) {
                ZipEntry entry;
                byte[] buf = new byte[16384];
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String entryName = new File(entry.getName()).getName();
                    if ("MinecraftLauncher.jar".equalsIgnoreCase(entryName)) {
                        writeStreamToFile(zis, clientNew, buf);
                        gotClient = true;
                    } else if ("MinecraftServerLauncher.jar".equalsIgnoreCase(entryName)) {
                        try {
                            writeStreamToFile(zis, serverTarget, buf);
                        } catch (IOException locked) {
                            writeStreamToFile(zis, serverNew, buf);
                        }
                    } else if ("launcher_icon.ico".equalsIgnoreCase(entryName)
                            || "run.bat".equalsIgnoreCase(entryName)
                            || "Запуск_Лаунчера.bat".equalsIgnoreCase(entryName)
                            || "Создать_Ярлык.bat".equalsIgnoreCase(entryName)) {
                        File aux = new File(launcherDir, entryName);
                        try {
                            writeStreamToFile(zis, aux, buf);
                        } catch (IOException ignored) {}
                    }
                }
            }

            if (!gotClient || !clientNew.exists() || clientNew.length() < 50_000 || !hasZipHeader(clientNew)) {
                clientNew.delete();
                throw new IOException(I18n.isEn()
                        ? "Downloaded update archive is incomplete."
                        : "Скачанный архив обновления поврежден или неполон.");
            }

            if (progress != null) {
                progress.onProgress(I18n.isEn() ? "Restarting launcher..." : "Перезапуск лаунчера...", 100);
            }
            launchSwapAndRestartScript(launcherDir);
        } finally {
            if (tmpZip.exists()) {
                tmpZip.delete();
            }
        }
    }

    private static void launchSwapAndRestartScript(File launcherDir) throws IOException {
        String javaw = findCurrentJavaw();
        File bat = new File(System.getProperty("java.io.tmpdir"), "simple_mc_self_update.bat");
        String dirPath = launcherDir.getAbsolutePath();
        String clientNew = new File(launcherDir, "MinecraftLauncher.jar.new").getAbsolutePath();
        String clientJar = new File(launcherDir, "MinecraftLauncher.jar").getAbsolutePath();
        String serverNew = new File(launcherDir, "MinecraftServerLauncher.jar.new").getAbsolutePath();
        String serverJar = new File(launcherDir, "MinecraftServerLauncher.jar").getAbsolutePath();

        String script = "@echo off\r\n"
                + "chcp 65001 >nul\r\n"
                + "set /a tries=0\r\n"
                + ":waitloop\r\n"
                + "timeout /t 1 /nobreak >nul\r\n"
                + "if exist \"" + clientNew + "\" (\r\n"
                + "    move /Y \"" + clientNew + "\" \"" + clientJar + "\" >nul 2>&1\r\n"
                + "    if errorlevel 1 (\r\n"
                + "        set /a tries+=1\r\n"
                + "        if %tries% LSS 12 goto waitloop\r\n"
                + "    )\r\n"
                + ")\r\n"
                + "if exist \"" + serverNew + "\" (\r\n"
                + "    move /Y \"" + serverNew + "\" \"" + serverJar + "\" >nul 2>&1\r\n"
                + ")\r\n"
                + "cd /d \"" + dirPath + "\"\r\n"
                + "start \"\" \"" + javaw + "\" -jar \"" + clientJar + "\"\r\n"
                + "del \"%~f0\" >nul 2>&1\r\n";

        Files.write(bat.toPath(), script.getBytes(StandardCharsets.UTF_8));
        new ProcessBuilder("cmd.exe", "/c", "start", "", "/min", "cmd.exe", "/c", bat.getAbsolutePath()).start();
    }

    private static String findCurrentJavaw() {
        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            File jw = new File(javaHome, "bin/javaw.exe");
            if (jw.exists()) return jw.getAbsolutePath();
            File j = new File(javaHome, "bin/java.exe");
            if (j.exists()) return j.getAbsolutePath();
        }
        return "javaw";
    }

    private static void writeStreamToFile(InputStream in, File dest, byte[] buf) throws IOException {
        try (FileOutputStream out = new FileOutputStream(dest)) {
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
        }
    }

    private static boolean hasZipHeader(File f) {
        try (InputStream in = new FileInputStream(f)) {
            byte[] h = new byte[4];
            return in.read(h) == 4 && h[0] == 'P' && h[1] == 'K';
        } catch (IOException e) {
            return false;
        }
    }

    public static String normalizeVersion(String raw) {
        if (raw == null) return "0.0.0";
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        int dash = s.indexOf('-');
        if (dash > 0) {
            s = s.substring(0, dash);
        }
        return s.trim();
    }

    public static int compareVersions(String a, String b) {
        String[] pa = normalizeVersion(a).split("\\.");
        String[] pb = normalizeVersion(b).split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int va = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int vb = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (va != vb) {
                return Integer.compare(va, vb);
            }
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }
}
