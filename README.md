# Симулятор вождения на Java

Настольное приложение с упражнениями «Остановка в зоне» и «Маневрирование».

## Запуск

Установите Java 21 или новее. Из папки проекта выполните:

    java -jar simulator.jar

W/↑ — газ, S/↓ — тормоз, A/← и D/→ — поворот. P — пауза, R — новый заезд.
Лучшие времена хранятся в .driving-simulator/best.properties в домашней папке.

## Сборка и автоматические проверки

В Windows при установленном JDK:

    powershell -ExecutionPolicy Bypass -File .\build.ps1

Если JDK лежит вне PATH, передайте параметр -JdkHome с путём к его папке.
Скрипт компилирует для Java 21, создаёт JAR и выполняет 18 проверок.

В Docker с Linux-контейнерами:

    docker build -t driving-simulator-java:1.0 .
    docker run --rm driving-simulator-java:1.0

В контейнере выполняются проверки без графического окна. Для демонстрации
интерфейса используется запуск JAR на компьютере.

## История и материалы проекта

    git clone -b codex/driving-java project.bundle driving-history

TASKS.tsv содержит карточки задач и критерии приёмки. Файлы windows-checks.txt
и docker-checks.txt содержат протоколы проверок.