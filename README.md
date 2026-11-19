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

## Publicar y desplegar en EC2

El workflow `.github/workflows/publish-ecr.yml` corre tests, publica la imagen en ECR (`library:<sha>`)
y, si están las variables, la despliega en la EC2 por Systems Manager (`ec2/deploy-*.sh`).

**Secrets** (Actions): `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`.

**Variables** (tras crear el stack en `library-ng`):

| Variable | Valor |
|----------|--------|
| `AWS_REGION` | `us-east-1` (opcional) |
| `AWS_ACCOUNT_ID` | `533267145144` (opcional) |
| `EC2_INSTANCE_ID` | Output `InstanceId` del stack |
| `ORACLE_CREDENTIALS_SECRET_ARN` | ARN del secreto JSON `DB_*` |
| `ORACLE_WALLET_S3_BUCKET` | Bucket del wallet |
| `ORACLE_WALLET_S3_KEY` | Clave S3 (ej. `Wallet.zip`) |

Push a `main` o `prepare-ecr-ecs` (o Run workflow). El job **deploy-ec2** falla hasta que exista la EC2
y esas variables. La plantilla CloudFormation vive en `library-ng/ec2/` (paso siguiente del plan).
