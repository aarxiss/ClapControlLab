# Clap Control

Навчальний Android-застосунок для локального виявлення коротких звукових імпульсів. Проєкт використовує Java, XML і View Binding, мінімальну версію Android 7.0 (API 24) та не підключає мережеві або ML-бібліотеки.

## Функції

- Запит дозволу `RECORD_AUDIO` перед доступом до мікрофона.
- Читання моно PCM 16-bit із частотою 16 кГц; 44,1 кГц використовується як резервна частота, якщо 16 кГц недоступні.
- Обчислення нормалізованого RMS у фоновому потоці.
- Адаптивне порівняння з фоновим рівнем і блокування повтору протягом 800 мс.
- Керування чутливістю, індикатор RMS, лічильник і локальний короткий сигнал.
- Зупинка запису кнопкою, під час згортання Activity та у `onDestroy()`.

Аудіобуфери обробляються в оперативній пам'яті; файли не створюються, дані не передаються мережею. Виявлення імпульсу не є класифікатором хлопків: стукіт чи клацання можуть дати аналогічний результат.

## Відкриття та запуск

1. Відкрийте папку `ClapControlLab` в Android Studio.
2. Дочекайтеся Gradle Sync. Android SDK Platform 36 та Build Tools 36 потрібні для заданої конфігурації.
3. Запустіть конфігурацію `app` на телефоні або емуляторі з API 24 чи вище.
4. Натисніть **Почати прослуховування** і надайте дозвіл. Для емулятора увімкніть в Extended Controls → Microphone параметр використання host audio input.

## Перевірки

Модульні тести чистої Java-логіки розміщені в `app/src/test`. Запуск із Gradle:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

Ручні перевірки дозволу, роботи з реальним мікрофоном, звуку, згортання та повернення потрібно виконати на пристрої/емуляторі. У звіті не слід позначати їх пройденими до фактичного запуску.

## Основні файли

```text
app/src/main/java/com/greca/clapcontrol/MainActivity.java
app/src/main/java/com/greca/clapcontrol/audio/AudioInputManager.java
app/src/main/java/com/greca/clapcontrol/audio/ClapDetector.java
app/src/main/java/com/greca/clapcontrol/audio/SoundActionPlayer.java
app/src/main/res/layout/activity_main.xml
app/src/main/AndroidManifest.xml
app/src/test/java/com/greca/clapcontrol/audio/ClapDetectorTest.java
```

## GitHub

```powershell
git init
git add .
git commit -m "Build Clap Control Android lab project"
git branch -M main
git remote add origin https://github.com/<username>/<repository>.git
git push -u origin main
```
