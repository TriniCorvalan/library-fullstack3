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

La imagen no incluye el wallet: en local se monta como volumen; en AWS se descarga desde **S3**.

## Despliegue AWS Academy (EC2)

Camino soportado: **EC2 + Nginx + Docker vía SSM**, wallet en S3. La plantilla CloudFormation está en
[`library-ng/ec2/library-ec2-stack.yml`](../library-ng/ec2/library-ec2-stack.yml). El playbook completo
(orden de pasos, stack, S3, variables) está en el README de `library-ng`.

**Alcance en AWS:** `GET /books` público; login/JWT de escritura vía una **segunda copia** de
`ms-usuarios` en la misma EC2 (Nginx `/auth/` → `:8081`). Tertulia no se modifica: su deploy
sigue usando `EC2_INSTANCE_ID` en el repo `ms-usuarios`.

El secreto Oracle puede incluir `JWT_SECRET` (opcional). `deploy-api.sh` lo pasa al contenedor
para alinearlo con `ms-usuarios`; si falta, ambos usan el mismo default.

### Secrets (este repo)

| Nombre | Valor |
|--------|--------|
| `AWS_ACCESS_KEY_ID` | Access key temporal del lab |
| `AWS_SECRET_ACCESS_KEY` | Secret key de la misma sesión |
| `AWS_SESSION_TOKEN` | Session token de la misma sesión |

Cuando caduquen, actualizá **los tres** en `library` y en `library-ng`.

### Variables (este repo)

| Variable | Valor |
|----------|--------|
| `AWS_REGION` | `us-east-1` (opcional) |
| `AWS_ACCOUNT_ID` | `533267145144` (opcional) |
| `EC2_INSTANCE_ID` | Output `InstanceId` del stack |
| `ORACLE_CREDENTIALS_SECRET_ARN` | ARN del secreto JSON (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, opcional `JWT_SECRET`) |
| `ORACLE_WALLET_S3_BUCKET` | Output `WalletBucketName` |
| `ORACLE_WALLET_S3_KEY` | Output `WalletObjectKey` (ej. `Wallet.zip`) |

### Orden

1. Secreto Oracle + stack EC2 + wallet en S3 (ver README de `library-ng`).
2. Variables/secrets arriba en este repo; en `ms-usuarios`, `LIBRARY_EC2_INSTANCE_ID` (reutiliza las `ORACLE_*` ya documentadas ahí).
3. Actions → **Test, publish and deploy API to EC2** (`main` o `prepare-ecr-ecs`).
4. Repo `ms-usuarios` → deploy (job Library si `LIBRARY_EC2_INSTANCE_ID` está seteado).
5. Después desplegá el frontend desde `library-ng`.

Smoke del API: `http://IP_PUBLICA/books` debe devolver un JSON array.
