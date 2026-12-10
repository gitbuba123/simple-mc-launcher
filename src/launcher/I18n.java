package launcher;

import java.util.*;

public class I18n {

    private static volatile String currentLang = detectDefaultLang();

    private static final Map<String, String> RU = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();

    static {
        // Tabs
        p("tab.play", "Играть", "Play");
        p("tab.online", "Онлайн", "Online");
        p("tab.mods", "Моды", "Mods");
        p("tab.packs", "Текстурпаки", "Resource Packs");
        p("tab.settings", "Настройки", "Settings");

        // Play tab
        p("play.account", "Аккаунт:", "Account:");
        p("play.version", "Версия игры:", "Game Version:");
        p("play.modules", "Модули:", "Modules:");
        p("play.refresh", "Обновить", "Refresh");
        p("play.logout", "Выйти", "Log out");
        p("play.skins_ely", "Скины Ely.by", "Ely.by Skins");
        p("play.force_update", "Переустановить файлы (Force Update)", "Reinstall files (Force Update)");
        p("play.quick_mod", "+ Добавить мод", "+ Add Mod");
        p("play.quick_pack", "+ Текстурпак", "+ Resource Pack");
        p("play.quick_shader", "+ Шейдер", "+ Shader");
        p("play.launch", "Играть", "Play");
        p("play.server", "Сервер", "Server");
        p("play.folder", "Папка игры", "Game Folder");
        p("play.loading_versions", "Загрузка списка версий...", "Loading versions...");
        p("play.updating_versions", "Обновление списка версий...", "Updating version list...");
        p("play.ready", "Готов к запуску", "Ready to play");
        p("play.versions_short", "верс.", "vers.");
        p("play.preparing", "Запуск подготовки...", "Preparing launch...");
        p("play.launched", "Игра запущена!", "Game launched!");
        p("play.closed", "Игра закрыта. Готов к запуску.", "Game closed. Ready to play.");
        p("play.err_launch", "Ошибка запуска", "Launch error");
        p("play.err_crashed", "Игра завершилась с ошибкой (код %d)", "Game crashed (exit code %d)");
        p("play.skin_tooltip", "Скин Ely.by (нажмите, чтобы открыть ely.by/skins)", "Ely.by skin (click to open ely.by/skins)");
        p("play.nick_tooltip", "Ник для офлайн-игры (до 16 символов, без пробелов)", "Offline username (max 16 chars, no spaces)");
        p("play.server_tooltip", "Открыть лаунчер серверов Minecraft", "Open Minecraft Server Launcher");
        p("play.forge_on", "Включить Forge для %s", "Enable Forge for %s");
        p("play.forge_off", "Forge недоступен для %s", "Forge is unavailable for %s");
        p("play.of_on", "Включить OptiFine для %s", "Enable OptiFine for %s");
        p("play.of_off", "OptiFine недоступен для %s", "OptiFine is unavailable for %s");
        p("play.of_need_forge", "Сначала включите Forge", "Enable Forge first");
        p("play.skins_auto", "Включено автоматически для аккаунта Ely.by", "Enabled automatically for Ely.by account");
        p("play.skins_tip", "Загружать скины с ely.by по нику для версий 1.7.2 - 1.12.2", "Load Ely.by skins by username for 1.7.2 - 1.12.2");
        p("play.summary_mods", "Моды", "Mods");
        p("play.summary_packs", "Паки", "Packs");
        p("play.select_version", "Пожалуйста, выберите версию Minecraft!", "Please select a Minecraft version!");
        p("play.nick_too_long_title", "Слишком длинный ник", "Username too long");
        p("play.nick_too_long_msg",
                "Ник слишком длинный (%d символов)!\nMinecraft поддерживает максимум 16 символов (иначе выкидывает при игре по сети).\nСократите ник до 16 символов.",
                "Username is too long (%d characters)!\nMinecraft allows at most 16 characters (longer names fail in multiplayer).\nPlease shorten it to 16 characters.");

        // Crash dialog
        p("crash.title", "Игра вылетела", "Game Crashed");
        p("crash.heading", "Minecraft завершился с ошибкой (код %d)", "Minecraft exited with error (code %d)");
        p("crash.prompt", "Открыть файл логов (%s), чтобы посмотреть причину вылета?", "Open log file (%s) to inspect the crash cause?");
        p("crash.open_log", "Открыть лог", "Open Log");
        p("crash.open_folder", "Папка логов", "Logs Folder");
        p("crash.upload", "Загрузить на mclo.gs", "Upload to mclo.gs");
        p("crash.uploading", "Загрузка...", "Uploading...");
        p("crash.uploaded_title", "Лог загружен (mclo.gs)", "Log Uploaded (mclo.gs)");
        p("crash.uploaded_msg",
                "Ссылка скопирована в буфер обмена:\n%s\n\nОткрыть в браузере?",
                "Link copied to clipboard:\n%s\n\nOpen in browser?");
        p("crash.close", "Закрыть", "Close");

        // Ely.by login dialog
        p("ely.title", "Вход в Ely.by", "Ely.by Sign In");
        p("ely.heading", "Вход в аккаунт Ely.by", "Sign in to Ely.by Account");
        p("ely.subtitle", "Скины и плащи будут видны вам и друзьям (1.7.2 - 1.12.2)", "Skins and capes will be visible to you and friends (1.7.2 - 1.12.2)");
        p("ely.login_lbl", "Ник / Email:", "Username / Email:");
        p("ely.pass_lbl", "Пароль:", "Password:");
        p("ely.totp_lbl", "Код 2FA:", "2FA Code:");
        p("ely.totp_hint", "Код 2FA нужен только если включена двухфакторная защита.", "2FA code is only required if two-factor auth is enabled.");
        p("ely.reg_btn", "Регистрация / Скины", "Register / Skins");
        p("ely.signin_btn", "Войти", "Sign In");
        p("ely.cancel_btn", "Отмена", "Cancel");
        p("ely.working", "Авторизация на Ely.by...", "Signing in to Ely.by...");

        // Settings tab
        p("set.sec_perf", "Производительность и слабый ПК:", "Performance & Low-End PC:");
        p("set.preset", "Профиль запуска:", "Launch Profile:");
        p("set.ram", "Память (RAM):", "Memory (RAM):");
        p("set.ram_auto", "Авто (рекомендуется)", "Auto (recommended)");
        p("set.jvm", "Доп. JVM флаги:", "Extra JVM Flags:");
        p("set.jvm_tip", "Необязательно: дополнительные аргументы JVM через пробел", "Optional: extra space-separated JVM arguments");
        p("set.auto_btn", "Автоподбор под ПК", "Auto-Detect PC");
        p("set.opt_gfx_btn", "Оптимизировать графику", "Optimize Graphics");
        p("set.sec_ver", "Список версий и интерфейс:", "Versions & Interface:");
        p("set.lang", "Язык / Language:", "Language / Язык:");
        p("set.show_old", "Показывать старые версии (Beta, Alpha, Infdev, Indev, Classic, Pre-Classic)",
                "Show historical versions (Beta, Alpha, Infdev, Indev, Classic, Pre-Classic)");
        p("set.show_april", "Показывать первоапрельские версии (Minecraft 2.0, 15w14a)",
                "Show April Fools versions (Minecraft 2.0, 15w14a)");
        p("set.show_logo", "Показывать каменный логотип MINECRAFT сверху",
                "Show stone MINECRAFT logo at top");
        p("set.minimize", "Сворачивать лаунчер при запуске игры и открывать после закрытия",
                "Minimize launcher on game start and restore on exit");
        p("set.sec_paths", "Папки и Java:", "Folders & Java:");
        p("set.game_dir", "Папка игры:", "Game Folder:");
        p("set.java_path", "Путь к Java:", "Java Path:");
        p("set.browse", "Обзор", "Browse");
        p("set.save", "Сохранить настройки", "Save Settings");
        p("set.reset", "Сбросить пути", "Reset Defaults");
        p("set.saved", "Настройки сохранены", "Settings saved");
        p("set.auto_applied", "Подобраны оптимальные параметры под ваш ПК", "Optimal settings selected for this PC");
        p("set.loaded_vers", "Загружено версий: %d", "Versions loaded: %d");
        p("set.updating_list", "Список версий обновляется...", "Updating version list...");
        p("set.buy_notice", "Для игры необходимо купить лицензионный Minecraft (minecraft.net).",
                "You need to buy a legitimate copy of Minecraft (minecraft.net) to play.");
        p("set.opt_confirm_title", "Оптимизация графики", "Optimize Graphics");
        p("set.opt_confirm_msg",
                "Оптимизировать настройки графики игры для слабого ПК?\n\nБудут снижены: дальность прорисовки (4 чанка), быстрая графика,\nотключены облака, мягкое освещение, тени сущностей и включен VBO.\nУправление, язык и громкость звука останутся без изменений.",
                "Optimize Minecraft graphics settings for a low-end PC?\n\nThis sets render distance to 4 chunks, Fast graphics, disables clouds,\nsmooth lighting & entity shadows, and enables VBO.\nKeybinds, language and audio settings are preserved.");
        p("set.done", "Готово", "Done");
        p("set.err", "Ошибка", "Error");

        // Performance profiles
        p("perf.auto", "Автоподбор под этот ПК", "Auto-detect for this PC");
        p("perf.potato", "Очень слабый ПК (минимум ОЗУ и CPU)", "Very Low-End PC (min RAM & CPU)");
        p("perf.low", "Слабый ПК (баланс FPS / ОЗУ)", "Low-End PC (FPS / RAM balance)");
        p("perf.standard", "Стандартный (G1GC, плавный FPS)", "Standard (G1GC, smooth FPS)");
        p("perf.custom", "Ручной (только свои флаги)", "Custom (manual flags only)");
        p("perf.short.auto", "Авто", "Auto");
        p("perf.short.potato", "Очень слабый ПК", "Very Low-End");
        p("perf.short.low", "Слабый ПК", "Low-End");
        p("perf.short.standard", "Стандартный", "Standard");
        p("perf.short.custom", "Ручной", "Custom");

        // Mods & Packs panel
        p("content.mods_title", "Установленные моды", "Installed Mods");
        p("content.packs_title", "Текстурпаки и шейдеры", "Resource Packs & Shaders");
        p("content.folder_lbl", "Папка: ", "Folder: ");
        p("content.mods_hint",
                "Перетащите .jar / .zip моды прямо в это окно или нажмите «+ Добавить мод». Двойной клик - вкл/выкл.",
                "Drag & drop .jar / .zip mods here or click '+ Add Mod'. Double-click toggles on/off.");
        p("content.packs_hint",
                "Перетащите .zip текстурпаки или шейдеры прямо в это окно или нажмите «+ Добавить пак».",
                "Drag & drop .zip packs or shaders here or click '+ Add Pack'.");
        p("content.add_mod", "+ Добавить мод", "+ Add Mod");
        p("content.add_pack", "+ Добавить пак", "+ Add Pack");
        p("content.add_shader", "+ Добавить шейдер", "+ Add Shader");
        p("content.toggle", "Вкл / Выкл", "Enable / Disable");
        p("content.delete", "Удалить", "Delete");
        p("content.open_folder", "Открыть папку", "Open Folder");
        p("content.refresh", "Обновить", "Refresh");
        p("content.on", "[ВКЛ]", "[ON]");
        p("content.off", "[ВЫКЛ]", "[OFF]");
        p("content.auto", "[АВТО]", "[AUTO]");
        p("content.dir_size", "Папка", "Folder");
        p("content.del_confirm", "Удалить выбранные файлы (%d шт.)?", "Delete selected files (%d)?");
        p("content.del_title", "Подтверждение удаления", "Confirm Delete");
        p("content.added", "Добавлено файлов: %d", "Files added: %d");
        p("content.rp_new", "resourcepacks (1.6 - 1.12.2)", "resourcepacks (1.6 - 1.12.2)");
        p("content.rp_old", "texturepacks (до 1.5.2)", "texturepacks (up to 1.5.2)");
        p("content.rp_shaders", "shaderpacks (Шейдеры OptiFine)", "shaderpacks (OptiFine Shaders)");

        // Online LAN panel
        p("lan.title", "Игра по сети (LAN) без Radmin, Hamachi и VPS", "Online LAN Multiplayer (No Radmin / Hamachi / VPS)");
        p("lan.hint",
                "1) Откройте мир «Для сети» в игре (или сервер)  ->  2) Нажмите «Открыть доступ»  ->  3) Скиньте адрес другу.",
                "1) Open your world to LAN (or start a server)  ->  2) Click 'Open Access'  ->  3) Share the address with friends.");
        p("lan.mode", "Способ:", "Method:");
        p("lan.port", "Локальный порт:", "Local Port:");
        p("lan.detect", "Найти LAN", "Find LAN");
        p("lan.bore_srv", "Сервер Bore:", "Bore Server:");
        p("lan.bore_pass", "Пароль:", "Secret:");
        p("lan.addr_title", "Адрес для друзей (вводить в «Сетевая игра -> Прямое подключение»):",
                "Address for friends (enter in Multiplayer -> Direct Connect):");
        p("lan.addr_idle", "Нажмите «Открыть доступ», чтобы получить адрес...",
                "Click 'Open Access' to get a shareable address...");
        p("lan.copy", "Скопировать", "Copy");
        p("lan.copied", "Скопировано!", "Copied!");
        p("lan.open_btn", "Открыть доступ (LAN)", "Open Access (LAN)");
        p("lan.close_btn", "Закрыть доступ", "Close Access");
        p("lan.idle", "Не запущено", "Stopped");
        p("lan.ready_log",
                "Готово. Бесплатный туннель Pinggy работает сразу без регистрации и пробивает серый IP (сессия 60 мин, перезапуск в 1 клик).\n",
                "Ready. Free Pinggy tunnel works out of the box behind CGNAT with no signup (~60 min sessions, 1-click reconnect).\n");
        p("lan.mode_pinggy", "Бесплатный туннель (Pinggy, без VPS)", "Free Tunnel (Pinggy, no VPS)");
        p("lan.mode_upnp", "Прямой UPnP через роутер (белый IP)", "Direct Router UPnP (Public IP)");
        p("lan.mode_bore", "Свой сервер Bore (если есть VPS)", "Custom Bore Server (own VPS)");

        // Server Launcher
        p("srv.header", "СЕРВЕР", "SERVER");
        p("srv.version", "Версия:", "Version:");
        p("srv.old_check", "Старые версии", "Old versions");
        p("srv.ram", "Память (RAM):", "Memory (RAM):");
        p("srv.port", "Порт:", "Port:");
        p("srv.auth", "Режим входа:", "Auth Mode:");
        p("srv.auth_off", "Офлайн / Ely.by (online-mode=false)", "Offline / Ely.by (online-mode=false)");
        p("srv.auth_on", "Лицензия Mojang (online-mode=true)", "Official Mojang (online-mode=true)");
        p("srv.players", "Игроков:", "Max Players:");
        p("srv.start", "Запустить", "Start");
        p("srv.stop", "Остановить", "Stop");
        p("srv.kill", "Убить", "Force Kill");
        p("srv.folder", "Папка", "Folder");
        p("srv.props", "Свойства", "Properties");
        p("srv.copy_mods", "Моды клиента", "Client Mods");
        p("srv.copy_mods_tip", "Скопировать моды из текущей сборки клиента в папку mods сервера (без OptiFine)",
                "Copy enabled mods from active client profile into server mods/ (skipping OptiFine)");
        p("srv.online", "В Онлайн", "Share Online");
        p("srv.console", "Консоль сервера:", "Server Console:");
        p("srv.clear", "Очистить", "Clear");
        p("srv.cmds", "Команды:", "Quick:");
        p("srv.send", "Отправить", "Send");
        p("srv.custom_jar", "[Свой JAR] Выбрать свой server.jar...", "[Custom JAR] Select custom server.jar...");
        p("srv.st_stopped", "Остановлен", "Stopped");
        p("srv.st_dl", "Скачивание server.jar...", "Downloading server.jar...");
        p("srv.st_starting", "Запуск сервера...", "Starting server...");
        p("srv.st_running", "Работает на порту %d", "Running on port %d");
        p("srv.st_stopping", "Остановка...", "Stopping...");

        // Auto-updater
        p("upd.available", "Доступно обновление %s", "Update %s available");
        p("upd.btn", "Обновить", "Update");
        p("upd.check_btn", "Обновления", "Check Updates");
        p("upd.checking", "Проверка обновлений...", "Checking for updates...");
        p("upd.up_to_date", "Последняя версия (v%s)", "Up to date (v%s)");
        p("upd.err", "Не удалось проверить обновления", "Could not check for updates");
        p("upd.downloading", "Загрузка обновления %s...", "Downloading update %s...");
        p("upd.confirm_title", "Обновление лаунчера", "Launcher Update");
        p("upd.confirm_msg",
                "Доступна новая версия лаунчера (%s).\nСкачать и установить обновление автоматически?\nЛаунчер перезапустится сам.",
                "A new launcher version (%s) is available.\nDownload and install automatically?\nThe launcher will restart itself.");

        // Modpack Profiles (Instances)
        p("prof.label", "Сборка:", "Profile:");
        p("prof.manage_btn", "Сборки...", "Profiles...");
        p("prof.manage_tip", "Создать, скопировать, экспортировать или импортировать сборку", "Create, duplicate, export or import modpack profiles");
        p("prof.default_name", "По умолчанию (.minecraft)", "Default (.minecraft)");
        p("prof.dlg_title", "Менеджер сборок (профили)", "Profiles / Modpacks Manager");
        p("prof.dlg_hint", "У каждой сборки свои отдельные папки mods, config, saves и текстурпаки.", "Each profile has isolated mods, config, saves, and resource packs.");
        p("prof.create", "+ Создать", "+ New");
        p("prof.duplicate", "Копировать", "Duplicate");
        p("prof.rename", "Переименовать", "Rename");
        p("prof.export", "Экспорт .zip", "Export .zip");
        p("prof.import", "Импорт .zip", "Import .zip");
        p("prof.open_folder", "Папка", "Folder");
        p("prof.delete", "Удалить", "Delete");
        p("prof.select", "Выбрать", "Select");
        p("prof.close", "Закрыть", "Close");
        p("prof.new_prompt", "Название новой сборки:", "New profile name:");
        p("prof.rename_prompt", "Новое название сборки:", "New profile name:");
        p("prof.dup_prompt", "Название копии сборки:", "Duplicate profile name:");
        p("prof.dup_saves_q", "Копировать также миры (папку saves)?", "Also copy worlds (saves folder)?");
        p("prof.exp_saves_q", "Включить миры (папку saves) в архив сборки?", "Include worlds (saves folder) in the exported archive?");
        p("prof.del_confirm", "Удалить сборку «%s» и все её моды/миры безвозвратно?", "Permanently delete profile '%s' and all its mods/saves?");
        p("prof.exp_done", "Сборка сохранена:\n%s\n\nОтправьте этот файл другу - он сможет открыть его через «Импорт .zip».",
                "Profile exported:\n%s\n\nSend this file to your friend - they can load it via 'Import .zip'.");
        p("prof.imp_done", "Сборка «%s» импортирована (%s) и выбрана!", "Profile '%s' imported (%s) and selected!");
        p("prof.mods_cnt", "Модов: %d", "Mods: %d");
        p("prof.cant_del_def", "Профиль по умолчанию нельзя удалить или переименовать.", "The Default profile cannot be deleted or renamed.");

        // Mod Browser (Modrinth / CurseForge)
        p("modb.open_btn", "Найти моды", "Browse Mods");
        p("modb.title", "Поиск и установка модов (Modrinth / CurseForge)", "Mod Browser (Modrinth / CurseForge)");
        p("modb.search_btn", "Найти", "Search");
        p("modb.install_btn", "Установить", "Install");
        p("modb.page_btn", "Открыть сайт", "Open Page");
        p("modb.cf_key_btn", "API ключ CF", "CF API Key");
        p("modb.searching", "Поиск модов...", "Searching mods...");
        p("modb.found", "Показано %d из %d (версия %s)", "Showing %d of %d (version %s)");
        p("modb.load_more", "Ещё +50", "Load +50");
        p("modb.none", "Моды не найдены. Попробуйте другой запрос.", "No mods found. Try another query.");
        p("modb.installing", "Установка %s...", "Installing %s...");
        p("modb.installed", "Установлен: %s", "Installed: %s");
        p("modb.cf_need_key",
                "Для прямого поиска CurseForge нужен бесплатный API-ключ (console.curseforge.com).\nНажмите «API ключ CF», чтобы вставить ключ, или используйте Modrinth (работает без ключа).",
                "Direct CurseForge search requires a free API key (console.curseforge.com).\nClick 'CF API Key' to enter your key, or use Modrinth (no key needed).");
        p("modb.cf_key_prompt",
                "Введите ваш CurseForge API-ключ (получить бесплатно: https://console.curseforge.com/):\nОставьте пустым, чтобы очистить.",
                "Enter your CurseForge API key (free at https://console.curseforge.com/):\nLeave blank to clear.");
    }

    private static void p(String key, String ru, String en) {
        RU.put(key, ru);
        EN.put(key, en);
    }

    public static String detectDefaultLang() {
        String lang = Locale.getDefault().getLanguage().toLowerCase(Locale.ROOT);
        if (lang.equals("ru") || lang.equals("uk") || lang.equals("be") || lang.equals("kk")) {
            return "ru";
        }
        return "en";
    }

    public static void setLanguage(String lang) {
        currentLang = "en".equalsIgnoreCase(lang) ? "en" : "ru";
    }

    public static String getLanguage() {
        return currentLang;
    }

    public static boolean isEn() {
        return "en".equals(currentLang);
    }

    public static String t(String key) {
        Map<String, String> map = isEn() ? EN : RU;
        String v = map.get(key);
        if (v != null) return v;
        String fallback = EN.get(key);
        return fallback != null ? fallback : key;
    }

    public static String tf(String key, Object... args) {
        return String.format(t(key), args);
    }
}
