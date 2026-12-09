package launcher;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LanTunnelManager {

    public enum Mode {
        PINGGY_FREE("pinggy", "Бесплатный туннель (Pinggy, без VPS)"),
        UPNP_DIRECT("upnp", "Прямой UPnP через роутер (белый IP)"),
        CUSTOM_BORE("bore", "Свой сервер Bore (если есть VPS)");

        public final String id;
        public final String label;

        Mode(String id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String toString() {
            return I18n.t("lan.mode_" + id);
        }
    }

    public interface TunnelListener {
        void onStateChanged(boolean running, String statusText, String publicAddress);
        void onLog(String line);
        void onError(String message);
    }

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile Process sshProcess;
    private volatile Socket boreCtrlSocket;
    private volatile String activeUpnpControlUrl;
    private volatile String activeUpnpServiceType;
    private volatile int activeUpnpPort = -1;
    private volatile String currentPublicAddress = "";
    private volatile long startedAtMillis = 0L;

    public LanTunnelManager() {
        Runtime.getRuntime().addShutdownHook(new Thread(this::stopQuietly, "LanTunnelShutdown"));
    }

    public boolean isRunning() {
        return running.get();
    }

    public String getPublicAddress() {
        return currentPublicAddress;
    }

    public long getUptimeSeconds() {
        if (!running.get() || startedAtMillis <= 0) return 0;
        return Math.max(0, (System.currentTimeMillis() - startedAtMillis) / 1000L);
    }

    public void start(Mode mode, int localPort, String customHost, String customSecret, TunnelListener listener) {
        if (running.getAndSet(true)) {
            return;
        }
        currentPublicAddress = "";
        startedAtMillis = 0L;

        new Thread(() -> {
            try {
                if (localPort < 1 || localPort > 65535) {
                    throw new IOException(I18n.isEn() ? "Enter a valid local port (1 - 65535)" : "Укажите корректный локальный порт (1 - 65535)");
                }
                if (mode == Mode.PINGGY_FREE) {
                    runPinggyTunnel(localPort, listener);
                } else if (mode == Mode.UPNP_DIRECT) {
                    runUpnpMapping(localPort, listener);
                } else if (mode == Mode.CUSTOM_BORE) {
                    runBoreTunnel(localPort, customHost, customSecret, listener);
                }
            } catch (Exception ex) {
                if (running.get()) {
                    listener.onLog((I18n.isEn() ? "[Error] " : "[Ошибка] ") + ex.getMessage());
                    listener.onError(ex.getMessage());
                }
                stopInternal(listener, I18n.t("lan.idle"));
            }
        }, "LanTunnelThread").start();
    }

    public void stop(TunnelListener listener) {
        stopInternal(listener, I18n.isEn() ? "Tunnel stopped" : "Туннель остановлен");
    }

    private void stopQuietly() {
        running.set(false);
        cleanupResources();
    }

    private void stopInternal(TunnelListener listener, String statusMsg) {
        running.set(false);
        currentPublicAddress = "";
        startedAtMillis = 0L;
        cleanupResources();
        if (listener != null) {
            listener.onStateChanged(false, statusMsg, "");
        }
    }

    private void cleanupResources() {
        Process p = sshProcess;
        sshProcess = null;
        if (p != null) {
            try { p.destroy(); } catch (Exception ignored) {}
            try { p.destroyForcibly(); } catch (Exception ignored) {}
        }

        Socket s = boreCtrlSocket;
        boreCtrlSocket = null;
        if (s != null) {
            try { s.close(); } catch (Exception ignored) {}
        }

        String uUrl = activeUpnpControlUrl;
        String uSvc = activeUpnpServiceType;
        int uPort = activeUpnpPort;
        activeUpnpControlUrl = null;
        activeUpnpServiceType = null;
        activeUpnpPort = -1;
        if (uUrl != null && uSvc != null && uPort > 0) {
            try {
                upnpDeletePortMapping(uUrl, uSvc, uPort);
            } catch (Exception ignored) {}
        }
    }

    // ==================== 1. PINGGY FREE TCP TUNNEL (Windows built-in OpenSSH) ====================

    private void runPinggyTunnel(int localPort, TunnelListener listener) throws Exception {
        String sshExe = findSshExecutable();
        if (sshExe == null) {
            throw new IOException(I18n.isEn()
                    ? "Built-in OpenSSH (ssh.exe) not found. Available on Windows 10/11."
                    : "Не найден встроенный OpenSSH (ssh.exe). Доступен на Windows 10/11.");
        }

        listener.onStateChanged(true, I18n.isEn() ? "Connecting to free Pinggy tunnel..." : "Подключение к бесплатному туннелю Pinggy...", "");
        listener.onLog((I18n.isEn() ? "Starting TCP tunnel to free.pinggy.io:443 -> 127.0.0.1:" : "Запуск TCP-туннеля к free.pinggy.io:443 -> 127.0.0.1:") + localPort);

        File askpassBat = new File(System.getProperty("java.io.tmpdir"), "mc_launcher_askpass.bat");
        Files.write(askpassBat.toPath(), "@echo.\r\n".getBytes(StandardCharsets.US_ASCII));

        ProcessBuilder pb = new ProcessBuilder(
                sshExe,
                "-p", "443",
                "-o", "StrictHostKeyChecking=no",
                "-o", "UserKnownHostsFile=NUL",
                "-o", "ServerAliveInterval=30",
                "-o", "ServerAliveCountMax=3",
                "-o", "ExitOnForwardFailure=yes",
                "-T",
                "-R0:127.0.0.1:" + localPort,
                "tcp@free.pinggy.io"
        );
        Map<String, String> env = pb.environment();
        env.put("SSH_ASKPASS", askpassBat.getAbsolutePath());
        env.put("SSH_ASKPASS_REQUIRE", "force");
        env.put("DISPLAY", "none");
        pb.redirectErrorStream(true);

        Process proc = pb.start();
        sshProcess = proc;
        try {
            proc.getOutputStream().close();
        } catch (IOException ignored) {}

        Pattern addrPat = Pattern.compile("tcp://([a-zA-Z0-9.-]+):(\\d+)");
        boolean gotAddr = false;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
            String raw;
            while (running.get() && (raw = reader.readLine()) != null) {
                String clean = raw.replaceAll("\\u001B\\[[0-9;?]*[A-Za-z]", "").trim();
                if (clean.isEmpty()) continue;

                Matcher m = addrPat.matcher(clean);
                if (m.find()) {
                    String host = m.group(1);
                    String port = m.group(2);
                    String addr = host + ":" + port;
                    currentPublicAddress = addr;
                    startedAtMillis = System.currentTimeMillis();
                    gotAddr = true;
                    listener.onLog((I18n.isEn() ? "Address for friends ready: " : "Адрес для друзей готов: ") + addr);
                    listener.onStateChanged(true, I18n.isEn() ? "Tunnel active (Pinggy, ~60 min session)" : "Туннель активен (Pinggy, сессия ~60 мин)", addr);
                } else if (!clean.startsWith("Warning: Permanently added") && !clean.contains("dashboard.pinggy.io")) {
                    listener.onLog(clean);
                }
            }
        }

        int code = proc.waitFor();
        if (running.get()) {
            if (!gotAddr) {
                throw new IOException(I18n.isEn()
                        ? "Failed to open Pinggy tunnel (code " + code + "). Check your internet connection."
                        : "Не удалось открыть туннель Pinggy (код " + code + "). Проверьте интернет.");
            }
            listener.onLog(I18n.isEn()
                    ? "Tunnel session ended (code " + code + "). Click Open Access to start a new one."
                    : "Сессия туннеля завершена (код " + code + "). Можно запустить заново в 1 клик.");
            stopInternal(listener, I18n.isEn() ? "Session ended (click Open Access to reconnect)" : "Сессия завершена (нажмите «Открыть» для новой)");
        }
    }

    private static String findSshExecutable() {
        File sysSsh = new File(System.getenv("SystemRoot") != null ? System.getenv("SystemRoot") : "C:\\Windows",
                "System32\\OpenSSH\\ssh.exe");
        if (sysSsh.exists()) {
            return sysSsh.getAbsolutePath();
        }
        try {
            Process p = new ProcessBuilder("where", "ssh").start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = r.readLine();
                if (line != null && new File(line.trim()).exists()) {
                    return line.trim();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    // ==================== 2. PURE-JAVA UPnP IGD PORT MAPPING ====================

    private void runUpnpMapping(int localPort, TunnelListener listener) throws Exception {
        listener.onStateChanged(true, "Поиск роутера с поддержкой UPnP...", "");
        listener.onLog("Отправка SSDP-запроса в локальную сеть...");

        String locationUrl = discoverUpnpGatewayLocation();
        if (locationUrl == null) {
            throw new IOException("Роутер с UPnP не найден. Включите UPnP в настройках роутера или выберите бесплатный туннель Pinggy.");
        }
        listener.onLog("Найден роутер: " + locationUrl);

        String[] ctrl = fetchUpnpControlUrl(locationUrl);
        if (ctrl == null) {
            throw new IOException("Роутер не поддерживает WANIPConnection / WANPPPConnection. Используйте туннель Pinggy.");
        }
        String controlUrl = ctrl[0];
        String serviceType = ctrl[1];
        String localIp = detectLocalLanIp();
        listener.onLog("Проброс порта TCP " + localPort + " -> " + localIp + ":" + localPort + "...");

        upnpAddPortMapping(controlUrl, serviceType, localPort, localIp);
        activeUpnpControlUrl = controlUrl;
        activeUpnpServiceType = serviceType;
        activeUpnpPort = localPort;

        String externalIp = upnpGetExternalIp(controlUrl, serviceType);
        if (externalIp == null || externalIp.isEmpty() || externalIp.startsWith("10.") || externalIp.startsWith("100.64.")) {
            try {
                String webIp = MojangAPI.httpGet("https://api.ipify.org").trim();
                if (externalIp != null && !externalIp.equals(webIp)) {
                    listener.onLog("Внимание: IP роутера (" + externalIp + ") отличается от внешнего (" + webIp + ") - возможно серый IP (CGNAT). Если друг не сможет зайти, выберите Pinggy.");
                }
                if (externalIp == null || externalIp.isEmpty()) externalIp = webIp;
            } catch (Exception ignored) {}
        }

        if (externalIp == null || externalIp.isEmpty()) {
            throw new IOException("Порт открыт, но не удалось определить внешний IP.");
        }

        String addr = externalIp + ":" + localPort;
        currentPublicAddress = addr;
        startedAtMillis = System.currentTimeMillis();
        listener.onLog("UPnP порт открыт! Адрес для друзей: " + addr);
        listener.onStateChanged(true, "UPnP активен (прямое подключение)", addr);

        // Keep running state until stopped
        while (running.get()) {
            Thread.sleep(500);
        }
    }

    private static String discoverUpnpGatewayLocation() {
        String[] targets = {
                "urn:schemas-upnp-org:device:InternetGatewayDevice:1",
                "urn:schemas-upnp-org:service:WANIPConnection:1",
                "urn:schemas-upnp-org:service:WANPPPConnection:1"
        };
        try (DatagramSocket sock = new DatagramSocket()) {
            sock.setSoTimeout(2200);
            InetAddress group = InetAddress.getByName("239.255.255.250");
            for (String st : targets) {
                String req = "M-SEARCH * HTTP/1.1\r\n"
                        + "HOST: 239.255.255.250:1900\r\n"
                        + "ST: " + st + "\r\n"
                        + "MAN: \"ssdp:discover\"\r\n"
                        + "MX: 2\r\n\r\n";
                byte[] bytes = req.getBytes(StandardCharsets.US_ASCII);
                sock.send(new DatagramPacket(bytes, bytes.length, group, 1900));
            }
            byte[] buf = new byte[4096];
            long deadline = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < deadline) {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                try {
                    sock.receive(pkt);
                } catch (SocketTimeoutException te) {
                    break;
                }
                String resp = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8);
                Matcher m = Pattern.compile("(?i)^LOCATION:\\s*(\\S+)", Pattern.MULTILINE).matcher(resp);
                if (m.find()) {
                    return m.group(1).trim();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String[] fetchUpnpControlUrl(String locationUrl) throws IOException {
        String xml = MojangAPI.httpGet(locationUrl);
        URI base = URI.create(locationUrl);
        String[] services = {
                "urn:schemas-upnp-org:service:WANIPConnection:1",
                "urn:schemas-upnp-org:service:WANIPConnection:2",
                "urn:schemas-upnp-org:service:WANPPPConnection:1"
        };
        for (String svc : services) {
            int idx = xml.indexOf(svc);
            if (idx != -1) {
                int endIdx = xml.indexOf("</service>", idx);
                String block = endIdx != -1 ? xml.substring(idx, endIdx) : xml.substring(idx);
                Matcher m = Pattern.compile("<controlURL>\\s*([^<]+)\\s*</controlURL>", Pattern.CASE_INSENSITIVE).matcher(block);
                if (m.find()) {
                    String rel = m.group(1).trim();
                    String abs = rel.startsWith("http") ? rel : base.resolve(rel).toString();
                    return new String[]{abs, svc};
                }
            }
        }
        return null;
    }

    private static void upnpAddPortMapping(String controlUrl, String serviceType, int port, String localIp) throws IOException {
        String body = "<?xml version=\"1.0\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:AddPortMapping xmlns:u=\"" + serviceType + "\">"
                + "<NewRemoteHost></NewRemoteHost>"
                + "<NewExternalPort>" + port + "</NewExternalPort>"
                + "<NewProtocol>TCP</NewProtocol>"
                + "<NewInternalPort>" + port + "</NewInternalPort>"
                + "<NewInternalClient>" + localIp + "</NewInternalClient>"
                + "<NewEnabled>1</NewEnabled>"
                + "<NewPortMappingDescription>MinecraftLAN</NewPortMappingDescription>"
                + "<NewLeaseDuration>0</NewLeaseDuration>"
                + "</u:AddPortMapping></s:Body></s:Envelope>";
        sendUpnpSoap(controlUrl, serviceType, "AddPortMapping", body);
    }

    private static void upnpDeletePortMapping(String controlUrl, String serviceType, int port) throws IOException {
        String body = "<?xml version=\"1.0\"?>"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                + "<s:Body><u:DeletePortMapping xmlns:u=\"" + serviceType + "\">"
                + "<NewRemoteHost></NewRemoteHost>"
                + "<NewExternalPort>" + port + "</NewExternalPort>"
                + "<NewProtocol>TCP</NewProtocol>"
                + "</u:DeletePortMapping></s:Body></s:Envelope>";
        sendUpnpSoap(controlUrl, serviceType, "DeletePortMapping", body);
    }

    private static String upnpGetExternalIp(String controlUrl, String serviceType) {
        try {
            String body = "<?xml version=\"1.0\"?>"
                    + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">"
                    + "<s:Body><u:GetExternalIPAddress xmlns:u=\"" + serviceType + "\"></u:GetExternalIPAddress></s:Body></s:Envelope>";
            String resp = sendUpnpSoap(controlUrl, serviceType, "GetExternalIPAddress", body);
            Matcher m = Pattern.compile("<NewExternalIPAddress>\\s*([^<]+)\\s*</NewExternalIPAddress>", Pattern.CASE_INSENSITIVE).matcher(resp);
            if (m.find()) {
                return m.group(1).trim();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String sendUpnpSoap(String controlUrl, String serviceType, String action, String xmlBody) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(controlUrl).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        conn.setRequestProperty("SOAPAction", "\"" + serviceType + "#" + action + "\"");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        conn.setDoOutput(true);
        byte[] data = xmlBody.getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = conn.getOutputStream()) {
            out.write(data);
        }
        int code = conn.getResponseCode();
        InputStream in = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        String resp = "";
        if (in != null) {
            try (InputStream s = in; ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[2048];
                int r;
                while ((r = s.read(buf)) != -1) baos.write(buf, 0, r);
                resp = baos.toString("UTF-8");
            }
        }
        if (code != 200) {
            throw new IOException("UPnP " + action + " отклонен роутером (HTTP " + code + ")");
        }
        return resp;
    }

    private static String detectLocalLanIp() {
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName("8.8.8.8"), 53);
            String ip = s.getLocalAddress().getHostAddress();
            if (ip != null && !ip.startsWith("127.")) return ip;
        } catch (Exception ignored) {}
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    // ==================== 3. PURE-JAVA NATIVE BORE PROTOCOL CLIENT (For Custom VPS) ====================

    private void runBoreTunnel(int localPort, String hostInput, String secret, TunnelListener listener) throws Exception {
        String host = (hostInput == null || hostInput.trim().isEmpty()) ? "bore.pub" : hostInput.trim();
        int ctrlPort = 7835;
        if (host.contains(":")) {
            String[] hp = host.split(":");
            host = hp[0].trim();
            ctrlPort = Integer.parseInt(hp[1].trim());
        }

        listener.onStateChanged(true, "Подключение к Bore (" + host + ":" + ctrlPort + ")...", "");
        listener.onLog("Подключение к Bore серверу " + host + ":" + ctrlPort + "...");

        Socket ctrl = new Socket();
        ctrl.connect(new InetSocketAddress(host, ctrlPort), 10000);
        boreCtrlSocket = ctrl;

        InputStream in = ctrl.getInputStream();
        OutputStream out = ctrl.getOutputStream();

        if (secret != null && !secret.trim().isEmpty()) {
            String challengeJson = readNullDelimitedFrame(in);
            Map<String, Object> ch = SimpleJson.parseObject(challengeJson);
            String challenge = (String) ch.get("Challenge");
            if (challenge != null) {
                String tag = computeBoreHmac(secret.trim(), challenge);
                sendNullDelimitedFrame(out, "{\"Authenticate\":\"" + tag + "\"}");
            }
        }

        sendNullDelimitedFrame(out, "{\"Hello\":0}");
        String helloResp = readNullDelimitedFrame(in);
        Map<String, Object> hMap = SimpleJson.parseObject(helloResp);
        if (hMap.containsKey("Error")) {
            throw new IOException("Сервер Bore вернул ошибку: " + hMap.get("Error"));
        }
        Object pubPortObj = hMap.get("Hello");
        if (!(pubPortObj instanceof Number)) {
            throw new IOException("Неожиданный ответ Bore: " + helloResp);
        }
        int pubPort = ((Number) pubPortObj).intValue();
        String addr = host + ":" + pubPort;
        currentPublicAddress = addr;
        startedAtMillis = System.currentTimeMillis();

        listener.onLog("Bore туннель открыт: " + addr + " -> 127.0.0.1:" + localPort);
        listener.onStateChanged(true, "Bore туннель активен", addr);

        final String finalHost = host;
        final int finalCtrlPort = ctrlPort;
        final String finalSecret = secret;
        while (running.get()) {
            String frame = readNullDelimitedFrame(in);
            if (frame == null) break;
            Map<String, Object> msg = SimpleJson.parseObject(frame);
            if (msg.containsKey("Connection")) {
                String connId = String.valueOf(msg.get("Connection"));
                listener.onLog("Подключение игрока (" + connId.substring(0, Math.min(8, connId.length())) + ")...");
                new Thread(() -> proxyBoreConnection(finalHost, finalCtrlPort, finalSecret, connId, localPort),
                        "BoreProxy-" + connId).start();
            } else if (msg.containsKey("Error")) {
                listener.onLog("Bore: " + msg.get("Error"));
            }
        }

        if (running.get()) {
            stopInternal(listener, "Соединение с Bore закрыто");
        }
    }

    private void proxyBoreConnection(String host, int ctrlPort, String secret, String connId, int localPort) {
        try (Socket remote = new Socket();
             Socket local = new Socket()) {
            remote.connect(new InetSocketAddress(host, ctrlPort), 10000);
            InputStream rIn = remote.getInputStream();
            OutputStream rOut = remote.getOutputStream();

            if (secret != null && !secret.trim().isEmpty()) {
                String chJson = readNullDelimitedFrame(rIn);
                Map<String, Object> ch = SimpleJson.parseObject(chJson);
                String challenge = (String) ch.get("Challenge");
                if (challenge != null) {
                    sendNullDelimitedFrame(rOut, "{\"Authenticate\":\"" + computeBoreHmac(secret.trim(), challenge) + "\"}");
                }
            }
            sendNullDelimitedFrame(rOut, "{\"Accept\":\"" + connId + "\"}");
            local.connect(new InetSocketAddress("127.0.0.1", localPort), 5000);

            Thread t1 = new Thread(() -> pipeStreams(rIn, local), "BoreR2L");
            Thread t2 = new Thread(() -> pipeStreams(getIn(local), remote), "BoreL2R");
            t1.start();
            t2.start();
            t1.join();
            t2.join();
        } catch (Exception ignored) {}
    }

    private static InputStream getIn(Socket s) {
        try { return s.getInputStream(); } catch (IOException e) { return new ByteArrayInputStream(new byte[0]); }
    }

    private static void pipeStreams(InputStream in, Socket dst) {
        try {
            OutputStream out = dst.getOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
                out.flush();
            }
        } catch (Exception ignored) {
        } finally {
            try { dst.shutdownOutput(); } catch (Exception ignored) {}
        }
    }

    private static void sendNullDelimitedFrame(OutputStream out, String json) throws IOException {
        out.write(json.getBytes(StandardCharsets.UTF_8));
        out.write(0);
        out.flush();
    }

    private static String readNullDelimitedFrame(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == 0) {
                return baos.toString("UTF-8");
            }
            baos.write(b);
            if (baos.size() > 65536) {
                throw new IOException("Слишком большой кадр протокола Bore");
            }
        }
        return null;
    }

    private static String computeBoreHmac(String secret, String challengeUuid) throws Exception {
        byte[] keyHash = java.security.MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(keyHash, "HmacSHA256"));
        byte[] uuidBytes = uuidToBytes(challengeUuid);
        byte[] tag = mac.doFinal(uuidBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : tag) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static byte[] uuidToBytes(String uuidStr) {
        UUID u = UUID.fromString(uuidStr);
        long msb = u.getMostSignificantBits();
        long lsb = u.getLeastSignificantBits();
        byte[] b = new byte[16];
        for (int i = 0; i < 8; i++) {
            b[i] = (byte) (msb >>> (8 * (7 - i)));
            b[8 + i] = (byte) (lsb >>> (8 * (7 - i)));
        }
        return b;
    }

    // ==================== 4. MINECRAFT LAN PORT AUTO-DETECTION ====================

    public static int detectActiveMinecraftPort(File gameDir) {
        List<File> candidates = new ArrayList<>();
        if (gameDir != null) {
            File latestLog = new File(gameDir, "logs/latest.log");
            File launcherLog = new File(gameDir, "launcher_game.log");
            if (latestLog.exists()) candidates.add(latestLog);
            if (launcherLog.exists()) candidates.add(launcherLog);
        }
        candidates.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));

        Pattern[] pats = {
                Pattern.compile("Local game hosted on port\\s+(\\d+)", Pattern.CASE_INSENSITIVE),
                Pattern.compile("Started serving on\\s+(\\d+)", Pattern.CASE_INSENSITIVE),
                Pattern.compile("на порту\\s+(\\d+)", Pattern.CASE_INSENSITIVE),
                Pattern.compile("Starting Minecraft server on [^:]*:(\\d+)", Pattern.CASE_INSENSITIVE)
        };

        for (File f : candidates) {
            String tail = readFileTail(f, 32768);
            String[] lines = tail.split("\\r?\\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String line = lines[i];
                for (Pattern p : pats) {
                    Matcher m = p.matcher(line);
                    if (m.find()) {
                        try {
                            int port = Integer.parseInt(m.group(1));
                            if (port > 0 && port <= 65535 && isLocalPortOpen(port)) {
                                return port;
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
        }

        // Also check standard local Minecraft Server port 25565
        if (isLocalPortOpen(25565)) {
            return 25565;
        }
        return -1;
    }

    public static boolean isLocalPortOpen(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 150);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String readFileTail(File f, int maxBytes) {
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            long start = Math.max(0, len - maxBytes);
            raf.seek(start);
            byte[] buf = new byte[(int) (len - start)];
            int n = raf.read(buf);
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Exception e) {
            return "";
        }
    }
}
