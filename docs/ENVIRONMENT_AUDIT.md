# Environment Audit — Rento v2.0

**Date:** 2026-12-29  
**OS:** Windows

## Tool Versions

| Tool | Detected Value | Status | Notes |
| --- | --- | --- | --- |
| Git | `2.54.0.windows.1` | OK | Branch `suthakaran-a` at `27f4ff5`, clean working tree |
| Java / `javac` | `25.0.5.1 LTS` (`C:\Program Files\Java\jdk-25.0.5.1`) | Partial | Blueprint specifies Java 21; `JAVA_HOME` is unset globally; compiles cleanly with `--release 21` |
| Maven | `3.9.9` (`C:\Users\asuth\tools\apache-maven-3.9.9`) | Partial | Not on global PATH; add Maven Wrapper (`mvnw.cmd`) to every service |
| Node.js / npm | `v24.18.0` / `11.16.0` | OK | Ready for frontend (Member B) |
| Docker Engine | `29.8.0` (running) | OK | Testcontainers `1.20.x` requires `docker-java.properties` (`api.version=1.44`) |
| Docker Compose | `v5.5.1` | OK | Supports `--profile infra up -d` |
| OpenSSL | **Not found on global PATH** | Action needed | Use Git for Windows OpenSSL (`C:\Program Files\Git\usr\bin\openssl.exe`) or Java `KeyPairGenerator` to generate RS256 keys in `local-keys/` |

## Listening Ports Check

| Port | Purpose in v2.0 | Status |
| --- | --- | --- |
| `3306` | Default MySQL | **OCCUPIED** (PID `6848`, local host service) — **use Docker host port `3307`** per Blueprint Section 3.2 |
| `3307` | Alternate Docker MySQL host port | Free |
| `5173` | Frontend Vite dev server | Free |
| `5672` / `15672` | RabbitMQ / Management UI | Free |
| `6379` | Redis | Free |
| `8080`–`8084` | Gateway, Auth, Core, Payment, Notification | Free |
| `9000` / `9001` | MinIO API / Console | Free |
| `1025` / `8025` | Mailpit SMTP / UI | Free |

## Git State

* Active branch: `suthakaran-a` (clean working tree)
* `origin/suthakaran-a`: `27f4ff5`
* `origin/main`: `1132e3b`
* `origin/dharineesh-812`: `d885d40`
* Repo visibility: **Public** (`github.com/dharineesh-812/Rento`)
