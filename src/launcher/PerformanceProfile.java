package launcher;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

public class PerformanceProfile {

    public enum Preset {
        AUTO("auto", "Автоподбор под этот ПК"),
        POTATO("potato", "Очень слабый ПК (минимум ОЗУ и CPU)"),
        LOW_END("low", "Слабый ПК (баланс FPS / ОЗУ)"),
        STANDARD("standard", "Стандартный (G1GC, плавный FPS)"),
        CUSTOM("custom", "Ручной (только свои флаги)");

        public final String id;
        public final String label;

        Preset(String id, String label) {
            this.id = id;
            this.label = label;
        }

        public static Preset fromId(String id) {
            if (id != null) {
                for (Preset p : values()) {
                    if (p.id.equalsIgnoreCase(id.trim())) {
                        return p;
                    }
                }
            }
            return AUTO;
        }

        @Override
        public String toString() {
            return I18n.t("perf." + id);
        }
    }

    public static class HardwareInfo {
        public final long totalRamMb;
        public final int cpuCores;
        public final boolean is64Bit;

        public HardwareInfo(long totalRamMb, int cpuCores, boolean is64Bit) {
            this.totalRamMb = totalRamMb;
            this.cpuCores = cpuCores;
            this.is64Bit = is64Bit;
        }

        public String formatRamGb() {
            double gb = totalRamMb / 1024.0;
            String unit = I18n.isEn() ? " GB" : " ГБ";
            if (Math.abs(gb - Math.round(gb)) < 0.15) {
                return Math.round(gb) + unit;
            }
            return String.format(Locale.US, "%.1f" + unit, gb);
        }
    }

    private static HardwareInfo cachedHardware;

    public static HardwareInfo detectHardware() {
        if (cachedHardware != null) {
            return cachedHardware;
        }
        long totalRamMb = 4096L;
        try {
            java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean) {
                long bytes = ((com.sun.management.OperatingSystemMXBean) bean).getTotalPhysicalMemorySize();
                if (bytes > 0) {
                    totalRamMb = bytes / (1024L * 1024L);
                }
            }
        } catch (Throwable ignored) {}

        int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        String arch = System.getProperty("os.arch", "amd64").toLowerCase(Locale.ROOT);
        boolean is64 = arch.contains("64") || "64".equals(System.getProperty("sun.arch.data.model"));

        cachedHardware = new HardwareInfo(totalRamMb, cores, is64);
        return cachedHardware;
    }

    public static Preset resolveEffectivePreset(Preset selected, HardwareInfo hw) {
        if (selected != Preset.AUTO) {
            return selected;
        }
        if (hw.totalRamMb <= 4300 || hw.cpuCores <= 2 || !hw.is64Bit) {
            return Preset.POTATO;
        }
        if (hw.totalRamMb <= 8500 || hw.cpuCores <= 4) {
            return Preset.LOW_END;
        }
        return Preset.STANDARD;
    }

    public static int recommendRamMb(HardwareInfo hw, Preset effective, boolean withForge) {
        int rec;
        if (effective == Preset.POTATO) {
            if (hw.totalRamMb <= 2200) {
                rec = 768;
            } else if (hw.totalRamMb <= 4300) {
                rec = withForge ? 1280 : 1024;
            } else {
                rec = withForge ? 1280 : 1024;
            }
        } else if (effective == Preset.LOW_END) {
            if (hw.totalRamMb <= 4300) {
                rec = 1280;
            } else if (hw.totalRamMb <= 6400) {
                rec = 1536;
            } else {
                rec = 2048;
            }
        } else {
            if (hw.totalRamMb >= 15000 && withForge) {
                rec = 3072;
            } else {
                rec = 2048;
            }
        }

        if (!hw.is64Bit) {
            rec = Math.min(rec, 1024);
        }
        // Leave enough RAM for Windows so the OS does not start paging heavily
        long safeMax = Math.max(512L, hw.totalRamMb - 1280L);
        return (int) Math.min(rec, safeMax);
    }

    public static int resolveEffectiveRamMb(Config config, HardwareInfo hw, boolean withForge) {
        Preset selected = Preset.fromId(config.getPerformancePreset());
        Preset effective = resolveEffectivePreset(selected, hw);
        if (config.getRamMb() <= 0) {
            return recommendRamMb(hw, effective, withForge);
        }
        int ram = Math.max(512, config.getRamMb());
        if (!hw.is64Bit) {
            ram = Math.min(ram, 1024);
        }
        return ram;
    }

    public static String getShortPresetName(Preset p) {
        return I18n.t("perf.short." + p.id);
    }

    public static String describeActiveSetup(Config config, HardwareInfo hw, boolean withForge) {
        Preset selected = Preset.fromId(config.getPerformancePreset());
        Preset effective = resolveEffectivePreset(selected, hw);
        int ram = resolveEffectiveRamMb(config, hw, withForge);
        boolean en = I18n.isEn();
        String gcName;
        if (effective == Preset.POTATO) {
            gcName = en ? "CMS + low RAM" : "CMS + экономия ОЗУ";
        } else if (effective == Preset.LOW_END || effective == Preset.STANDARD) {
            gcName = "G1GC";
        } else {
            gcName = en ? "manual flags" : "ручные флаги";
        }
        String prefix = selected == Preset.AUTO
                ? (en ? "Auto: " : "Автоподбор: ") + getShortPresetName(effective)
                : getShortPresetName(effective);
        return en
                ? "PC: " + hw.formatRamGb() + " RAM, " + hw.cpuCores + " cores -> " + prefix + " (" + ram + " MB, " + gcName + ")"
                : "ПК: " + hw.formatRamGb() + " ОЗУ, " + hw.cpuCores + " яд. -> " + prefix + " (" + ram + " MB, " + gcName + ")";
    }

    public static List<String> buildJvmArgs(Config config, HardwareInfo hw, boolean withForge) {
        Preset selected = Preset.fromId(config.getPerformancePreset());
        Preset effective = resolveEffectivePreset(selected, hw);
        int xmx = resolveEffectiveRamMb(config, hw, withForge);
        int xms;
        if (effective == Preset.POTATO) {
            xms = Math.min(256, xmx);
        } else {
            xms = Math.min(512, xmx);
        }

        List<String> args = new ArrayList<>();
        args.add("-Xmx" + xmx + "M");
        args.add("-Xms" + xms + "M");

        if (effective == Preset.POTATO) {
            int gcThreads = Math.max(1, Math.min(2, hw.cpuCores / 2));
            args.add("-XX:+UseConcMarkSweepGC");
            args.add("-XX:-UseAdaptiveSizePolicy");
            args.add("-Xmn128M");
            args.add("-XX:ParallelGCThreads=" + gcThreads);
            args.add("-XX:+UseCompressedOops");
            args.add("-XX:+DisableExplicitGC");
            args.add("-XX:+OptimizeStringConcat");
            args.add("-Dforge.forceNoStencil=true");
            args.add("-Dfml.readTimeout=120");
        } else if (effective == Preset.LOW_END) {
            args.add("-XX:+UseG1GC");
            args.add("-XX:+UnlockExperimentalVMOptions");
            args.add("-XX:G1NewSizePercent=20");
            args.add("-XX:G1ReservePercent=20");
            args.add("-XX:MaxGCPauseMillis=50");
            args.add("-XX:G1HeapRegionSize=16M");
            args.add("-XX:+UseCompressedOops");
            args.add("-XX:+DisableExplicitGC");
            args.add("-Dfml.readTimeout=120");
        } else if (effective == Preset.STANDARD) {
            args.add("-XX:+UseG1GC");
            args.add("-XX:+UnlockExperimentalVMOptions");
            args.add("-XX:G1NewSizePercent=20");
            args.add("-XX:G1ReservePercent=20");
            args.add("-XX:MaxGCPauseMillis=50");
            args.add("-XX:G1HeapRegionSize=32M");
            args.add("-XX:+DisableExplicitGC");
        }

        String custom = config.getCustomJvmArgs();
        if (custom != null && !custom.trim().isEmpty()) {
            for (String token : custom.trim().split("\\s+")) {
                if (!token.isEmpty()) {
                    args.add(token);
                }
            }
        }

        return args;
    }

    public static String optimizeGameOptionsForLowEnd(File gameDir) throws IOException {
        if (!gameDir.exists()) {
            gameDir.mkdirs();
        }
        Map<String, String> vanillaUpdates = new LinkedHashMap<>();
        vanillaUpdates.put("renderDistance", "4");
        vanillaUpdates.put("fancyGraphics", "false");
        vanillaUpdates.put("clouds", "false");
        vanillaUpdates.put("particles", "2");
        vanillaUpdates.put("ao", "0");
        vanillaUpdates.put("mipmapLevels", "0");
        vanillaUpdates.put("entityShadows", "false");
        vanillaUpdates.put("useVbo", "true");
        vanillaUpdates.put("fboEnable", "true");
        vanillaUpdates.put("enableVsync", "false");
        vanillaUpdates.put("maxFps", "120");
        vanillaUpdates.put("bobView", "false");

        File optionsFile = new File(gameDir, "options.txt");
        patchColonKeyValueFile(optionsFile, vanillaUpdates);

        File optiFineFile = new File(gameDir, "optionsof.txt");
        boolean patchedOf = false;
        if (optiFineFile.exists()) {
            Map<String, String> ofUpdates = new LinkedHashMap<>();
            ofUpdates.put("ofFastRender", "true");
            ofUpdates.put("ofFastMath", "true");
            ofUpdates.put("ofSmoothFps", "false");
            ofUpdates.put("ofLazyChunkLoading", "true");
            ofUpdates.put("ofSmartAnimations", "true");
            ofUpdates.put("ofClouds", "3");
            ofUpdates.put("ofFogType", "3");
            ofUpdates.put("ofTrees", "1");
            ofUpdates.put("ofRain", "3");
            ofUpdates.put("ofAnimatedWater", "2");
            ofUpdates.put("ofAnimatedLava", "2");
            ofUpdates.put("ofAnimatedFire", "false");
            ofUpdates.put("ofAnimatedPortal", "false");
            ofUpdates.put("ofAnimatedRedstone", "false");
            ofUpdates.put("ofAnimatedExplosion", "false");
            ofUpdates.put("ofAnimatedFlame", "false");
            ofUpdates.put("ofAnimatedSmoke", "false");
            patchColonKeyValueFile(optiFineFile, ofUpdates);
            patchedOf = true;
        }

        if (I18n.isEn()) {
            return patchedOf
                    ? "Optimized options.txt and optionsof.txt (4 chunks render distance, Fast graphics, VBO, Fast Render)."
                    : "Optimized options.txt (4 chunks render distance, Fast graphics, clouds & shadows off, VBO).";
        }
        return patchedOf
                ? "Оптимизированы options.txt и optionsof.txt (дальность 4 чанка, быстрая графика, VBO, Fast Render)."
                : "Оптимизирован options.txt (дальность 4 чанка, быстрая графика, без облаков и теней, VBO).";
    }

    private static void patchColonKeyValueFile(File file, Map<String, String> updates) throws IOException {
        List<String> lines = file.exists()
                ? new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8))
                : new ArrayList<>();
        Set<String> applied = new HashSet<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int idx = line.indexOf(':');
            if (idx > 0) {
                String key = line.substring(0, idx).trim();
                if (updates.containsKey(key)) {
                    lines.set(i, key + ":" + updates.get(key));
                    applied.add(key);
                }
            }
        }
        for (Map.Entry<String, String> e : updates.entrySet()) {
            if (!applied.contains(e.getKey())) {
                lines.add(e.getKey() + ":" + e.getValue());
            }
        }
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
    }
}
