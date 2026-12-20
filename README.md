# Gately — Plataforma de Gestão de Eventos e Check-in com QR Code

Plataforma full-stack construída com **Java 21 + Spring Boot 3** e **Angular 20 (Standalone + Signals + Tailwind CSS)** para resolver três dores críticas de organizadores, equipes de portaria e participantes:

1. **Zero Overbooking em lotes limitados:** bloqueio pessimista (`@Lock(LockModeType.PESSIMISTIC_WRITE)` / `SELECT ... FOR UPDATE`) no PostgreSQL + constraint `sold_count <= capacity` no banco.
2. **Check-in instantâneo e idempotente na portaria:** leitura de QR Code via câmera no navegador com feedback visual imediato em tela cheia (**VERDE / AMARELO / VERMELHO**) e proteção contra corrida simultânea via `UNIQUE(registration_id)` em `check_ins`.
3. **Gestão centralizada ponta a ponta:** catálogo público com filtros, envio assíncrono de ingresso com QR Code por e-mail (`@Async` pós-commit), dashboard analítico com Chart.js e emissão de certificado em PDF após check-in confirmado.

---

## Arquitetura do Sistema

```mermaid
flowchart LR
    subgraph Client["Frontend (Vercel / Netlify)"]
        UI["Angular 20 Standalone + Signals\nTailwind CSS • Chart.js • html5-qrcode"]
    end

    subgraph Backend["Backend API (Render / Railway — Docker Temurin 21)"]
        SEC["Spring Security + JWT Stateless"]
        API["REST Controllers + @RestControllerAdvice"]
        SVC["Application Services\n(Pessimistic Lock • Check-in • Metrics)"]
        QR["Google ZXing\n(QR PNG em memória)"]
        PDF["OpenPDF\n(Certificado PDF)"]
        ASYNC["@Async + AFTER_COMMIT\n(TicketEmailService)"]
    end

    subgraph Infra["Dados & Serviços Externos"]
        PG[("PostgreSQL 16\n(Docker Dev / Supabase Prod)\nFlyway Migrations")]
        SMTP["SMTP (Mailtrap / Resend)"]
    end

    UI -->|"HTTPS + Bearer JWT"| SEC
    SEC --> API --> SVC
    SVC -->|"FOR UPDATE / UNIQUE"| PG
    SVC --> QR
    SVC --> PDF
    SVC -.->|"TicketIssuedEvent"| ASYNC
    ASYNC --> QR
    ASYNC -->|"Anexo PNG"| SMTP
```

### Fluxos Críticos de Concorrência

```mermaid
sequenceDiagram
    participant P1 as Participante A
    participant P2 as Participante B
    participant API as RegistrationService
    participant DB as PostgreSQL (batches)

    par Última vaga (capacity=1, sold_count=0)
        P1->>API: POST /api/batches/{id}/register
        P2->>API: POST /api/batches/{id}/register
    end
    API->>DB: SELECT * FROM batches WHERE id=? FOR UPDATE (Tx A)
    Note over DB: Linha do lote travada até commit de Tx A
    API->>DB: UPDATE batches SET sold_count=1 + INSERT registration
    DB-->>API: Commit Tx A
    API-->>P1: 201 Created (+ e-mail @Async pós-commit)
    DB-->>API: Tx B lê sold_count=1 == capacity
    API-->>P2: 409 Conflict ("Lote esgotado")
```

---

## Stack Tecnológica

| Camada | Tecnologias |
| --- | --- |
| **Backend** | Java 21 (Records, Sealed Classes, Pattern Matching), Spring Boot 3.5, Spring Web, Data JPA, Security + JWT (JJWT), Validation, Mail (`@Async`), Flyway, PostgreSQL 16, Google ZXing, OpenPDF, Springdoc OpenAPI (Swagger UI) |
| **Frontend** | Angular 20 (Standalone Components, Signals, Lazy Routes), Tailwind CSS v4, Lucide Angular, Reactive Forms, Functional `HttpInterceptorFn` & `CanActivateFn`, `html5-qrcode`, Chart.js + `ng2-charts` |
| **Qualidade & CI** | JUnit 5, Mockito, MockMvc (`@WebMvcTest`), Testcontainers (PostgreSQL 16), JaCoCo (gate ≥ 80% nos serviços), GitHub Actions |
| **Deploy** | Docker multi-stage (Maven + Eclipse Temurin 21 JRE Alpine), Render / Railway, Vercel / Netlify, Supabase PostgreSQL |

---

## Demonstração do Scanner de Portaria

O leitor `/staff/checkin` funciona em celulares (câmera traseira) e webcams, exibindo feedback colorido em tela cheia:

| Resultado | HTTP | Feedback Visual | Comportamento |
| --- | --- | --- | --- |
| **Entrada Liberada** | `200 OK` | Tela **VERDE** | Registra check-in, exibe nome do participante, lote e horário |
| **Ingresso Já Utilizado** | `409 Conflict` | Tela **AMARELA** | Bloqueia duplicidade e exibe o horário exato do 1º check-in |
| **Entrada Negada** | `400` / `404` | Tela **VERMELHA** | Ingresso inválido, cancelado ou pertencente a outro evento |

> **Portfólio (GIFs do Scanner):** após gravar os fluxos em tela cheia no celular/desktop, adicione os arquivos em `docs/media/` e ative as pré-visualizações abaixo:
> - `docs/media/scanner-green.gif` — Leitura aprovada (`200 OK`)
> - `docs/media/scanner-yellow.gif` — Tentativa duplicada (`409 Conflict` com horário anterior)
> - `docs/media/scanner-red.gif` — Ingresso inválido ou de outro evento (`400`/`404`)

---

## Documentação da API (Swagger UI)

- **Local:** `http://localhost:8080/swagger-ui.html`
- **Produção (Render):** `https://gately-api.onrender.com/swagger-ui.html` *(atualize com a URL final após o deploy)*

### Principais Endpoints

| Módulo | Método e Rota | Perfil |
| --- | --- | --- |
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me` | Público / Autenticado |
| Eventos | `GET /api/events`, `GET /api/events/{id}` | Público |
| Eventos | `POST/PUT/DELETE /api/events`, `POST /api/events/{id}/publish`, `GET /api/organizer/events` | `ORGANIZER` |
| Lotes | `POST /api/events/{eventId}/batches`, `PUT /api/batches/{id}` | `ORGANIZER` |
| Inscrições | `POST /api/batches/{id}/register`, `GET /api/me/registrations` | `PARTICIPANT` |
| QR & PDF | `GET /api/registrations/{id}/qrcode`, `GET /api/registrations/{id}/certificate` | `PARTICIPANT` |
| Portaria | `POST /api/check-in`, `GET /api/check-in/events` | `STAFF` / `ORGANIZER` |
| Dashboard | `GET /api/events/{id}/metrics` | `ORGANIZER` |
| Equipe | `GET/POST /api/events/{id}/staff`, `DELETE /api/events/{id}/staff/{userId}` | `ORGANIZER` |

---

## Como Rodar Localmente

### Pré-requisitos
- **Java 21** (JDK 21 configurado em `JAVA_HOME`)
- **Node.js 22+** e npm
- **Docker** e Docker Compose

### 1. Subir o PostgreSQL (e opcionalmente o Mailpit)
```bash
docker compose up -d
```
*(Opcional)* Para inspecionar e-mails localmente em `http://localhost:8025`:
```bash
docker compose --profile mail up -d
```

### 2. Executar o Backend (Spring Boot 3)
Linux / macOS:
```bash
cd backend
./mvnw spring-boot:run
```
Windows (PowerShell):
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
A API iniciará em `http://localhost:8080` aplicando automaticamente a migration `V1__init.sql` via Flyway.

### 3. Executar o Frontend (Angular 20)
```bash
cd frontend
npm install
npx ng serve
```
Acesse `http://localhost:4200`.

### 4. Executar Testes e Cobertura (JaCoCo)
```bash
cd backend
./mvnw verify
```
- Executa testes unitários (JUnit 5 + Mockito), testes web (`@WebMvcTest`), teste E2E de concorrência real com Testcontainers (quando Docker estiver ativo) e valida o gate mínimo de **80% de cobertura de linhas** em `com.gately.api.application.service`.
- Relatório HTML gerado em `backend/target/site/jacoco/index.html`.

---

## Guia de Deploy em Produção

### 1. Banco de Dados — Supabase (PostgreSQL)
1. Crie um projeto no [Supabase](https://supabase.com).
2. Copie a connection string JDBC (Session Pooler ou Direct com `sslmode=require`):
   ```text
   jdbc:postgresql://<host>.supabase.com:5432/postgres?sslmode=require
   ```
3. As migrations Flyway (`V1__init.sql`) serão aplicadas automaticamente no primeiro boot do backend.

### 2. Backend — Render ou Railway (Docker Multi-stage)
- **Render:** conecte o repositório usando o blueprint [`render.yaml`](render.yaml) e preencha as variáveis secretas (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS`, `MAIL_*`).
- **Railway:** crie um serviço apontando para o diretório `backend/` (usa automaticamente [`backend/Dockerfile`](backend/Dockerfile) e [`backend/railway.json`](backend/railway.json)).
- **Docker local:**
  ```bash
  docker build -t gately-api ./backend
  docker run -p 8080:8080 --env-file .env gately-api
  ```

### 3. Frontend — Vercel ou Netlify
1. Atualize `apiUrl` em [`frontend/src/environments/environment.prod.ts`](frontend/src/environments/environment.prod.ts) com a URL da API em produção.
2. **Vercel:** importe o repositório definindo Root Directory como `frontend` (usa [`frontend/vercel.json`](frontend/vercel.json) com SPA fallback e `Permissions-Policy: camera=(self)`).
3. **Netlify:** importe o repositório definindo Base Directory como `frontend` (usa [`frontend/netlify.toml`](frontend/netlify.toml)).
4. Configure `APP_CORS_ALLOWED_ORIGINS` no backend com o domínio exato publicado do frontend (ex.: `https://gately.vercel.app`).

---

## Status das Fases

- [x] **Fase 1 — Fundação do Backend:** Maven Wrapper, Docker Compose (PostgreSQL 16), Flyway `V1__init.sql`, autenticação JWT stateless, Swagger UI e testes iniciais.
- [x] **Fase 2 — Regras de Negócio Core:** Eventos, lotes, inscrição com `PESSIMISTIC_WRITE`, QR Code ZXing, certificado PDF OpenPDF, e-mail `@Async`, check-in idempotente, métricas e staff.
- [x] **Fase 3 — Qualidade:** `@RestControllerAdvice` completo, suíte unitária + `@WebMvcTest`, Testcontainers E2E de concorrência real e gate JaCoCo (96,6% de cobertura de linhas nos serviços).
- [x] **Fase 4 — Frontend Angular:** Angular 20 Standalone + Signals, Tailwind CSS v4, Lucide, Interceptor JWT, Guards, todas as 6 telas, gráficos Chart.js e scanner de portaria `html5-qrcode`.
- [x] **Fase 5 — Deploy e Portfólio:** Dockerfile multi-stage (Maven + Temurin 21), Render/Railway, Vercel/Netlify, GitHub Actions CI e documentação final com diagramas Mermaid.