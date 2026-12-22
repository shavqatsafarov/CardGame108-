# Развёртывание онлайн-сервера игры «108» на VPS

## Рекомендуемый стек
**Ktor WebSockets (Kotlin/JVM) + Docker Compose (+ опционально Caddy для WSS/SSL)**

Почему это лучший выбор для «108»:
- **Единый движок (`:shared`)** — и Android-приложение (Офлайн + LAN), и VPS-сервер используют один и тот же код правил и валидации на Kotlin.
- **Минимальные требования к VPS** — хватает самого дешёвого тарифа (1 vCPU, 512–1024 МБ RAM, Ubuntu 22.04/24.04).
- **Настоящий real-time** — мгновенная синхронизация таймера хода (30 сек), выбора масти, жеребьёвки на Туза, эмодзи и переподключения.
- **Простой запуск** — 2 команды через Docker Compose, либо один готовый `.jar`-файл.

---

## Способ 1: Быстрый запуск через Docker (рекомендуется)

1. Подключитесь к VPS по SSH:
   ```bash
   ssh root@IP_ВАШЕГО_СЕРВЕРА
   ```
2. Установите Docker и Docker Compose (если ещё не установлены):
   ```bash
   curl -fsSL https://get.docker.com | sh
   ```
3. Загрузите папку проекта `CardGame108` на сервер (например, в `/opt/card108`), либо используйте `scp`:
   ```bash
   scp -r CardGame108 root@IP_ВАШЕГО_СЕРВЕРА:/opt/card108
   ```
4. Перейдите в папку и запустите сервер:
   ```bash
   cd /opt/card108
   docker compose up -d --build
   ```
5. Откройте порт `8080` в файрволе (если используется `ufw`):
   ```bash
   ufw allow 8080/tcp
   ```
6. Проверьте работу:
   ```bash
   curl http://localhost:8080/health
   # Ответ: {"status":"ok","rooms":0}
   ```
7. В приложении «108» откройте **«Игра по интернету» → Настройки сервера** и укажите адрес:
   ```
   ws://IP_ВАШЕГО_СЕРВЕРА:8080/ws
   ```

---

## Способ 2: Без Docker (через готовый JAR + systemd)

1. Соберите fat JAR на компьютере (или на сервере):
   ```bash
   gradle :server:fatJar
   ```
   Файл появится по пути `server/build/libs/card108-server-all.jar`.

2. Установите Java 17 на VPS:
   ```bash
   apt update && apt install -y openjdk-17-jre-headless
   ```

3. Скопируйте JAR в `/opt/card108/server.jar` и создайте сервис `/etc/systemd/system/card108.service`:
   ```ini
   [Unit]
   Description=Card108 Game Server
   After=network.target

   [Service]
   Type=simple
   ExecStart=/usr/bin/java -Xmx256m -jar /opt/card108/server.jar
   Environment=PORT=8080
   Environment=HOST=0.0.0.0
   Restart=always
   RestartSec=5

   [Install]
   WantedBy=multi-user.target
   ```

4. Запустите и добавьте в автозагрузку:
   ```bash
   systemctl daemon-reload
   systemctl enable --now card108
   systemctl status card108
   ```

---

## Способ 3: Домен + автоматический SSL (wss://) через Caddy

Если у вас есть домен (например, `game.example.com`, A-запись указывает на IP VPS):

1. Установите Caddy:
   ```bash
   apt install -y debian-keyring debian-archive-keyring apt-transport-https curl
   curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
   curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | tee /etc/apt/sources.list.d/caddy-stable.list
   apt update && apt install -y caddy
   ```
2. Замените содержимое `/etc/caddy/Caddyfile`:
   ```
   game.example.com {
       reverse_proxy localhost:8080
   }
   ```
3. Перезагрузите Caddy и откройте порты 80/443:
   ```bash
   ufw allow 80,443/tcp
   systemctl reload caddy
   ```
4. В приложении укажите защищённый адрес:
   ```
   wss://game.example.com/ws
   ```

---

## Полезные команды обслуживания
- Логи Docker: `docker compose logs -f card108-server`
- Перезапуск Docker: `docker compose restart`
- Обновление сервера: `docker compose up -d --build`
- Логи systemd: `journalctl -u card108 -f`
