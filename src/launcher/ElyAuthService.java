package launcher;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ElyAuthService {

    public static final String ELY_API_ROOT = "https://account.ely.by/api/authlib-injector";
    public static final String AUTHLIB_INJECTOR_VERSION = "1.2.8";
    public static final String AUTHLIB_INJECTOR_URL = "https://authlib-injector.yushi.moe/artifact/56/authlib-injector-1.2.8.jar";
    public static final String AUTHLIB_INJECTOR_FALLBACK_URL = "https://github.com/yushijinhun/authlib-injector/releases/download/v1.2.8/authlib-injector-1.2.8.jar";
    public static final String ELY_SKINS_URL = "https://ely.by/skins";
    public static final String ELY_REGISTER_URL = "https://account.ely.by/register";

    public static class AuthResult {
        public final String username;
        public final String uuid;
        public final String accessToken;
        public final String clientToken;

        public AuthResult(String username, String uuid, String accessToken, String clientToken) {
            this.username = username;
            this.uuid = uuid;
            this.accessToken = accessToken;
            this.clientToken = clientToken;
        }
    }

    public static class AuthException extends IOException {
        public final boolean requiresTwoFactor;

        public AuthException(String message, boolean requiresTwoFactor) {
            super(message);
            this.requiresTwoFactor = requiresTwoFactor;
        }
    }

    @SuppressWarnings("unchecked")
    public static AuthResult authenticate(String login, String password, String totpCode, String clientToken) throws IOException {
        if (login == null || login.trim().isEmpty()) {
            throw new AuthException("Введите логин или email Ely.by", false);
        }
        if (password == null || password.isEmpty()) {
            throw new AuthException("Введите пароль", false);
        }
        String cToken = (clientToken != null && !clientToken.trim().isEmpty())
                ? clientToken.trim()
                : UUID.randomUUID().toString().replace("-", "");

        String effectivePassword = password;
        if (totpCode != null && !totpCode.trim().isEmpty()) {
            effectivePassword = password + ":" + totpCode.trim();
        }

        Map<String, Object> agent = new LinkedHashMap<>();
        agent.put("name", "Minecraft");
        agent.put("version", 1);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("agent", agent);
        payload.put("username", login.trim());
        payload.put("password", effectivePassword);
        payload.put("clientToken", cToken);
        payload.put("requestUser", false);

        HttpResponse resp = httpPostJson(ELY_API_ROOT + "/authserver/authenticate", SimpleJson.toJson(payload));
        if (resp.code != 200) {
            throw parseAuthError(resp);
        }

        Map<String, Object> data = SimpleJson.parseObject(resp.body);
        String accessToken = (String) data.get("accessToken");
        String returnedClientToken = (String) data.get("clientToken");
        if (returnedClientToken == null || returnedClientToken.isEmpty()) {
            returnedClientToken = cToken;
        }
        Map<String, Object> profile = (Map<String, Object>) data.get("selectedProfile");
        if (accessToken == null || profile == null) {
            throw new AuthException("Ely.by не вернул профиль игрока", false);
        }
        String rawId = (String) profile.get("id");
        String name = (String) profile.get("name");
        if (rawId == null || name == null) {
            throw new AuthException("Некорректный ответ профиля Ely.by", false);
        }
        return new AuthResult(name, formatUuid(rawId), accessToken, returnedClientToken);
    }

    @SuppressWarnings("unchecked")
    public static boolean validateOrRefresh(Config config) throws IOException {
        if (!config.hasElySession()) {
            return false;
        }
        Map<String, Object> valPayload = new LinkedHashMap<>();
        valPayload.put("accessToken", config.getElyAccessToken());
        valPayload.put("clientToken", config.getElyClientToken());

        HttpResponse valResp;
        try {
            valResp = httpPostJson(ELY_API_ROOT + "/authserver/validate", SimpleJson.toJson(valPayload));
        } catch (IOException netEx) {
            // Network unavailable: allow launching with cached session token
            return true;
        }
        if (valResp.code == 204 || valResp.code == 200) {
            return true;
        }

        // Token expired -> try refresh
        Map<String, Object> refPayload = new LinkedHashMap<>();
        refPayload.put("accessToken", config.getElyAccessToken());
        refPayload.put("clientToken", config.getElyClientToken());
        HttpResponse refResp = httpPostJson(ELY_API_ROOT + "/authserver/refresh", SimpleJson.toJson(refPayload));
        if (refResp.code == 200) {
            Map<String, Object> data = SimpleJson.parseObject(refResp.body);
            String newAccess = (String) data.get("accessToken");
            Map<String, Object> profile = (Map<String, Object>) data.get("selectedProfile");
            if (newAccess != null && !newAccess.isEmpty()) {
                config.setElyAccessToken(newAccess);
                if (profile != null) {
                    String name = (String) profile.get("name");
                    String id = (String) profile.get("id");
                    if (name != null) config.setElyUsername(name);
                    if (id != null) config.setElyUuid(formatUuid(id));
                }
                config.save();
                return true;
            }
        }
        return false;
    }

    public static File ensureAuthlibInjector(File gameDir, MojangAPI.ProgressListener listener) throws IOException {
        File dest = new File(gameDir, "libraries/moe/yushi/authlib-injector/" + AUTHLIB_INJECTOR_VERSION
                + "/authlib-injector-" + AUTHLIB_INJECTOR_VERSION + ".jar");
        if (dest.exists() && dest.length() > 100_000 && isValidZipHeader(dest)) {
            return dest;
        }
        if (listener != null) {
            listener.onProgress("Скачивание модуля скинов Ely.by...", 24);
        }
        try {
            MojangAPI.downloadFile(AUTHLIB_INJECTOR_URL, dest, null, listener, "authlib-injector");
        } catch (IOException primaryEx) {
            MojangAPI.downloadFile(AUTHLIB_INJECTOR_FALLBACK_URL, dest, null, listener, "authlib-injector");
        }
        if (!dest.exists() || !isValidZipHeader(dest)) {
            dest.delete();
            throw new IOException("Не удалось скачать authlib-injector для Ely.by");
        }
        return dest;
    }

    @SuppressWarnings("unchecked")
    public static BufferedImage fetchHeadAvatar(String username, String knownUuid) {
        try {
            if (username == null || username.trim().isEmpty()) {
                return createDefaultSteveHead(40);
            }
            String rawUuid = null;
            if (knownUuid != null && !knownUuid.trim().isEmpty()) {
                rawUuid = knownUuid.replace("-", "").trim();
            } else {
                String encoded = URLEncoder.encode(username.trim(), "UTF-8");
                String profJson = MojangAPI.httpGet(ELY_API_ROOT + "/api/users/profiles/minecraft/" + encoded);
                if (profJson != null && !profJson.trim().isEmpty()) {
                    Map<String, Object> pMap = SimpleJson.parseObject(profJson);
                    rawUuid = (String) pMap.get("id");
                }
            }
            if (rawUuid == null || rawUuid.isEmpty()) {
                return createDefaultSteveHead(40);
            }

            String sessionJson = MojangAPI.httpGet(ELY_API_ROOT + "/sessionserver/session/minecraft/profile/" + rawUuid);
            if (sessionJson == null || sessionJson.trim().isEmpty()) {
                return createDefaultSteveHead(40);
            }
            Map<String, Object> sMap = SimpleJson.parseObject(sessionJson);
            java.util.List<Object> props = (java.util.List<Object>) sMap.get("properties");
            if (props == null) {
                return createDefaultSteveHead(40);
            }
            String skinUrl = null;
            for (Object o : props) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> prop = (Map<String, Object>) o;
                if ("textures".equals(prop.get("name"))) {
                    String b64 = (String) prop.get("value");
                    if (b64 != null) {
                        String decoded = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
                        Map<String, Object> texRoot = SimpleJson.parseObject(decoded);
                        Map<String, Object> textures = (Map<String, Object>) texRoot.get("textures");
                        if (textures != null && textures.get("SKIN") instanceof Map) {
                            Map<String, Object> skinObj = (Map<String, Object>) textures.get("SKIN");
                            skinUrl = (String) skinObj.get("url");
                        }
                    }
                }
            }
            if (skinUrl == null || skinUrl.isEmpty()) {
                return createDefaultSteveHead(40);
            }
            if (skinUrl.startsWith("http://")) {
                skinUrl = "https://" + skinUrl.substring("http://".length());
            }

            HttpURLConnection conn = (HttpURLConnection) URI.create(skinUrl).toURL().openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            if (conn.getResponseCode() != 200) {
                return createDefaultSteveHead(40);
            }
            try (InputStream in = conn.getInputStream()) {
                BufferedImage skin = ImageIO.read(in);
                if (skin != null && skin.getWidth() >= 64 && skin.getHeight() >= 32) {
                    return extractHeadFromSkin(skin, 40);
                }
            }
        } catch (Exception ignored) {}
        return createDefaultSteveHead(40);
    }

    private static BufferedImage extractHeadFromSkin(BufferedImage skin, int targetSize) {
        int scale = Math.max(1, skin.getWidth() / 64);
        int faceX = 8 * scale;
        int faceY = 8 * scale;
        int headW = 8 * scale;
        int hatX = 40 * scale;
        int hatY = 8 * scale;

        BufferedImage out = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        // Base face
        g2.drawImage(skin, 0, 0, targetSize, targetSize,
                faceX, faceY, faceX + headW, faceY + headW, null);
        // Hat / outer overlay layer (if present and not fully opaque solid black artifact)
        if (hatX + headW <= skin.getWidth() && hatY + headW <= skin.getHeight()) {
            g2.drawImage(skin, 0, 0, targetSize, targetSize,
                    hatX, hatY, hatX + headW, hatY + headW, null);
        }
        g2.dispose();
        return out;
    }

    public static BufferedImage createDefaultSteveHead(int targetSize) {
        BufferedImage raw = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        int hair = 0x2E1E12;
        int skin = 0xB88764;
        int skinDark = 0xA87654;
        int eyeW = 0xFFFFFF;
        int eyeB = 0x4A3A8A;
        int mouth = 0x6B422C;

        int[][] pixels = {
                {hair, hair, hair, hair, hair, hair, hair, hair},
                {hair, hair, hair, hair, hair, hair, hair, hair},
                {hair, skin, skin, skin, skin, skin, skin, hair},
                {skin, skin, skin, skin, skin, skin, skin, skin},
                {skin, eyeW, eyeB, skin, skin, eyeB, eyeW, skin},
                {skin, skin, skin, skinDark, skinDark, skin, skin, skin},
                {skin, skin, mouth, mouth, mouth, mouth, skin, skin},
                {skin, skin, mouth, skinDark, skinDark, mouth, skin, skin}
        };
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                raw.setRGB(x, y, pixels[y][x]);
            }
        }
        BufferedImage scaled = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = scaled.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(raw, 0, 0, targetSize, targetSize, null);
        g2.dispose();
        return scaled;
    }

    public static String formatUuid(String raw) {
        if (raw == null) return "";
        String clean = raw.replace("-", "").trim();
        if (clean.length() != 32) return raw;
        return clean.substring(0, 8) + "-" + clean.substring(8, 12) + "-"
                + clean.substring(12, 16) + "-" + clean.substring(16, 20) + "-" + clean.substring(20);
    }

    private static boolean isValidZipHeader(File f) {
        try (InputStream in = new FileInputStream(f)) {
            byte[] h = new byte[4];
            return in.read(h) == 4 && h[0] == 'P' && h[1] == 'K';
        } catch (IOException e) {
            return false;
        }
    }

    private static AuthException parseAuthError(HttpResponse resp) {
        String rawMsg = "";
        try {
            Map<String, Object> errMap = SimpleJson.parseObject(resp.body);
            Object m = errMap.get("errorMessage");
            if (m != null) rawMsg = m.toString();
        } catch (Exception ignored) {}

        String lower = rawMsg.toLowerCase(Locale.ROOT);
        if (lower.contains("two factor") || lower.contains("totp") || lower.contains("2fa")) {
            return new AuthException("На аккаунте включена 2FA. Введите 6-значный код из приложения.", true);
        }
        if (lower.contains("invalid username or password") || lower.contains("invalid credentials")) {
            return new AuthException("Неверный логин или пароль Ely.by.", false);
        }
        if (rawMsg.isEmpty()) {
            return new AuthException("Ошибка авторизации Ely.by (HTTP " + resp.code + ")", false);
        }
        return new AuthException("Ely.by: " + rawMsg, false);
    }

    private static class HttpResponse {
        final int code;
        final String body;

        HttpResponse(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    private static HttpResponse httpPostJson(String urlStr, String jsonBody) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(urlStr).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        conn.setDoOutput(true);

        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = conn.getOutputStream()) {
            out.write(bytes);
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        String body = "";
        if (stream != null) {
            try (InputStream in = stream; ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int r;
                while ((r = in.read(buf)) != -1) {
                    baos.write(buf, 0, r);
                }
                body = baos.toString("UTF-8");
            }
        }
        return new HttpResponse(code, body);
    }
}
