# library

Microservicio Spring Boot del CRUD de **libros** (Oracle Autonomous DB).

- Puerto: **8080**
- Base path: `/books`
- Auth: valida JWT emitidos por `ms-usuarios` (mismo `jwt.secret`). Las lecturas son públicas; las escrituras requieren Bearer token.

## Endpoints

| Método | Ruta | Acceso |
|--------|------|--------|
| GET | `/books` | Público |
| GET | `/books/{id}` | Público |
| POST | `/books` | JWT |
| PUT | `/books/{id}` | JWT |
| DELETE | `/books/{id}` | JWT |

Campos: `id`, `title`, `author`, `genre`, `year`.

## Configurar Oracle

1. Coloca el wallet en `Wallet_TG243BR3UDTANBR0/` (el contenido no se versiona).
2. Copia `.env.example` a `.env` y completa `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`.
   - `DB_URL` puede ser solo el **alias TNS** (ej. `tg243br3udtanbr0_tp`); la app lo normaliza con `TNS_ADMIN`.
   - En Docker Compose, montá el wallet en `/app/wallet` (no hace falta S3).
   - En AWS/EC2, el wallet se descarga de **S3** (`ORACLE_WALLET_S3_BUCKET` / `ORACLE_WALLET_S3_KEY`).

`.env` y el wallet **no** van en la imagen Docker ni al repositorio.

## Ejecutar en local

```bash
export DB_URL='tg243br3udtanbr0_tp'
export TNS_ADMIN="$HOME/oracle_wallets/library"
export DB_USERNAME='...'
export DB_PASSWORD='...'
./mvnw spring-boot:run
```

Las escrituras con JWT requieren `ms-usuarios` en local (`:8081`).

## Docker

```bash
cp .env.example .env   # completar credenciales
docker compose up --build
```

O desde [`library-ng`](../library-ng) (`docker compose up --build`), que monta el mismo `.env` y wallet de este proyecto.

La imagen no incluye el wallet: en local se monta como volumen; en ECS se inyectará `ORACLE_WALLET_BASE64`.

## Publicar la imagen en Amazon ECR

El workflow `.github/workflows/publish-ecr.yml` corre los tests, construye la imagen y la publica en
`533267145144.dkr.ecr.us-east-1.amazonaws.com/library` con el SHA del commit como tag (tags inmutables).

1. Inicia el laboratorio AWS Academy.
2. En **Settings → Secrets and variables → Actions** de este repo configura:
   - `AWS_ACCESS_KEY_ID`
   - `AWS_SECRET_ACCESS_KEY`
   - `AWS_SESSION_TOKEN`
3. Con secretos vigentes: push a `main` o a `prepare-ecr-ecs` dispara el workflow. El botón
   **Run workflow** en Actions solo aparece cuando este YAML ya está en la rama por defecto (`main`).

Este workflow solo publica la imagen; no crea servicios ECS. El deploy de la API se orquesta desde `library-ng`.
