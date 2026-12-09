package retrofix;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.launchwrapper.AlphaVanillaTweaker;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

public class RetroTweaker implements ITweaker {

    private final AlphaVanillaTweaker delegate = new AlphaVanillaTweaker();
    private static volatile File gameDirOverride;
    private static volatile int localHttpPort = -1;
    private static HttpServer server;

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
        gameDirOverride = gameDir;
        delegate.acceptOptions(args, gameDir, assetsDir, profile);
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        startLocalServer();
        classLoader.addClassLoaderExclusion("retrofix.");
        classLoader.registerTransformer("retrofix.RetroTransformer");
        delegate.injectIntoClassLoader(classLoader);
    }

    @Override
    public String getLaunchTarget() {
        return delegate.getLaunchTarget();
    }

    @Override
    public String[] getLaunchArguments() {
        return delegate.getLaunchArguments();
    }

    public static String rewriteListmapsHost(String originalHost) {
        int port = localHttpPort;
        return port > 0 ? ("127.0.0.1:" + port) : originalHost;
    }

    public static File resolveGameDir(File fallback) {
        File override = gameDirOverride;
        if (override != null) {
            if (!override.exists()) {
                override.mkdirs();
            }
            return override;
        }
        return fallback;
    }

    private static synchronized void startLocalServer() {
        if (server != null) {
            return;
        }
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/listmaps.jsp", (HttpExchange exchange) -> {
                byte[] body = "-;-;-;-;-".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            });
            server.createContext("/", (HttpExchange exchange) -> {
                byte[] body = "1".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            });
            server.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "RetroFix-HTTP");
                t.setDaemon(true);
                return t;
            }));
            server.start();
            localHttpPort = server.getAddress().getPort();
            System.out.println("[RetroFix] Local level-list stub active on 127.0.0.1:" + localHttpPort);
        } catch (IOException e) {
            System.err.println("[RetroFix] Could not start local HTTP stub: " + e.getMessage());
        }
    }
}
