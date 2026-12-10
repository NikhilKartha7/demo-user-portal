# demo-user-portal

A tiny user portal used as a demo target for VM Patcher.

> **Deliberately vulnerable. Not for real use.** See [SECURITY.md](SECURITY.md). Use made-up data only.

Users register with a username and password. An admin signs in and sees a table of all registered users.

## Demo admin account

Created on first start:

| Username | Password |
|---|---|
| `admin` | `demo-admin-2026` |

These are fixed demo credentials, not secrets.

## Run (the way VM Patcher runs it)

```bash
docker run -d --name demo-user-portal --restart unless-stopped --network host \
  -v portal-data:/data -e SERVER_ADDRESS=127.0.0.1 -e SERVER_PORT=8090 \
  ghcr.io/nikhilkartha7/demo-user-portal:v1.0.0
curl -fsS http://127.0.0.1:8090/health    # {"status":"ok"}
curl -fsS http://127.0.0.1:8090/version   # {"version":"1.0.0"}
```

Then open http://127.0.0.1:8090/ to register, and sign in as the admin to see http://127.0.0.1:8090/admin.

- Listens on `127.0.0.1:8090` (override with `SERVER_ADDRESS` / `SERVER_PORT`).
- Runs as a non-root user; all data is in `/data` (mount a named volume there).

## Endpoints

| Method | Path | What |
|---|---|---|
| GET | `/` | Register and sign-in forms |
| POST | `/register` | `username`, `password` (form fields) |
| POST | `/login` | `username`, `password`; the admin is redirected to `/admin` |
| GET | `/admin` | Table of registered users (admin only) |
| POST | `/logout` | Sign out |
| GET | `/health` | `{"status":"ok"}` |
| GET | `/version` | `{"version":"<x.y.z>"}` |

## Build and test

Java 17+ and Maven:

```bash
mvn verify                  # tests + target/app.jar
java -jar target/app.jar    # needs a writable /data; for a local try use:
java -jar target/app.jar --spring.datasource.url=jdbc:h2:file:./data/portal
```

## Releases

Tags are `vMAJOR.MINOR.PATCH` and must equal the version in `pom.xml`. Each release publishes
`ghcr.io/nikhilkartha7/demo-user-portal:<tag>` (version tags only, never `latest`).
