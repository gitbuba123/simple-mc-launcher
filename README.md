# Simple Minecraft Launcher (`simple-mc-launcher`)

[![Build & Package](https://github.com/gitbuba123/simple-mc-launcher/actions/workflows/build.yml/badge.svg)](https://github.com/gitbuba123/simple-mc-launcher/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/gitbuba123/simple-mc-launcher)](https://github.com/gitbuba123/simple-mc-launcher/releases)

**[English](#english) | [Русский](#русский)**

> **AI-Assisted Project / Проект создан с помощью ИИ:** Author: **bubasik**. Built with AI assistance. Licensed under **MIT**.
>
> **Disclaimer / Дисклеймер:** You need to own a legitimate copy of Minecraft: Java Edition ([minecraft.net](https://www.minecraft.net/)) to play. NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. / Для игры необходимо владеть лицензионной копией Minecraft: Java Edition ([minecraft.net](https://www.minecraft.net/)). НЕ ОФИЦИАЛЬНЫЙ ПРОДУКТ MINECRAFT. НЕ ОДОБРЕНО И НЕ СВЯЗАНО С MOJANG ИЛИ MICROSOFT.

---

<a id="english"></a>
## English

Lightweight classic Minecraft launcher + built-in Server Launcher written in pure Java (Swing, Java 8 compatible), supporting versions from **Pre-Classic** up to **1.12.2**.

### Screenshots

| Launcher (English) | Launcher (Russian) |
|---|---|
| ![Launcher EN](docs/preview_launcher_en.png) | ![Launcher RU](docs/preview_launcher.png) |

| Online LAN (No VPS / Radmin / Hamachi) | Built-in Server Launcher |
|---|---|
| ![Online LAN](docs/preview_online.png) | ![Server Launcher](docs/preview_server.png) |

### Key Features

- **English & Russian UI** - automatic OS locale detection + instant live switching in **Settings -> Language / Язык**.
- **Isolated Modpack Profiles (Instances)** - create separate profiles with isolated `mods/`, `config/`, `saves/`, `resourcepacks/`, and `shaderpacks/` without duplicating game files, plus **Export / Import `.zip`** to share modpacks with friends in 1 click.
- **Built-in Mod Browser (Modrinth & CurseForge)** - search and install mods filtered for your Minecraft version & Forge directly inside the **Mods** tab (50 mods per page + pagination + automatic required dependency installation).
- **All Minecraft versions up to 1.12.2** - clean list of 52 releases (`1.0` - `1.12.2`) by default; Beta, Alpha, Infdev, Indev, Classic, Pre-Classic, and April Fools (`Minecraft 2.0`, `15w14a`) available via Settings toggles.
- **Built-in Forge & OptiFine** - silent pure-Java Forge installation for 29 versions (`1.1` - `1.12.2`) and OptiFine support for 15 versions (`1.7.2` - `1.12.2`) with version-isolated mod loading.
- **Mods, Resource Packs & Shaders Manager** - Drag & Drop `.jar`/`.zip` files, one-click enable/disable (`.disabled`), automatic routing between `resourcepacks/`, `texturepacks/`, and `shaderpacks/` (OptiFine).
- **Online LAN Multiplayer without Radmin, Hamachi, or VPS** - built-in **Online** tab with free Pinggy TCP tunnel (using Windows built-in OpenSSH), direct router UPnP port forwarding, custom Bore VPS client, automatic Minecraft LAN port detection, and a built-in LAN offline-mode patch (`1.3` - `1.12.2`) so friends never get kicked with `Invalid token` on LAN.
- **Ely.by Accounts & Skins** - full Ely.by sign-in (with 2FA support), `authlib-injector` integration, and live pixel avatar preview.
- **Low-End PC Auto-Tuning** - automatic RAM and JVM GC preset selection (`Auto`, `Very Low-End`, `Low-End`, `Standard`, `Custom`) plus one-click `options.txt` / `optionsof.txt` graphics optimizer.
- **Built-in Server Launcher (Vanilla + Forge)** - launch vanilla or **Forge** Minecraft servers (`1.0.0` - `1.12.2` + historical versions) directly from the **Server** button, copy mods from your active client profile in 1 click, edit `server.properties`, and share online.
- **Quality of Life** - 1-click GitHub auto-updater, 1-click crash log upload to **mclo.gs**, auto-minimize on game start and restore on exit, and automatic 64-bit Java 8 runtime setup.

### Legal & Purchase Notice

You must own a legitimate copy of **Minecraft: Java Edition** from [minecraft.net](https://www.minecraft.net/) in order to play Minecraft. This launcher is an independent open-source utility and does not distribute Minecraft game files.

### Quick Start (Windows - No Java Required!)

1. Download **`MinecraftLauncher.zip`** from the [Releases](https://github.com/gitbuba123/simple-mc-launcher/releases) page and extract it to any folder.
2. Run **`Запуск_Лаунчера.bat`** (or **`run.bat`**). If Java is not installed on your PC, the script will automatically download portable **Adoptium Temurin Java 8** on first run!
3. Optional: run **`Создать_Ярлык.bat`** to create a desktop/folder shortcut with the grass block icon.

### Build from Source

Requires **JDK 8 or newer** (`javac` and `jar`). Compiled with `--release 8` so the resulting JARs run on Java 8+:

```bat
git clone https://github.com/gitbuba123/simple-mc-launcher.git
cd simple-mc-launcher
build_all.bat
```

Output: `MinecraftLauncher.jar` and `MinecraftServerLauncher.jar`.

---

<a id="русский"></a>
## Русский

Легкий классический лаунчер Minecraft со встроенным лаунчером серверов на чистой Java (Swing, совместимость с Java 8) с поддержкой версий от **Pre-Classic** до **1.12.2**.

### Основные возможности

- **Русский и английский интерфейс** - автоопределение языка системы и мгновенное переключение в **Настройки -> Язык / Language**.
- **Изолированные профили сборок (Instances)** - отдельные папки `mods/`, `config/`, `saves/`, `resourcepacks/` и `shaderpacks/` для каждой сборки без дублирования файлов игры, плюс **Экспорт / Импорт `.zip`** для обмена сборками с друзьями в 1 клик.
- **Встроенный поиск и установка модов (Modrinth и CurseForge)** - кнопка **«Найти моды»** во вкладке Моды с автофильтром под вашу версию и Forge (по 50 модов на страницу + автоустановка обязательных зависимостей).
- **Все версии до 1.12.2** - по умолчанию 52 чистых релиза (`1.0` - `1.12.2`); старые версии (Beta, Alpha, Infdev, Indev, Classic, Pre-Classic) и первоапрельские (`Minecraft 2.0`, `15w14a`) включаются галочками в настройках.
- **Forge и OptiFine в 1 клик** - автоматическая тихая установка Forge (29 версий, `1.1` - `1.12.2`) и OptiFine (15 версий, `1.7.2` - `1.12.2`) с изоляцией по папкам версий.
- **Менеджер модов, текстурпаков и шейдеров** - перетаскивание файлов (Drag & Drop), включение/выключение двойным кликом (`.disabled`), поддержка `resourcepacks/`, `texturepacks/` и `shaderpacks/` (OptiFine).
- **Игра по сети (LAN) без Radmin, Hamachi и VPS** - вкладка **Онлайн**: бесплатный TCP-туннель Pinggy (через встроенный OpenSSH Windows), прямой UPnP через роутер, клиент для своего Bore-сервера, автопоиск LAN-порта и встроенный LAN-патч (`1.3` - `1.12.2`), чтобы друзей не кикало с ошибкой токена при игре по LAN.
- **Аккаунты и скины Ely.by** - вход в аккаунт Ely.by (с поддержкой 2FA), интеграция `authlib-injector` и отображение головы скина.
- **Автоподбор параметров для слабых ПК** - автоматический выбор ОЗУ и JVM-флагов (`Авто`, `Очень слабый ПК`, `Слабый ПК`, `Стандартный`, `Ручной`) + оптимизация `options.txt` / `optionsof.txt` в 1 клик.
- **Встроенный лаунчер серверов (Vanilla + Forge)** - кнопка **Сервер** запускает ванильные и **Forge-серверы** (`1.0.0` - `1.12.2` + старые версии), копирует моды из активной сборки клиента в 1 клик, редактирует `server.properties` и открывает сервер **В Онлайн**.
- **Удобство** - авто-обновление лаунчера с GitHub в 1 клик, загрузка краш-лога на **mclo.gs** в 1 клик, сворачивание при запуске игры и возврат после закрытия, автоматическая загрузка 64-битной Java 8.

### Важное примечание о покупке игры

Для игры необходимо купить лицензионный **Minecraft: Java Edition** на официальном сайте [minecraft.net](https://www.minecraft.net/). Данный лаунчер является независимой утилитой с открытым исходным кодом и не содержит файлов самой игры.

### Быстрый запуск (Windows - Java не требуется!)

1. Скачайте **`MinecraftLauncher.zip`** со страницы [Releases](https://github.com/gitbuba123/simple-mc-launcher/releases) и распакуйте в любую папку.
2. Запустите **`Запуск_Лаунчера.bat`** (или **`run.bat`**). Если на ПК вообще нет Java, скрипт сам автоматически скачает портативную **Java 8 (Adoptium Temurin)** при первом запуске!
3. По желанию запустите **`Создать_Ярлык.bat`** для создания ярлыка с иконкой травяного блока.

### Сборка из исходников

Требуется **JDK 8 или новее** (`javac` и `jar`). Компиляция идет с флагом `--release 8`:

```bat
git clone https://github.com/gitbuba123/simple-mc-launcher.git
cd simple-mc-launcher
build_all.bat
```

Соберутся `MinecraftLauncher.jar` и `MinecraftServerLauncher.jar`.

---

## Author & License / Автор и лицензия

- **Author / Автор:** `bubasik` (with AI assistance / создано с помощью ИИ)
- **License / Лицензия:** [MIT License](LICENSE)
