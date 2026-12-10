package launcher;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

public class MclogsUploader {

    private static final String API_URL = "https://api.mclo.gs/1/log";
    private static final int MAX_BYTES = 450_000;

    public static String upload(File logFile, String fallbackText) throws IOException {
        String content = null;
        if (logFile != null && logFile.exists() && logFile.isFile()) {
            byte[] raw = Files.readAllBytes(logFile.toPath());
            if (raw.length > MAX_BYTES) {
                content = new String(raw, raw.length - MAX_BYTES, MAX_BYTES, StandardCharsets.UTF_8);
            } else {
                content = new String(raw, StandardCharsets.UTF_8);
            }
        }
        if (content == null || content.trim().isEmpty()) {
            content = fallbackText != null ? fallbackText : "";
        }
        if (content.trim().isEmpty()) {
            throw new IOException(I18n.isEn() ? "Log file is empty." : "Файл лога пустой.");
        }

        String formBody = "content=" + URLEncoder.encode(content, "UTF-8");
        byte[] payload = formBody.getBytes(StandardCharsets.UTF_8);

        HttpURLConnection conn = (HttpURLConnection) URI.create(API_URL).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        conn.setRequestProperty("User-Agent", "simple-mc-launcher/" + UpdateChecker.CURRENT_VERSION);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setDoOutput(true);
        try (OutputStream out = conn.getOutputStream()) {
            out.write(payload);
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        String respBody = "";
        if (stream != null) {
            try (InputStream in = stream; ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int r;
                while ((r = in.read(buf)) != -1) {
                    baos.write(buf, 0, r);
                }
                respBody = baos.toString("UTF-8");
            }
        }
        if (code != 200) {
            throw new IOException("mclo.gs HTTP " + code + ": " + respBody);
        }

        Map<String, Object> json = SimpleJson.parseObject(respBody);
        if (!Boolean.TRUE.equals(json.get("success"))) {
            Object err = json.get("error");
            throw new IOException("mclo.gs: " + (err != null ? err.toString() : "upload failed"));
        }
        String url = (String) json.get("url");
        if (url == null || url.trim().isEmpty()) {
            throw new IOException("mclo.gs did not return a URL");
        }
        return url.trim();
    }
}
