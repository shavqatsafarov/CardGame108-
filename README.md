# Карточная игра «108» (Android • LAN • Online)

Полноценная мобильная карточная игра **«108»** на **Kotlin + Jetpack Compose** (архитектура **MVVM + Clean Architecture**) с клиент-серверной моделью (авторитетный хост/сервер).

## Структура проекта

- `:shared` — общий Kotlin-модуль (правила игры, `GameEngine`, `AiPlayer`, сетевой протокол `kotlinx.serialization`, JUnit-тесты). Используется **одновременно** в Android-приложении и на VPS-сервере.
- `:server` — автономный онлайн-сервер на **Ktor WebSockets (Netty)** с комнатами по 6-значному коду, Matchmaking, таймером 30 сек, авто-игрой ИИ при простое/отключении и переподключением.
- `:app` — Android-приложение на **Jetpack Compose** (Material 3):
  - **Одиночный режим (Offline)**: игра против 1–3 ИИ-ботов.
  - **Локальная сеть (LAN / Wi-Fi / Точка доступа)**: встроенный **Ktor CIO WebSocket Server** + автопоиск комнат через **Android NSD** и **UDP Broadcast**.
  - **Онлайн-режим (Online)**: подключение к VPS-серверу по `ws://` / `wss://` (адрес меняется прямо в настройках экрана «Игра по интернету»).

## Сборка

### Android APK
```bash
gradle :app:assembleRelease
```
Готовый файл: `app/build/outputs/apk/release/app-release.apk`

### Сервер для VPS
Подробная инструкция по развёртыванию через Docker Compose, systemd и Caddy (SSL/WSS): см. [SERVER_DEPLOY.md](SERVER_DEPLOY.md).

### Юнит-тесты игрового движка
```bash
gradle :shared:test
```
