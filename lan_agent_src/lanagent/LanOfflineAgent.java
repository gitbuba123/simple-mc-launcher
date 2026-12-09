package lanagent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.charset.StandardCharsets;
import java.security.ProtectionDomain;

/**
 * Lightweight zero-dependency Java agent that sets IntegratedServer onlineMode=false
 * on Minecraft 1.3 - 1.12.2 (Vanilla & Forge) so LAN multiplayer does not kick
 * offline / non-Mojang friends with "Invalid session / Invalid token".
 */
public class LanOfflineAgent {

    private static final byte[] MARKER = "Starting integrated minecraft server".getBytes(StandardCharsets.UTF_8);

    public static void premain(String agentArgs, Instrumentation inst) {
        inst.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                if (classfileBuffer == null || classfileBuffer.length < 64) {
                    return null;
                }
                if (!containsBytes(classfileBuffer, MARKER)) {
                    return null;
                }

                // In IntegratedServer.startServer() across 1.3 - 1.12.2 (Vanilla & Forge):
                //   aload_0; iconst_1; invokevirtual setOnlineMode(Z)V
                //   aload_0; iconst_1; invokevirtual setCanSpawnAnimals(Z)V
                //   aload_0; iconst_1; invokevirtual setCanSpawnNPCs(Z)V
                //   aload_0; iconst_1; invokevirtual setAllowPvp(Z)V
                //   aload_0; iconst_1; invokevirtual setAllowFlight(Z)V
                // Each call is 5 bytes: 0x2A (aload_0), 0x04 (iconst_1), 0xB6 (invokevirtual), hi, lo.
                int limit = classfileBuffer.length - 25;
                for (int i = 0; i <= limit; i++) {
                    if (isFiveTrueSetters(classfileBuffer, i)) {
                        byte[] patched = classfileBuffer.clone();
                        patched[i + 1] = 0x03; // iconst_0 -> setOnlineMode(false)
                        System.out.println("[LanOfflineAgent] Patched IntegratedServer (" + className + ") -> onlineMode=false");
                        return patched;
                    }
                }

                // Fallback: 4 consecutive true setters (older 1.3-1.6 variants)
                int limit4 = classfileBuffer.length - 20;
                for (int i = 0; i <= limit4; i++) {
                    if (isFourTrueSetters(classfileBuffer, i)) {
                        byte[] patched = classfileBuffer.clone();
                        patched[i + 1] = 0x03; // iconst_0 -> setOnlineMode(false)
                        System.out.println("[LanOfflineAgent] Patched legacy IntegratedServer (" + className + ") -> onlineMode=false");
                        return patched;
                    }
                }
                return null;
            }
        }, false);
    }

    private static boolean isFiveTrueSetters(byte[] b, int o) {
        return isTrueSetter(b, o)
                && isTrueSetter(b, o + 5)
                && isTrueSetter(b, o + 10)
                && isTrueSetter(b, o + 15)
                && isTrueSetter(b, o + 20);
    }

    private static boolean isFourTrueSetters(byte[] b, int o) {
        return isTrueSetter(b, o)
                && isTrueSetter(b, o + 5)
                && isTrueSetter(b, o + 10)
                && isTrueSetter(b, o + 15);
    }

    private static boolean isTrueSetter(byte[] b, int o) {
        return b[o] == 0x2A && b[o + 1] == 0x04 && b[o + 2] == (byte) 0xB6;
    }

    private static boolean containsBytes(byte[] haystack, byte[] needle) {
        int max = haystack.length - needle.length;
        outer:
        for (int i = 0; i <= max; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
