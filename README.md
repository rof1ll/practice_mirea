# Симулятор вождения на Java с PostgreSQL

Настольное приложение с упражнениями «Остановка в зоне» и «Маневрирование».
Для JAR требуется Java 21 или новее. Для PostgreSQL требуется Docker Desktop
с Linux-контейнерами и Docker Compose.

## Запуск с PostgreSQL

Распакуйте архив полностью и выполните в папке проекта:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\start-postgres.ps1

Скрипт один раз создаёт .env с двумя случайными паролями, ждёт готовности
PostgreSQL 17 и открывает simulator.jar. Режим хранения показан рядом с кнопкой
«Пауза». При занятом порте можно указать -DatabasePort 55433. Если java
не находится в PATH, передайте -JavaExe с полным путём к java.exe.

Закройте приложение, чтобы остановить графическую часть. Команда docker compose
down останавливает базу; том с рекордами сохраняется. .env используется и при
следующих запусках. Храните его рядом с проектом и исключайте из публикаций.
Параметры роли применяются при первоначальном создании тома.

В public.best_times хранится один лучший результат на упражнение. При
одновременных записях PostgreSQL выбирает меньшее время в одном запросе.
Запуск JAR без SIM_DB_URL использует отдельный локальный файл
.driving-simulator/best.properties в домашней папке.

## Управление

W/↑ — газ, S/↓ — тормоз, A/← и D/→ — поворот. P — пауза, R — новый заезд.

## Сборка и проверки

При установленном JDK:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1

Скрипт собирает JAR для Java 21 и выполняет 18 базовых проверок. Параметр
-JdkHome позволяет указать папку JDK явно. В Docker те же проверки можно выполнить
командами:

    docker build -t driving-simulator-postgres:1.0 .
    docker run --rm driving-simulator-postgres:1.0

После локальной сборки запустите 9 интеграционных проверок:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\verify-postgres.ps1

Проверки поднимают собственную базу в отдельном проекте Docker Compose на
случайном локальном порте, пересоздают её контейнер и удаляют тестовый том
при завершении. Файлы *-checks.txt содержат результаты.

## Исходники и история Git

    git clone -b codex/driving-postgres project.bundle driving-history

Схема и права роли описаны в db/init. Карточки работ приведены в TASKS.tsv.
Драйвер JDBC находится в lib; исполняемый JAR использует его из этой папки.# practice_mirea
# practice_mirea

## Эксперимент с торможением

[Методика, команды запуска и результаты 241 заезда](experiments/README.md).
