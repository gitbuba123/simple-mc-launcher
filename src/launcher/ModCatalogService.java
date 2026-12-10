package launcher;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ModCatalogService {

    public enum Source {
        MODRINTH("Modrinth"),
        CURSEFORGE("CurseForge");

        public final String label;
        Source(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public static class ModEntry {
        public final Source source;
        public final String id;
        public final String slug;
        public final String title;
        public final String description;
        public final String author;
        public final long downloads;
        public final String iconUrl;
        public final String pageUrl;

        public ModEntry(Source source, String id, String slug, String title, String description,
                        String author, long downloads, String iconUrl, String pageUrl) {
            this.source = source;
            this.id = id;
            this.slug = slug;
            this.title = title;
            this.description = description != null ? description : "";
            this.author = author != null ? author : "";
            this.downloads = downloads;
            this.iconUrl = iconUrl;
            this.pageUrl = pageUrl;
        }

        public String formatDownloads() {
            if (downloads >= 1_000_000) return String.format(Locale.US, "%.1fM", downloads / 1_000_000.0);
            if (downloads >= 1_000) return String.format(Locale.US, "%.1fK", downloads / 1_000.0);
            return String.valueOf(downloads);
        }
    }

    public static class SearchPage {
        public final List<ModEntry> entries;
        public final int totalHits;

        public SearchPage(List<ModEntry> entries, int totalHits) {
            this.entries = entries;
            this.totalHits = totalHits;
        }
    }

    public static class InstallResult {
        public final List<String> installedFiles = new ArrayList<>();
        public final List<String> skippedWarnings = new ArrayList<>();
    }

    private static final String MODRINTH_API = "https://api.modrinth.com/v2";
    private static final String CURSEFORGE_API = "https://api.curseforge.com/v1";
    private static final String USER_AGENT = "gitbuba123/simple-mc-launcher/" + UpdateChecker.CURRENT_VERSION;

    private static final Map<String, BufferedImage> ICON_CACHE = new ConcurrentHashMap<>();

    // ==================== MODRINTH ====================

    public static List<ModEntry> searchModrinth(String query, String mcVersion, boolean forgeOnly, int limit) throws IOException {
        return searchModrinthPage(query, mcVersion, forgeOnly, 0, limit).entries;
    }

    @SuppressWarnings("unchecked")
    public static SearchPage searchModrinthPage(String query, String mcVersion, boolean forgeOnly, int offset, int limit) throws IOException {
        List<String> facetParts = new ArrayList<>();
        facetParts.add("[\"project_type:mod\"]");
        if (mcVersion != null && !mcVersion.trim().isEmpty()) {
            facetParts.add("[\"versions:" + mcVersion.trim() + "\"]");
        }
        if (forgeOnly) {
            facetParts.add("[\"categories:forge\"]");
        }
        String facets = "[" + String.join(",", facetParts) + "]";

        StringBuilder url = new StringBuilder(MODRINTH_API + "/search?limit=" + limit + "&offset=" + Math.max(0, offset) + "&index=downloads");
        if (query != null && !query.trim().isEmpty()) {
            url.append("&query=").append(URLEncoder.encode(query.trim(), "UTF-8"));
        }
        url.append("&facets=").append(URLEncoder.encode(facets, "UTF-8"));

        String json = httpGetJson(url.toString(), null);
        Map<String, Object> root = SimpleJson.parseObject(json);
        int totalHits = (int) num(root.get("total_hits"));
        List<Object> hits = (List<Object>) root.get("hits");
        List<ModEntry> results = new ArrayList<>();
        if (hits == null) return new SearchPage(results, totalHits);

        for (Object o : hits) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> h = (Map<String, Object>) o;
            String pid = str(h.get("project_id"));
            String slug = str(h.get("slug"));
            String title = str(h.get("title"));
            String desc = str(h.get("description"));
            String author = str(h.get("author"));
            long dl = num(h.get("downloads"));
            String icon = str(h.get("icon_url"));
            String page = "https://modrinth.com/mod/" + (!slug.isEmpty() ? slug : pid);
            if (!pid.isEmpty() && !title.isEmpty()) {
                results.add(new ModEntry(Source.MODRINTH, pid, slug, title, desc, author, dl, icon, page));
            }
        }
        return new SearchPage(results, Math.max(totalHits, results.size()));
    }

    public static InstallResult installModrinthMod(ModEntry mod, String mcVersion, boolean forgeOnly,
                                                   File modsDir, Consumer<String> statusCb) throws IOException {
        InstallResult result = new InstallResult();
        if (!modsDir.exists()) modsDir.mkdirs();
        Set<String> visited = new HashSet<>();
        installModrinthProjectRecursive(mod.id, mod.title, mcVersion, forgeOnly, modsDir, visited, 0, result, statusCb);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void installModrinthProjectRecursive(String projectId, String displayName, String mcVersion,
                                                        boolean forgeOnly, File modsDir, Set<String> visited,
                                                        int depth, InstallResult result, Consumer<String> statusCb) throws IOException {
        if (projectId == null || !visited.add(projectId) || depth > 2) return;

        StringBuilder url = new StringBuilder(MODRINTH_API + "/project/" + URLEncoder.encode(projectId, "UTF-8") + "/version?");
        List<String> params = new ArrayList<>();
        if (forgeOnly) {
            params.add("loaders=" + URLEncoder.encode("[\"forge\"]", "UTF-8"));
        }
        if (mcVersion != null && !mcVersion.trim().isEmpty()) {
            params.add("game_versions=" + URLEncoder.encode("[\"" + mcVersion.trim() + "\"]", "UTF-8"));
        }
        url.append(String.join("&", params));

        String json = httpGetJson(url.toString(), null);
        List<Object> versions = SimpleJson.parseArray(json);
        if (versions == null || versions.isEmpty()) {
            if (depth == 0) {
                throw new IOException(I18n.isEn()
                        ? "No compatible file found on Modrinth for " + mcVersion
                        : "На Modrinth не найден подходящий файл для " + mcVersion);
            }
            return;
        }

        Map<String, Object> chosen = (Map<String, Object>) versions.get(0);
        List<Object> files = (List<Object>) chosen.get("files");
        Map<String, Object> chosenFile = pickPrimaryFile(files);
        if (chosenFile == null) {
            throw new IOException("No downloadable file found for " + displayName);
        }

        String fileUrl = str(chosenFile.get("url"));
        String fileName = str(chosenFile.get("filename"));
        if (fileUrl.isEmpty() || fileName.isEmpty()) {
            throw new IOException("Missing file URL for " + displayName);
        }

        if (statusCb != null) {
            statusCb.accept((I18n.isEn() ? "Downloading " : "Скачивание ") + fileName + "...");
        }
        File dest = new File(modsDir, sanitizeFileName(fileName));
        MojangAPI.downloadFile(fileUrl, dest, null, null, fileName);
        result.installedFiles.add(dest.getName());

        // Download required dependencies automatically
        List<Object> deps = (List<Object>) chosen.get("dependencies");
        if (deps != null) {
            for (Object dObj : deps) {
                if (!(dObj instanceof Map)) continue;
                Map<String, Object> dep = (Map<String, Object>) dObj;
                if ("required".equalsIgnoreCase(str(dep.get("dependency_type")))) {
                    String depProjId = str(dep.get("project_id"));
                    if (!depProjId.isEmpty() && !visited.contains(depProjId)) {
                        try {
                            installModrinthProjectRecursive(depProjId, depProjId, mcVersion, forgeOnly,
                                    modsDir, visited, depth + 1, result, statusCb);
                        } catch (Exception ex) {
                            result.skippedWarnings.add("Dependency " + depProjId + ": " + ex.getMessage());
                        }
                    }
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> pickPrimaryFile(List<Object> files) {
        if (files == null || files.isEmpty()) return null;
        Map<String, Object> first = null;
        for (Object o : files) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> f = (Map<String, Object>) o;
            if (first == null) first = f;
            if (Boolean.TRUE.equals(f.get("primary"))) return f;
        }
        return first;
    }

    // ==================== CURSEFORGE (Official API with user key) ====================

    public static List<ModEntry> searchCurseForge(String apiKey, String query, String mcVersion, boolean forgeOnly, int limit) throws IOException {
        return searchCurseForgePage(apiKey, query, mcVersion, forgeOnly, 0, limit).entries;
    }

    @SuppressWarnings("unchecked")
    public static SearchPage searchCurseForgePage(String apiKey, String query, String mcVersion, boolean forgeOnly, int offset, int limit) throws IOException {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IOException(I18n.t("modb.cf_need_key"));
        }
        StringBuilder url = new StringBuilder(CURSEFORGE_API + "/mods/search?gameId=432&classId=6&sortField=2&sortOrder=desc&index=" + Math.max(0, offset) + "&pageSize=" + limit);
        if (mcVersion != null && !mcVersion.trim().isEmpty()) {
            url.append("&gameVersion=").append(URLEncoder.encode(mcVersion.trim(), "UTF-8"));
        }
        if (forgeOnly) {
            url.append("&modLoaderType=1"); // 1 = Forge
        }
        if (query != null && !query.trim().isEmpty()) {
            url.append("&searchFilter=").append(URLEncoder.encode(query.trim(), "UTF-8"));
        }

        String json = httpGetJson(url.toString(), apiKey.trim());
        Map<String, Object> root = SimpleJson.parseObject(json);
        int totalCount = 0;
        if (root.get("pagination") instanceof Map) {
            totalCount = (int) num(((Map<String, Object>) root.get("pagination")).get("totalCount"));
        }
        List<Object> data = (List<Object>) root.get("data");
        List<ModEntry> results = new ArrayList<>();
        if (data == null) return new SearchPage(results, totalCount);

        for (Object o : data) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            String id = str(m.get("id"));
            String slug = str(m.get("slug"));
            String name = str(m.get("name"));
            String summary = str(m.get("summary"));
            long dl = num(m.get("downloadCount"));
            String author = "";
            if (m.get("authors") instanceof List) {
                List<Object> authors = (List<Object>) m.get("authors");
                if (!authors.isEmpty() && authors.get(0) instanceof Map) {
                    author = str(((Map<String, Object>) authors.get(0)).get("name"));
                }
            }
            String iconUrl = "";
            if (m.get("logo") instanceof Map) {
                iconUrl = str(((Map<String, Object>) m.get("logo")).get("thumbnailUrl"));
            }
            String pageUrl = "https://www.curseforge.com/minecraft/mc-mods/" + slug;
            if (m.get("links") instanceof Map) {
                String w = str(((Map<String, Object>) m.get("links")).get("websiteUrl"));
                if (!w.isEmpty()) pageUrl = w;
            }
            if (!id.isEmpty() && !name.isEmpty()) {
                results.add(new ModEntry(Source.CURSEFORGE, id, slug, name, summary, author, dl, iconUrl, pageUrl));
            }
        }
        return new SearchPage(results, Math.max(totalCount, results.size()));
    }

    public static InstallResult installCurseForgeMod(String apiKey, ModEntry mod, String mcVersion, boolean forgeOnly,
                                                     File modsDir, Consumer<String> statusCb) throws IOException {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IOException(I18n.t("modb.cf_need_key"));
        }
        InstallResult result = new InstallResult();
        if (!modsDir.exists()) modsDir.mkdirs();
        Set<String> visited = new HashSet<>();
        installCurseForgeRecursive(apiKey.trim(), mod.id, mod.title, mcVersion, forgeOnly, modsDir, visited, 0, result, statusCb);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void installCurseForgeRecursive(String apiKey, String modId, String displayName, String mcVersion,
                                                   boolean forgeOnly, File modsDir, Set<String> visited,
                                                   int depth, InstallResult result, Consumer<String> statusCb) throws IOException {
        if (modId == null || !visited.add(modId) || depth > 2) return;

        StringBuilder url = new StringBuilder(CURSEFORGE_API + "/mods/" + URLEncoder.encode(modId, "UTF-8") + "/files?pageSize=10");
        if (mcVersion != null && !mcVersion.trim().isEmpty()) {
            url.append("&gameVersion=").append(URLEncoder.encode(mcVersion.trim(), "UTF-8"));
        }
        if (forgeOnly) {
            url.append("&modLoaderType=1");
        }

        String json = httpGetJson(url.toString(), apiKey);
        Map<String, Object> root = SimpleJson.parseObject(json);
        List<Object> data = (List<Object>) root.get("data");
        if (data == null || data.isEmpty()) {
            if (depth == 0) {
                throw new IOException(I18n.isEn()
                        ? "No compatible file found on CurseForge for " + mcVersion
                        : "На CurseForge не найден подходящий файл для " + mcVersion);
            }
            return;
        }

        Map<String, Object> fileObj = (Map<String, Object>) data.get(0);
        String fileName = str(fileObj.get("fileName"));
        String dlUrl = str(fileObj.get("downloadUrl"));
        if (dlUrl.isEmpty()) {
            throw new IOException(I18n.isEn()
                    ? "The mod author disabled third-party downloads on CurseForge. Click 'Open Page' to download manually."
                    : "Автор мода отключил стороннее скачивание на CurseForge. Нажмите «Открыть сайт», чтобы скачать вручную.");
        }

        if (statusCb != null) {
            statusCb.accept((I18n.isEn() ? "Downloading " : "Скачивание ") + fileName + "...");
        }
        File dest = new File(modsDir, sanitizeFileName(fileName));
        MojangAPI.downloadFile(dlUrl, dest, null, null, fileName);
        result.installedFiles.add(dest.getName());

        // Download required dependencies (relationType == 3)
        if (fileObj.get("dependencies") instanceof List) {
            for (Object dObj : (List<Object>) fileObj.get("dependencies")) {
                if (!(dObj instanceof Map)) continue;
                Map<String, Object> dep = (Map<String, Object>) dObj;
                if (num(dep.get("relationType")) == 3) {
                    String depId = str(dep.get("modId"));
                    if (!depId.isEmpty() && !visited.contains(depId)) {
                        try {
                            installCurseForgeRecursive(apiKey, depId, depId, mcVersion, forgeOnly,
                                    modsDir, visited, depth + 1, result, statusCb);
                        } catch (Exception ex) {
                            result.skippedWarnings.add("Dependency " + depId + ": " + ex.getMessage());
                        }
                    }
                }
            }
        }
    }

    public static String buildCurseForgeWebSearchUrl(String query, String mcVersion) {
        try {
            String q = query != null ? URLEncoder.encode(query.trim(), "UTF-8") : "";
            String v = mcVersion != null ? URLEncoder.encode(mcVersion.trim(), "UTF-8") : "";
            return "https://www.curseforge.com/minecraft/search?page=1&class=mc-mods&gameVersion=" + v + "&search=" + q;
        } catch (Exception e) {
            return "https://www.curseforge.com/minecraft/mc-mods";
        }
    }

    // ==================== ICON LOADER & HTTP ====================

    public static BufferedImage getCachedIcon(String url) {
        return url != null ? ICON_CACHE.get(url) : null;
    }

    public static BufferedImage loadIcon(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return null;
        BufferedImage cached = ICON_CACHE.get(urlStr);
        if (cached != null) return cached;
        try {
            HttpURLConnection conn = (HttpURLConnection) URI.create(urlStr).toURL().openConnection();
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            if (conn.getResponseCode() != 200) return null;
            try (InputStream in = conn.getInputStream()) {
                BufferedImage raw = ImageIO.read(in);
                if (raw == null) return null;
                BufferedImage scaled = new BufferedImage(36, 36, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = scaled.createGraphics();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(raw, 0, 0, 36, 36, null);
                g2.dispose();
                ICON_CACHE.put(urlStr, scaled);
                return scaled;
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String httpGetJson(String urlStr, String cfApiKey) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(urlStr).toURL().openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/json");
        if (cfApiKey != null && !cfApiKey.isEmpty()) {
            conn.setRequestProperty("x-api-key", cfApiKey);
        }
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(12000);

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        String body = "";
        if (stream != null) {
            try (InputStream in = stream; ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) != -1) baos.write(buf, 0, r);
                body = baos.toString("UTF-8");
            }
        }
        if (code == 403 && cfApiKey != null) {
            throw new IOException(I18n.isEn()
                    ? "Invalid CurseForge API key (HTTP 403)."
                    : "Неверный CurseForge API-ключ (HTTP 403).");
        }
        if (code != 200) {
            throw new IOException("HTTP " + code + " (" + urlStr + ")");
        }
        return body;
    }

    private static String sanitizeFileName(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private static String str(Object o) {
        return o != null ? o.toString().trim() : "";
    }

    private static long num(Object o) {
        if (o instanceof Number) return ((Number) o).longValue();
        try { return o != null ? Long.parseLong(o.toString()) : 0L; } catch (Exception e) { return 0L; }
    }
}
