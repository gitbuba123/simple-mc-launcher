package serverlauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ServerCatalog {

    public static class ServerEntry {
        public final String id;
        public final String displayName;
        public final String category;
        public final String downloadUrl;
        public final boolean requiresEula;

        public ServerEntry(String id, String displayName, String category, String downloadUrl, boolean requiresEula) {
            this.id = id;
            this.displayName = displayName;
            this.category = category;
            this.downloadUrl = downloadUrl;
            this.requiresEula = requiresEula;
        }

        @Override
        public String toString() {
            if ("Release".equalsIgnoreCase(category)) {
                return displayName;
            }
            return displayName + "  (" + category + ")";
        }
    }

    private static final List<ServerEntry> ENTRIES = new ArrayList<>();

    static {
        // Releases 1.12.2 down to 1.0.0
        add("1.12.2", "1.12.2", "Release", "https://piston-data.mojang.com/v1/objects/886945bfb2b978778c3a0288fd7fab09d315b25f/server.jar", true);
        add("1.12.1", "1.12.1", "Release", "https://piston-data.mojang.com/v1/objects/561c7b2d54bae80cc06b05d950633a9ac95da816/server.jar", true);
        add("1.12", "1.12", "Release", "https://piston-data.mojang.com/v1/objects/8494e844e911ea0d63878f64da9dcc21f53a3463/server.jar", true);
        add("1.11.2", "1.11.2", "Release", "https://piston-data.mojang.com/v1/objects/f00c294a1576e03fddcac777c3cf4c7d404c4ba4/server.jar", true);
        add("1.11.1", "1.11.1", "Release", "https://piston-data.mojang.com/v1/objects/1f97bd101e508d7b52b3d6a7879223b000b5eba0/server.jar", true);
        add("1.11", "1.11", "Release", "https://piston-data.mojang.com/v1/objects/48820c84cb1ed502cb5b2fe23b8153d5e4fa61c0/server.jar", true);
        add("1.10.2", "1.10.2", "Release", "https://piston-data.mojang.com/v1/objects/3d501b23df53c548254f5e3f66492d178a48db63/server.jar", true);
        add("1.10.1", "1.10.1", "Release", "https://piston-data.mojang.com/v1/objects/cb4c6f9f51a845b09a8861cdbe0eea3ff6996dee/server.jar", true);
        add("1.10", "1.10", "Release", "https://piston-data.mojang.com/v1/objects/a96617ffdf5dabbb718ab11a9a68e50545fc5bee/server.jar", true);
        add("1.9.4", "1.9.4", "Release", "https://piston-data.mojang.com/v1/objects/edbb7b1758af33d365bf835eb9d13de005b1e274/server.jar", true);
        add("1.9.3", "1.9.3", "Release", "https://piston-data.mojang.com/v1/objects/8e897b6b6d784f745332644f4d104f7a6e737ccf/server.jar", true);
        add("1.9.2", "1.9.2", "Release", "https://piston-data.mojang.com/v1/objects/2b95cc7b136017e064c46d04a5825fe4cfa1be30/server.jar", true);
        add("1.9.1", "1.9.1", "Release", "https://piston-data.mojang.com/v1/objects/bf95d9118d9b4b827f524c878efd275125b56181/server.jar", true);
        add("1.9", "1.9", "Release", "https://piston-data.mojang.com/v1/objects/b4d449cf2918e0f3bd8aa18954b916a4d1880f0d/server.jar", true);
        add("1.8.9", "1.8.9", "Release", "https://launcher.mojang.com/v1/objects/b58b2ceb36e01bcd8dbf49c8fb66c55a9f0676cd/server.jar", true);
        add("1.8.8", "1.8.8", "Release", "https://launcher.mojang.com/v1/objects/5fafba3f58c40dc51b5c3ca72a98f62dfdae1db7/server.jar", true);
        add("1.8.7", "1.8.7", "Release", "https://launcher.mojang.com/v1/objects/35c59e16d1f3b751cd20b76b9b8a19045de363a9/server.jar", true);
        add("1.8.6", "1.8.6", "Release", "https://launcher.mojang.com/v1/objects/2bd44b53198f143fb278f8bec3a505dad0beacd2/server.jar", true);
        add("1.8.5", "1.8.5", "Release", "https://launcher.mojang.com/v1/objects/ea6dd23658b167dbc0877015d1072cac21ab6eee/server.jar", true);
        add("1.8.4", "1.8.4", "Release", "https://launcher.mojang.com/v1/objects/dd4b5eba1c79500390e0b0f45162fa70d38f8a3d/server.jar", true);
        add("1.8.3", "1.8.3", "Release", "https://launcher.mojang.com/v1/objects/163ba351cb86f6390450bb2a67fafeb92b6c0f2f/server.jar", true);
        add("1.8.2", "1.8.2", "Release", "https://launcher.mojang.com/v1/objects/a37bdd5210137354ed1bfe3dac0a5b77fe08fe2e/server.jar", true);
        add("1.8.1", "1.8.1", "Release", "https://launcher.mojang.com/v1/objects/68bfb524888f7c0ab939025e07e5de08843dac0f/server.jar", true);
        add("1.8", "1.8", "Release", "https://launcher.mojang.com/v1/objects/a028f00e678ee5c6aef0e29656dca091b5df11c7/server.jar", true);
        add("1.7.10", "1.7.10", "Release", "https://launcher.mojang.com/v1/objects/952438ac4e01b4d115c5fc38f891710c4941df29/server.jar", true);
        add("1.7.9", "1.7.9", "Release", "https://launcher.mojang.com/v1/objects/4cec86a928ec171fdc0c6b40de2de102f21601b5/server.jar", false);
        add("1.7.8", "1.7.8", "Release", "https://launcher.mojang.com/v1/objects/c69ebfb84c2577661770371c4accdd5f87b8b21d/server.jar", false);
        add("1.7.7", "1.7.7", "Release", "https://launcher.mojang.com/v1/objects/a6ffc1624da980986c6cc12a1ddc79ab1b025c62/server.jar", false);
        add("1.7.6", "1.7.6", "Release", "https://launcher.mojang.com/v1/objects/41ea7757d4d7f74b95fc1ac20f919a8e521e910c/server.jar", false);
        add("1.7.5", "1.7.5", "Release", "https://launcher.mojang.com/v1/objects/e1d557b2e31ea881404e41b05ec15c810415e060/server.jar", false);
        add("1.7.4", "1.7.4", "Release", "https://launcher.mojang.com/v1/objects/61220311cef80aecc4cd8afecd5f18ca6b9461ff/server.jar", false);
        add("1.7.3", "1.7.3", "Release", "https://launcher.mojang.com/v1/objects/707857a7bc7bf54fe60d557cca71004c34aa07bb/server.jar", false);
        add("1.7.2", "1.7.2", "Release", "https://launcher.mojang.com/v1/objects/3716cac82982e7c2eb09f83028b555e9ea606002/server.jar", false);
        add("1.6.4", "1.6.4", "Release", "https://launcher.mojang.com/v1/objects/050f93c1f3fe9e2052398f7bd6aca10c63d64a87/server.jar", false);
        add("1.6.2", "1.6.2", "Release", "https://launcher.mojang.com/v1/objects/01b6ea555c6978e6713e2a2dfd7fe19b1449ca54/server.jar", false);
        add("1.6.1", "1.6.1", "Release", "https://launcher.mojang.com/v1/objects/0252918a5f9d47e3c6eb1dfec02134d1374a89b4/server.jar", false);
        add("1.5.2", "1.5.2", "Release", "https://launcher.mojang.com/v1/objects/f9ae3f651319151ce99a0bfad6b34fa16eb6775f/server.jar", false);
        add("1.5.1", "1.5.1", "Release", "https://launcher.mojang.com/v1/objects/d07c71ee2767dabb79fb32dad8162e1b854d5324/server.jar", false);
        add("1.4.7", "1.4.7", "Release", "https://launcher.mojang.com/v1/objects/2f0ec8efddd2f2c674c77be9ddb370b727dec676/server.jar", false);
        add("1.4.6", "1.4.6", "Release", "https://launcher.mojang.com/v1/objects/a0aeb5709af5f2c3058c1cf0dc6b110a7a61278c/server.jar", false);
        add("1.4.5", "1.4.5", "Release", "https://launcher.mojang.com/v1/objects/c12fd88a8233d2c517dbc8196ba2ae855f4d36ea/server.jar", false);
        add("1.4.4", "1.4.4", "Release", "https://launcher.mojang.com/v1/objects/4215dcadb706508bf9d6d64209a0080b9cee9e71/server.jar", false);
        add("1.4.2", "1.4.2", "Release", "https://launcher.mojang.com/v1/objects/5be700523a729bb78ef99206fb480a63dcd09825/server.jar", false);
        add("1.3.2", "1.3.2", "Release", "https://launcher.mojang.com/v1/objects/3de2ae6c488135596e073a9589842800c9f53bfe/server.jar", false);
        add("1.3.1", "1.3.1", "Release", "https://launcher.mojang.com/v1/objects/82563ce498bfc1fc8a2cb5bf236f7da86a390646/server.jar", false);
        add("1.2.5", "1.2.5", "Release", "https://launcher.mojang.com/v1/objects/d8321edc9470e56b8ad5c67bbd16beba25843336/server.jar", false);
        add("1.2.4", "1.2.4", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.2/1.2.4.jar", false);
        add("1.2.3", "1.2.3", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.2/1.2.3.jar", false);
        add("1.2.2", "1.2.2", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.2/1.2.2.jar", false);
        add("1.2.1", "1.2.1", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.2/1.2.1.jar", false);
        add("1.1", "1.1", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.1/1.1.jar", false);
        add("1.0.0", "1.0.0", "Release", "https://vault.omniarchive.uk/archive/java/server-release/1.0.0/1.0.0.jar", false);

        // Old historical servers (Beta, Alpha, Classic)
        add("b1.8.1", "Beta 1.8.1", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.8/b1.8.1.jar", false);
        add("b1.7.3", "Beta 1.7.3", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.7/b1.7.3.jar", false);
        add("b1.6.6", "Beta 1.6.6", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.6/b1.6.6.jar", false);
        add("b1.5_02", "Beta 1.5_02", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.5/b1.5_02.jar", false);
        add("b1.4_01", "Beta 1.4_01", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.4/b1.4_01.jar", false);
        add("b1.2_01", "Beta 1.2_01", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.2/b1.2_01.jar", false);
        add("b1.1_02", "Beta 1.1_02", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.1/b1.1_02.jar", false);
        add("b1.0", "Beta 1.0", "Beta", "https://vault.omniarchive.uk/archive/java/server-beta/b1.0/b1.0.jar", false);
        add("a0.2.8", "Alpha 0.2.8", "Alpha", "https://vault.omniarchive.uk/archive/java/server-alpha/a0.2.8.jar", false);
        add("a0.2.6_02", "Alpha 0.2.6_02", "Alpha", "https://vault.omniarchive.uk/archive/java/server-alpha/a0.2.6_02.jar", false);
        add("a0.2.1", "Alpha 0.2.1", "Alpha", "https://vault.omniarchive.uk/archive/java/server-alpha/a0.2.1.jar", false);
        add("a0.1.4", "Alpha 0.1.4", "Alpha", "https://vault.omniarchive.uk/archive/java/server-alpha/a0.1.4.jar", false);
        add("a0.1.0", "Alpha 0.1.0", "Alpha", "https://vault.omniarchive.uk/archive/java/server-alpha/a0.1.0.jar", false);
        add("c1.10", "Classic 1.10", "Classic", "https://vault.omniarchive.uk/archive/java/server-classic/c1.10.jar", false);
        add("c1.4.1", "Classic 1.4.1", "Classic", "https://vault.omniarchive.uk/archive/java/server-classic/c1.4.1.zip", false);
        add("c1.2", "Classic 1.2", "Classic", "https://vault.omniarchive.uk/archive/java/server-classic/c1.2.zip", false);

        // April Fools
        add("2.0-red", "Minecraft 2.0 (Red)", "April Fools", "https://vault.omniarchive.uk/archive/java/server-april-fools/2.0-red.jar", false);
        add("2.0-blue", "Minecraft 2.0 (Blue)", "April Fools", "https://vault.omniarchive.uk/archive/java/server-april-fools/2.0-blue.jar", false);
        add("2.0-purple", "Minecraft 2.0 (Purple)", "April Fools", "https://vault.omniarchive.uk/archive/java/server-april-fools/2.0-purple.jar", false);
        add("2.0-preview", "Minecraft 2.0 (Preview)", "April Fools", "https://vault.omniarchive.uk/archive/java/server-april-fools/2.0-preview.jar", false);
        add("15w14a", "15w14a (Love and Hugs)", "April Fools", "https://vault.omniarchive.uk/archive/java/server-april-fools/15w14a.jar", true);
    }

    private static void add(String id, String displayName, String category, String url, boolean eula) {
        ENTRIES.add(new ServerEntry(id, displayName, category, url, eula));
    }

    public static List<ServerEntry> getAllEntries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    public static List<ServerEntry> getFilteredEntries(boolean showOldVersions) {
        List<ServerEntry> res = new ArrayList<>();
        for (ServerEntry e : ENTRIES) {
            if ("Release".equalsIgnoreCase(e.category) || showOldVersions) {
                res.add(e);
            }
        }
        return res;
    }

    public static ServerEntry findById(String id) {
        for (ServerEntry e : ENTRIES) {
            if (e.id.equalsIgnoreCase(id) || e.displayName.equalsIgnoreCase(id)) {
                return e;
            }
        }
        return null;
    }
}
