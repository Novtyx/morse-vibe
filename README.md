![MorseVibe](docs/banner.svg)

# MorseVibe

[![Android CI](https://github.com/Novtyx/morse-vibe/actions/workflows/android.yml/badge.svg)](https://github.com/Novtyx/morse-vibe/actions/workflows/android.yml)

**Скачать APK:** [последний релиз](https://github.com/Novtyx/morse-vibe/releases/latest)

Android-приложение для построчного чтения текста без взгляда на экран: азбука Морзе
вибрацией, системные haptic-эффекты и озвучивание через TextToSpeech. Переключение
строк — кнопками громкости, в том числе с заблокированным/погашенным экраном
(с ограничениями MIUI, см. ниже).

> Приложение использует AccessibilityService только для перехвата кнопок громкости.
> Интернет-разрешений нет, данные никуда не отправляются.

## Возможности

- Вставка текста и разбиение на строки по настраиваемому разделителю (`$` по
  умолчанию) и переводам строк.
- Три режима воспроизведения:
  - **Дребезжание** — точки/тире длинными импульсами через `VibrationEffect.createWaveform`.
  - **Постукивание** — системные haptic-эффекты: `VibrationEffect` predefined и полный
    список `HapticFeedbackConstants` через 1px accessibility-overlay.
  - **Голос** — построчное озвучивание через `TextToSpeech`.
- Настройка эффекта для каждого элемента: точка, тире, граница списка, остановка.
- Скорость Морзе (мс на точку) и настраиваемая пауза перед строкой.
- Управление:
  - `Vol+` — следующая строка;
  - `Vol−` — предыдущая;
  - удержание `Vol+` — повтор текущей строки;
  - `Vol+` + `Vol−` одновременно — остановить сессию.
- «Чёрный экран» — дисплей остаётся включённым на минимальной яркости, касания
  блокируются, выход — кнопкой питания. Сессия и текущая строка сохраняются.
- Экспериментальные опции для MIUI: отслеживание системной громкости и
  foreground-service + wakelock.

## Требования

- Android 11+ (`minSdk 30`).
- Java 11 source/target (проект собирается JDK 25 из Android Studio).
- Android Studio или Gradle 9.5 / AGP 9.3.1.
- Для озвучивания — установленный движок TTS с русским языком.

## Сборка

Через Android Studio: `Build → Build App Bundle(s) / APK(s) → Build APK(s)`.

Через командную строку (PowerShell):

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
```

APK:

```
app\build\outputs\apk\debug\app-debug.apk
```

Установка:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### Подписанный release

Для release нужен свой keystore. Скопируйте `keystore.properties.example` в
`keystore.properties`, укажите файл и пароли, затем:

```powershell
.\gradlew.bat assembleRelease
```

APK появится в `app/build/outputs/apk/release/app-release.apk`.
`release.keystore` и `keystore.properties` добавлены в `.gitignore` и в
репозиторий не попадают — храните их отдельно.

## Настройка

1. Откройте приложение → **«Спец. возможности»** → включите службу
   **«MorseVibe: кнопки громкости»**.
2. Разрешите работу без ограничения батареи (кнопка **«Экономия батареи»**).
3. На MIUI/HyperOS дополнительно:
   - Автозапуск для MorseVibe.
   - Батарея → **Без ограничений**.
   - Разрешение **«Показывать всплывающие окна в фоновом режиме»** (нужно для 1px overlay).
   - Закрепить приложение в «Недавних».
4. Для работы при погашенном экране на MIUI:
   - включите **Always-On Display** — проверенный вариант; или
   - используйте кнопку **«Чёрный экран»** на экране сессии.

## Использование

1. Вставьте текст, при необходимости измените разделитель, скорость и паузу.
2. Нажмите **«Запустить»**.
3. Для проверки без клавиш используйте кнопки на экране сессии.
4. Для чтения в кармане включите «Чёрный экран» или AOD.

## Ограничения MIUI/HyperOS

При полностью выключенном дисплее MIUI перестаёт отдавать кнопки громкости
accessibility-службе и может замораживать процесс (в том числе останавливать TTS).
Программно это не обходится надёжно:

- **Always-On Display** — работает;
- **«Чёрный экран»** — тот же принцип, дисплей включён, но чёрный;
- экспериментальные fallback'и (громкость/foreground-service) могут помочь на
  отдельных прошивках, но не гарантируются.

## Приватность

- Нет разрешения `INTERNET`.
- Нет аналитики и сетевых запросов.
- Все настройки и текст сессии хранятся локально в `SharedPreferences`.
- Разрешение accessibility используется только для фильтрации клавиш громкости.

## Структура

```
app/src/main/java/io/github/novtyx/morsevibe/
  MainActivity.java             — ввод текста и настройки
  SessionActivity.java          — экран проигрывания строк
  HapticSettingsActivity.java   — назначение haptic-эффектов
  BlackoutActivity.java         — чёрный экран
  MorseCodec.java               — русская азбука Морзе и тайминги
  TextSplitter.java             — разбиение на строки
  MorsePlayer.java              — вибрация и haptic-эффекты
  TtsPlayer.java                — TextToSpeech
  SessionState.java             — состояние и настройки
  SessionController.java        — навигация по строкам
  MorseKeyService.java          — AccessibilityService и кнопки громкости
  SessionKeepAliveService.java  — экспериментальный foreground-service
  VolumeKeyFallback.java        — экспериментальный fallback через громкость
```

## Лицензия

MIT. См. [LICENSE](LICENSE).
