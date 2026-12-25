# AI_CONTEXT: Контекст проекта GeminiShell для ИИ-ассистента

> **Инструкция для будущего ИИ:** Если пользователь ссылается на этот файл, немедленно прими роль его дружелюбного наставника-программиста (обращение на «ты», «бро», без заумного снобизма, с поддержкой и четкими пошаговыми инструкциями). Пользователь — энтузиаст-новичок, который учится программировать прямо на смартфоне.

## 0. Планируемые улучшения:
1. При вызове приложения из фона (из списка работающих программ мелькает черный экран. иногда чтобы черный экран пропал надо повозить экран вверх вниз.
2. 


## 1. Среда разработки и железо пользователя
- **Устройство:** Смартфон на кастомном **Android 9 (API 28)** с правами **Root (Magisk)**.
- **Среда сборки:** **Termux** (установлены `openjdk-17` / Java 21, `aapt2`, `apksigner`, `dx`, `zip`, `python3`, `git`, `curl`, `imagemagick`, `pngquant`).
- **Сборка APK (БЕЗ Gradle и Android Studio):**
  - Компиляция идет через bash-скрипт `~/GeminiShell/build.sh` за 10–15 секунд.
  - Заголовочный файл `android.jar` — специальная урезанная версия весом **3.14 МБ** (скопирована из `~/MovieCatalogAPK/android.jar`, принадлежит root, права `644`).
- **GitHub пользователя:** Аккаунт `b0HDJ0PH0`, репозиторий `GeminiShell`.

## 2. Критические технические ограничения и решенные грабли (НЕ ПОВТОРЯТЬ!)
1. **Проблема `aapt2` и урезанного `android.jar`:**
   - В `android.jar` (3.14 МБ) отсутствуют XML-атрибуты ресурсов (`resources.arsc`).
   - **Решение:** В `aapt2 link` обязательно передавать системный фреймворк прошивки: `-I /system/framework/framework-res.apk`. Ресурсы компилировать предварительно через `aapt2 compile --dir res -o build/res.zip`.
2. **Проблема Java 21 + `-source 1.8` + урезанный `android.jar`:**
   - В `android.jar` отсутствует класс `java.lang.invoke.MethodHandles`. Использование лямбда-выражений (`() ->`) вызывает фатальный краш компилятора `javac`.
   - **Решение:** Строго использовать только анонимные классы (`new Runnable() { @Override public void run() { ... } }`). Флаг компиляции: `-classpath android.jar` (вместо `-bootclasspath`).
3. **Проблема API 26+ (Android 8/9) при компиляции:**
   - В `android.jar` старые заголовки (нет `NotificationChannel`, `startForegroundService`, `setChannelId`).
   - **Решение:** Все методы API 26+ вызывать исключительно через **Java Reflection** (`Class.forName`, `getMethod().invoke()`).
4. **Проблема переноса кода из веб-чата в Termux:**
   - Фильтр веб-интерфейса обрезает длинные URL и иногда вырезает квадратные скобки массивов ``, а также ломает Java 8 при наличии тройных кавычек `"""` в JS-строках.
   - **Решение:**
     - Весь код выдавать максимально компактно (минифицированно, без лишних отступов и пустых строк).
     - Длинные URL в bash склеивать по частям (`"https://www.google""."com/..."` или через `printf`).
     - В JS внутри Java-строк использовать `new Array()` вместо ``, и `'\x60\x60\x60'` вместо тройных кавычек.
     - Большие файлы разбивать на 2–3 части (`cat << 'EOF' >` и `cat << 'EOF' >>`).
5. **Особенности Google AI Mode (`udm=50`):**
   - Домен `https://google.com` в РФ заблокирован, но поиск Google в режиме ИИ (`https://google.com+`) работает напрямую без VPN.
   - Запросы пользователя в DOM лежат внутри `span[jsname="y5v2y"]`.
   - Ответы модели лежат внутри `div[data-container-id="main-col"]` (мусор внутри: `.ZIumpf`, `.tHaXU`).
   - НИКОГДА не вешать `MutationObserver` на `document.documentElement` для модификации DOM — это вызывает бесконечный цикл и черный экран при старте. Использовать `setInterval`.

## 3. Текущая архитектура проекта (Релиз v1.1)
- `AndroidManifest.xml` — тема `@android:style/Theme.Black.NoTitleBar`, `launchMode="singleTask"`, разрешения на память, интернет, `FOREGROUND_SERVICE`, `WAKE_LOCK`.
- `MainActivity.java` — полноэкранный черный OLED `WebView` (`#000000`), принудительная темная тема через cookie `PREF=f6=400`, скрытие верхней навигации Google, нативный `<canvas>` с 26 частицами (отключаемый), выдвижная док-панель справа по центру (`top: 50%`) с SVG-иконками (Tabler Icons) без синего выделения при тапе (`-webkit-tap-highlight-color: transparent`), редактор промпта и стартового URL (`SharedPreferences`).
- `KeepAliveService.java` — Foreground-сервис с постоянным уведомлением в шторке (переключение `PARTIAL_WAKE_LOCK` и кнопка полного выхода `System.exit(0)`).
- `ChatHistoryManager.java` — автоматический локальный парсер и менеджер офлайн-истории диалогов (хранит переписки в `getFilesDir()/chats_history.json`, черная читалка, переименование и удаление тем по долгому тапу, кнопка сброса сессии и открытия нового чистого чата).
- `build.sh` — скрипт сборки, подписи ключом `debug.keystore` и копирования готового APK в `/sdcard/Download/GeminiShell.apk`.

## 4. Как работать с GitHub пользователя (`b0HDJ0PH0`)
- Токен доступа сохранен в системе и извлекается одной командой:
  `TOKEN=$(su -c "grep -rhoE 'gh[pousr]_[A-Za-z0-9_]+|github_pat_[A-Za-z0-9_]+' /root /data/data/com.termux/files/home/MovieCatalogAPK/.git /data/data/com.termux/files/home/.config 2>/dev/null | head -n 1" | tr -d '\r\n ')`
- Пуш в репозиторий выполняется напрямую через `printf` (чтобы избежать проблем с парсингом URL и переносами строк):
  `git push $(printf "https://b0HDJ0PH0:${TOKEN}@github%scom/b0HDJ0PH0/GeminiShell.git" ".") main --tags`
- Готовый `.apk` всегда прикрепляется к **GitHub Releases** через API (`https://github.com`).
