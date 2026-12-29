# Gately — Plataforma de Gestão de Eventos e Check-in com QR Code

> **Copyright © 2026 Malu Roma. Todos os direitos reservados.**

O **Gately** é uma plataforma full-stack de gestão de eventos, venda/reserva de lotes de ingressos e credenciamento em portaria via QR Code, construída com **Java 21 + Spring Boot 3**, **Angular 20 (Standalone + Signals + Tailwind CSS)** e **PostgreSQL 16**.

O projeto foi projetado com foco em **integridade transacional sob alta concorrência**, **experiência instantânea na portaria** e **segurança em profundidade (Defense in Depth)**, resolvendo três problemas críticos do mercado de eventos:

1. **Zero Overbooking em lotes limitados:** reserva de vagas protegida simultaneamente por bloqueio pessimista (`@Lock(LockModeType.PESSIMISTIC_WRITE)` / `SELECT ... FOR UPDATE`), constraint `sold_count <= capacity` e índice único parcial para inscrições confirmadas no PostgreSQL.
2. **Check-in instantâneo, idempotente e à prova de fraude:** leitura de QR Code via câmera no navegador (celular ou webcam) com feedback visual imediato em tela cheia (**VERDE / AMARELO / VERMELHO**), validação contra ingressos/eventos cancelados e proteção contra corrida simultânea via constraint `UNIQUE(registration_id)`.
3. **Gestão completa ponta a ponta:** catálogo público com filtros, envio assíncrono de ingresso com QR Code em PNG por e-mail (`@Async` pós-commit), dashboard analítico em tempo real com gráficos (Chart.js), gestão de equipe de portaria (`STAFF`) e emissão automática de certificado digital em PDF após check-in confirmado.

---

## Sumário

- [Perfis de Usuário e Funcionalidades](#perfis-de-usuário-e-funcionalidades)
- [Arquitetura do Sistema](#arquitetura-do-sistema)
- [Fluxos Críticos de Concorrência](#fluxos-críticos-de-concorrência)
- [Segurança da Plataforma](#segurança-da-plataforma)
- [Modelo de Dados e Migrations](#modelo-de-dados-e-migrations)
- [Stack Tecnológica](#stack-tecnológica)
- [Estrutura do Repositório](#estrutura-do-repositório)
- [Documentação da API (Endpoints e Swagger UI)](#documentação-da-api-endpoints-e-swagger-ui)
- [Como Rodar Localmente](#como-rodar-localmente)
- [Guia de Deploy em Produção](#guia-de-deploy-em-produção)
- [Direitos Autorais e Propriedade Intelectual](#direitos-autorais-e-propriedade-intelectual)

---

## Perfis de Usuário e Funcionalidades

O sistema opera com controle de acesso baseado em papéis (**RBAC**), dividido em três perfis:

### Participante (`PARTICIPANT`)
- **Catálogo público (`/events`):** busca textual por título, descrição ou local, filtro por cidade e intervalo de datas, visualização de menor preço e vagas restantes.
- **Página do evento (`/events/:id`):** detalhes completos, agenda, organizador responsável e listagem de lotes com janela de vendas, barra de ocupação e inscrição imediata.
- **Meus Ingressos (`/my-tickets`):** visualização de todas as inscrições, status de check-in, exibição e ampliação do QR Code para leitura na entrada.
- **Ingresso por e-mail:** envio assíncrono em HTML com o QR Code PNG anexado assim que a transação é confirmada (`AFTER_COMMIT`).
- **Certificado digital em PDF:** geração sob demanda via OpenPDF, liberada **exclusivamente** após a confirmação do check-in na portaria.

### Organizador (`ORGANIZER`)
- **Gestão de eventos (`/organizer`):** criação em rascunho (`DRAFT`), edição, publicação (`PUBLISHED`) e exclusão (bloqueada caso já existam inscrições).
- **Gestão de lotes:** criação e edição de múltiplos lotes com capacidade máxima, preço em centavos (suportando eventos gratuitos e pagos) e período de vendas, impedindo redução da capacidade abaixo do total já vendido.
- **Dashboard analítico (`/organizer/events/:id/dashboard`):** KPIs (total de inscritos, check-ins realizados, taxa de comparecimento e lotes esgotados) e gráficos interativos via Chart.js (`ng2-charts`).
- **Equipe de portaria:** associação e remoção de usuários com perfil `STAFF` por e-mail, autorizando-os a operar o check-in daquele evento específico.
- **Acesso à portaria:** o próprio organizador também pode realizar check-in em seus eventos.

### Portaria (`STAFF`)
- **Scanner de QR Code (`/staff/checkin`):** leitura contínua pela câmera traseira de celulares ou webcams (`html5-qrcode`) com fallback de digitação/colagem manual do token (`GTL-...`).
- **Escopo restrito:** cada operador visualiza e valida ingressos apenas dos eventos aos quais está explicitamente vinculado.
- **Histórico da sessão:** listagem das últimas 10 leituras realizadas na tela com horário e status.
- **Feedback visual em tela cheia:**

| Resultado | HTTP | Feedback Visual | Comportamento |
| --- | --- | --- | --- |
| **Entrada Liberada** | `200 OK` | Tela **VERDE** | Registra check-in, exibe nome do participante, lote e horário |
| **Ingresso Já Utilizado** | `409 Conflict` | Tela **AMARELA** | Bloqueia duplicidade e exibe o horário exato do 1º check-in |
| **Entrada Negada** | `400` / `404` | Tela **VERMELHA** | Ingresso inválido, cancelado, de evento cancelado ou pertencente a outro evento |

---

## Arquitetura do Sistema

```mermaid
flowchart LR
    subgraph Client["Frontend (Vercel / Netlify)"]
        UI["Angular 20 Standalone + Signals\nTailwind CSS • Chart.js • html5-qrcode\nCSP • HSTS • Safe URL & Redirect Guards"]
    end

    subgraph Backend["Backend API (Render / Railway — Docker Temurin 21)"]
        RL["RateLimitFilter\n(Janela fixa por IP • 429 + Retry-After)"]
        SEC["Spring Security + JwtAuthenticationFilter\n(HS256 • jti • token_version • RBAC)"]
        API["REST Controllers + @RestControllerAdvice\n(Validação Bean Validation • @SafeHttpUrl)"]
        SVC["Application Services\n(Pessimistic Lock • Check-in • Metrics)"]
        QR["Google ZXing\n(QR PNG em memória)"]
        PDF["OpenPDF\n(Certificado PDF)"]
        ASYNC["@Async + AFTER_COMMIT\n(TicketEmailService • Anti-Header Injection)"]
    end

    subgraph Infra["Dados & Serviços Externos"]
        PG[("PostgreSQL 16\n(Docker Dev / Supabase Prod)\nFlyway V1 + V2 Migrations")]
        SMTP["SMTP (Mailtrap / Resend / Mailpit)"]
    end

    UI -->|"HTTPS + Bearer JWT"| RL
    RL --> SEC --> API --> SVC
    SVC -->|"FOR UPDATE / UNIQUE"| PG
    SVC --> QR
    SVC --> PDF
    SVC -.->|"TicketIssuedEvent"| ASYNC
    ASYNC --> QR
    ASYNC -->|"Anexo PNG"| SMTP
```

---

## Fluxos Críticos de Concorrência

### 1. Prevenção de Overbooking (Última Vaga)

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

### 2. Check-in Idempotente na Portaria
- `CheckInService.checkIn` opera **sem `@Transactional` externo**, permitindo que uma eventual colisão simultânea na constraint `uq_check_ins_registration_id` aborte apenas o `saveAndFlush` perdedor.
- Em seguida, o serviço consulta em transação limpa o timestamp exato do primeiro check-in vencedor e devolve `409 Conflict` (**tela AMARELA**) com o nome do participante e a hora do primeiro registro.
- Ingressos cancelados (`CANCELLED`), eventos cancelados (`CANCELLED`) ou pertencentes a outro evento são rejeitados com `400 Bad Request` (**tela VERMELHA**).

---

## Segurança da Plataforma

O Gately adota camadas complementares de proteção no banco de dados, backend, frontend, container e pipeline de CI:

### Autenticação, Sessão e Controle de Acesso
- **Revogação real de JWT no servidor:** a tabela `users` mantém o contador monotônico `token_version` (adicionado na migration `V2__security_hardening.sql`). Cada JWT carrega `jti` (UUID único) e a claim `ver`. O filtro `JwtAuthenticationFilter` valida se `userId` e `tokenVersion` coincidem com o banco em toda requisição autenticada.
- **Logout server-side e troca de senha segura:**
  - `POST /api/auth/logout` (`204 No Content`) incrementa `token_version`, invalidando imediatamente todos os JWTs emitidos anteriormente.
  - `POST /api/auth/change-password` (`200 OK`) exige a senha atual, impede reutilizar a mesma senha, rotaciona `token_version` e emite um novo token.
- **Algoritmo fixado e limite de token:** assinatura explicitamente fixada em `HS256` (`Jwts.SIG.HS256`) e rejeição de tokens acima de `4096` bytes.
- **Política de senha forte e BCrypt custo 12:** senhas de 8 a 72 caracteres (evitando truncamento silencioso do BCrypt) contendo obrigatoriamente letra maiúscula, letra minúscula e número. Login também limita `email` (255) e `password` (72).
- **Sessão no frontend Angular:** validação automática da claim `exp` (tokens expirados/malformados são descartados), revogação remota no logout, tratamento global de `401` (sem loops) e `429`, e sincronização de login/logout entre abas via evento `storage`.

### Proteção contra Abusos, Injeções e Vazamentos
- **Rate Limiting (`RateLimitFilter`):** controle em memória (janela fixa thread-safe por IP e grupo de rota) com proteção contra OOM (`maxTrackedClients`):
  - `POST /api/auth/login`, `/register`, `/change-password`: limite padrão de **20 req / 60 s** por IP.
  - `POST /api/check-in`: limite padrão de **120 req / 60 s** por IP.
  - Resposta padronizada `429 Too Many Requests` com header `Retry-After`. Só confia em `X-Forwarded-For` quando `APP_RATE_LIMIT_TRUST_PROXY_HEADERS=true`.
- **Proteção anti-SSRF e anti-XSS em banners (`@SafeHttpUrl`):** validação espelhada no backend e no frontend que aceita apenas URLs públicas `http://` ou `https://` sem credenciais embutidas, bloqueando `javascript:`, `data:`, `file:`, caracteres de controle e hosts locais/privados/metadata (`localhost`, `*.local`, `*.internal`, `127.x`, `10.x`, `172.16–31.x`, `192.168.x`, `169.254.x`, `0.0.0.0`, `[::1]`). Imagens externas usam `referrerpolicy="no-referrer"`.
- **Proteção contra Open Redirect:** o parâmetro `?redirect=` da tela de login aceita apenas rotas internas válidas iniciando com `/` (bloqueando `//`, `/\`, `://`, caracteres de controle e redirecionamentos para `/login` ou `/register`).
- **Escape de wildcards `LIKE` e limite de busca:** filtros `search` e `location` limitados a 120 caracteres com escape explícito de `\`, `%` e `_`.
- **Segurança de e-mail e privacidade (PII):** remoção de CR/LF no assunto (anti-SMTP Header Injection), escape completo de HTML (`&`, `<`, `>`, `"`, `'`) e mascaramento de endereços de e-mail nos logs (`a***@gately.app`).
- **Cache restritivo para documentos:** QR Codes PNG e certificados PDF retornam `Cache-Control: no-store, must-revalidate` e `Pragma: no-cache`.
- **Integridade adicional no banco:** índice único parcial `uq_registrations_batch_participant_confirmed` impedindo duas inscrições `CONFIRMED` para o mesmo participante no mesmo lote.

### Hardening de Produção, Headers e Infraestrutura
- **Fail-fast em produção (`ProdSecurityValidator`):** com `SPRING_PROFILES_ACTIVE=prod`, a aplicação recusa subir se `JWT_SECRET` for o segredo padrão de dev, contiver `change-me` ou tiver menos de 32 bytes (256 bits), ou se `APP_CORS_ALLOWED_ORIGINS` estiver vazio ou contiver `*`.
- **Swagger/OpenAPI restrito em produção:** desabilitado por padrão em `prod` (`APP_OPENAPI_ENABLED=false`).
- **Healthcheck mínimo:** `GET /api/health` responde apenas `{"status":"UP"}`, sem expor banco ou metadados internos.
- **Cabeçalhos HTTP de segurança:**
  - **Backend:** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Strict-Transport-Security` (1 ano + subdomínios), `Cache-Control` e `Permissions-Policy: camera=(), microphone=(), geolocation=()`.
  - **Frontend (Vercel / Netlify):** `Content-Security-Policy` restritiva, `Strict-Transport-Security` com `preload`, `X-Permitted-Cross-Domain-Policies: none`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin` e `Permissions-Policy: camera=(self), microphone=(), geolocation=()`.
- **Operação resiliente e container seguro:** `graceful shutdown` (20s), páginas de erro Whitelabel e mensagens internas desabilitadas, limite de payload de `2MB`, container Docker multi-stage com usuário não-root e `exec java` (propagação correta de `SIGTERM`).
- **CI endurecido (GitHub Actions):** `permissions: contents: read` e etapa obrigatória `npm audit --omit=dev --audit-level=high`.

---

## Modelo de Dados e Migrations

O schema é versionado exclusivamente pelo **Flyway** (`ddl-auto: validate` no Hibernate):

| Migration | Responsabilidade |
| --- | --- |
| `V1__init.sql` | Criação das 6 tabelas (`users`, `events`, `batches`, `registrations`, `check_ins`, `event_staff`), `CHECK` constraints de domínio, `sold_count <= capacity`, `ends_at > starts_at` e unicidade de e-mail, `qr_token` e `check_ins.registration_id`. |
| `V2__security_hardening.sql` | Adição de `users.token_version` (`BIGINT NOT NULL DEFAULT 0`, `CHECK >= 0`) para revogação de JWT e índice único parcial `uq_registrations_batch_participant_confirmed` para `(batch_id, participant_id)` onde `status = 'CONFIRMED'`. |

| Tabela | Descrição |
| --- | --- |
| `users` | Contas de usuário (`PARTICIPANT`, `ORGANIZER`, `STAFF`), `password_hash` (BCrypt) e `token_version`. |
| `events` | Eventos criados por organizadores (`DRAFT`, `PUBLISHED`, `CANCELLED`), datas UTC e banner validado. |
| `batches` | Lotes de ingressos por evento com `capacity`, `sold_count`, `price_cents` e período de vendas. |
| `registrations` | Inscrições vinculadas ao lote e participante, com `qr_token` criptográfico (`GTL-...`) e status. |
| `check_ins` | Registros únicos de entrada (`UNIQUE(registration_id)`), horário e operador responsável. |
| `event_staff` | Vínculo N:N entre eventos e membros de portaria (`STAFF`). |

---

## Stack Tecnológica

| Camada | Tecnologias |
| --- | --- |
| **Backend** | Java 21 (Records, Sealed Classes, Pattern Matching), Spring Boot 3.5, Spring Web, Data JPA, Security + JWT (JJWT 0.12), Validation, Mail (`@Async`), Flyway, PostgreSQL 16, Google ZXing 3.5, OpenPDF 2.4, Springdoc OpenAPI 2.8 |
| **Frontend** | Angular 20 (Standalone Components, Signals, Lazy Routes), Tailwind CSS v4, Lucide Angular, Reactive Forms, Functional `HttpInterceptorFn` & `CanActivateFn`, `html5-qrcode`, Chart.js + `ng2-charts` |
| **Segurança** | JWT HS256 com `jti` + revogação via `token_version`, BCrypt (custo 12), `RateLimitFilter`, `ProdSecurityValidator`, `@SafeHttpUrl`, CSP, HSTS, CORS estrito, `Permissions-Policy` |
| **Qualidade & CI** | JUnit 5, Mockito, MockMvc (`@WebMvcTest`), Testcontainers (PostgreSQL 16), JaCoCo (gate ≥ 80% de cobertura de linhas nos serviços), `npm audit`, GitHub Actions |
| **Deploy** | Docker multi-stage (Maven + Eclipse Temurin 21 JRE Alpine, non-root), Render / Railway, Vercel / Netlify, Supabase PostgreSQL |

---

## Estrutura do Repositório

```text
Gately/
├── backend/
│   ├── src/main/java/com/gately/api/
│   │   ├── application/         # DTOs, eventos pós-commit, serviços e validação (@SafeHttpUrl)
│   │   ├── config/              # SecurityConfig, ProdSecurityValidator, Async, OpenAPI e Properties
│   │   ├── domain/              # Entidades JPA, enums, exceções seladas e resultados
│   │   ├── infra/               # Repositórios JPA, JwtService, filtros de auth/rate limit
│   │   └── web/                 # Controllers REST e GlobalExceptionHandler
│   ├── src/main/resources/
│   │   ├── db/migration/        # Flyway V1__init.sql e V2__security_hardening.sql
│   │   └── application*.yml     # Configurações base, dev e prod
│   ├── src/test/                # Testes unitários, @WebMvcTest e E2E com Testcontainers
│   ├── Dockerfile               # Build multi-stage não-root com healthcheck em /api/health
│   └── pom.xml
├── frontend/
│   ├── src/app/
│   │   ├── core/                # AuthService, interceptor JWT, guards, serviços HTTP, UI e utils
│   │   └── features/            # Login, registro, catálogo, detalhes, ingressos, painel e scanner
│   ├── src/environments/        # URLs da API para dev e prod
│   ├── vercel.json              # SPA fallback + headers (CSP, HSTS, camera=(self))
│   └── netlify.toml             # SPA fallback + headers equivalentes para Netlify
├── .github/workflows/ci.yml     # Pipeline CI (Maven verify + npm audit + Angular build)
├── docker-compose.yml           # PostgreSQL 16 e Mailpit (profile mail)
├── render.yaml                  # Blueprint de deploy para Render
├── .env.example                 # Modelo de variáveis de ambiente
└── README.md
```

---

## Documentação da API (Endpoints e Swagger UI)

- **Local (perfil `dev`):** `http://localhost:8080/swagger-ui.html` *(ou na porta definida em `PORT`)*
- **Produção:** desabilitada por padrão (`APP_OPENAPI_ENABLED=false`) para reduzir superfície de ataque.

| Módulo | Método e Rota | Perfil / Acesso |
| --- | --- | --- |
| Health | `GET /api/health` | Público |
| Auth | `POST /api/auth/register`, `POST /api/auth/login` | Público (com rate limit) |
| Auth | `GET /api/auth/me`, `POST /api/auth/logout`, `POST /api/auth/change-password` | Autenticado |
| Eventos | `GET /api/events`, `GET /api/events/{id}` | Público |
| Eventos | `POST /api/events`, `PUT /api/events/{id}`, `DELETE /api/events/{id}`, `POST /api/events/{id}/publish`, `GET /api/organizer/events` | `ORGANIZER` |
| Lotes | `POST /api/events/{eventId}/batches`, `PUT /api/batches/{id}` | `ORGANIZER` |
| Inscrições | `POST /api/batches/{id}/register`, `GET /api/me/registrations` | `PARTICIPANT` |
| QR & PDF | `GET /api/registrations/{id}/qrcode` | `PARTICIPANT` / `ORGANIZER` |
| Certificado | `GET /api/registrations/{id}/certificate` | `PARTICIPANT` |
| Portaria | `POST /api/check-in` *(com rate limit)*, `GET /api/check-in/events` | `STAFF` / `ORGANIZER` |
| Dashboard | `GET /api/events/{id}/metrics` | `ORGANIZER` |
| Equipe | `GET /api/events/{id}/staff`, `POST /api/events/{id}/staff`, `DELETE /api/events/{id}/staff/{userId}` | `ORGANIZER` |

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
Para testar o recebimento de e-mails com QR Code localmente em `http://localhost:8025`:
```bash
docker compose --profile mail up -d
```
> **Dica (conflito de porta):** se você já tiver um PostgreSQL local ocupando a porta `5432`, defina `POSTGRES_PORT=5433` ao subir o Docker Compose (ex. PowerShell: `$env:POSTGRES_PORT="5433"; docker compose --profile mail up -d`) e aponte `DB_URL=jdbc:postgresql://localhost:5433/gately` no backend.

### 2. Executar o Backend (Spring Boot 3)

**Linux / macOS:**
```bash
cd backend
./mvnw spring-boot:run
```

**Windows (PowerShell):**
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
A API inicia em `http://localhost:8080` aplicando automaticamente as migrations Flyway (`V1__init.sql` e `V2__security_hardening.sql`). Se a porta `8080` já estiver ocupada na sua máquina, defina a variável `PORT` (ex.: `$env:PORT="8081"`) e ajuste `apiUrl` em `frontend/src/environments/environment.ts`.

### 3. Executar o Frontend (Angular 20)
```bash
cd frontend
npm install
npm start
```
Acesse `http://localhost:4200`.

### 4. Executar Testes, Cobertura (JaCoCo) e Build
**Backend:**
```bash
cd backend
./mvnw verify
```
Executa testes unitários, validações de segurança (`SafeHttpUrlValidatorTest`, `RateLimitFilterTest`, `ProdSecurityValidatorTest`), testes `@WebMvcTest`, teste E2E de concorrência e revogação de JWT com Testcontainers (quando Docker estiver ativo) e verifica o gate mínimo de **80% de cobertura de linhas** em `com.gately.api.application.service`. Relatório HTML em `backend/target/site/jacoco/index.html`.

**Frontend:**
```bash
cd frontend
npm run build
```

---

## Guia de Deploy em Produção

### 1. Banco de Dados — Supabase (PostgreSQL)
1. Crie um projeto no [Supabase](https://supabase.com).
2. Copie a connection string JDBC (Session Pooler ou Direct com `sslmode=require`):
   ```text
   jdbc:postgresql://<host>.supabase.com:5432/postgres?sslmode=require
   ```
3. As migrations Flyway (`V1` e `V2`) serão aplicadas automaticamente no primeiro boot do backend.

### 2. Backend — Render ou Railway (Docker Multi-stage)
- **Render:** conecte o repositório usando [`render.yaml`](render.yaml) e preencha as variáveis secretas (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS`, `MAIL_*`). O healthcheck já aponta para `/api/health`.
- **Railway:** crie um serviço apontando para `backend/` (usa automaticamente [`backend/Dockerfile`](backend/Dockerfile) e [`backend/railway.json`](backend/railway.json)).
- **Docker local:**
  ```bash
  docker build -t gately-api ./backend
  docker run -p 8080:8080 --env-file .env gately-api
  ```

### 3. Frontend — Vercel ou Netlify
1. Atualize `apiUrl` em [`frontend/src/environments/environment.prod.ts`](frontend/src/environments/environment.prod.ts) com a URL HTTPS da API em produção.
2. **Vercel:** importe o repositório definindo Root Directory como `frontend` (usa [`frontend/vercel.json`](frontend/vercel.json)).
3. **Netlify:** importe o repositório definindo Base Directory como `frontend` (usa [`frontend/netlify.toml`](frontend/netlify.toml)).
4. Configure `APP_CORS_ALLOWED_ORIGINS` no backend com o domínio exato publicado do frontend (ex.: `https://gately.vercel.app`).

### Principais Variáveis de Ambiente

| Variável | Obrigatória em Prod | Descrição |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Sim (`prod`) | Ativa o perfil endurecido e o `ProdSecurityValidator`. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Sim | Credenciais JDBC do PostgreSQL (com `sslmode=require`). |
| `JWT_SECRET` | Sim | Chave aleatória forte com no mínimo 32 bytes (256 bits). |
| `APP_CORS_ALLOWED_ORIGINS` | Sim | Lista explícita de domínios permitidos (sem `*`). |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | Sim | Configuração SMTP para envio assíncrono dos ingressos. |
| `BCRYPT_STRENGTH` | Não (padrão `12`) | Fator de custo do hash BCrypt (faixa aceita: `10`–`15`). |
| `APP_OPENAPI_ENABLED` | Não (`false` em prod) | Habilita/desabilita Swagger UI e `/v3/api-docs`. |
| `APP_RATE_LIMIT_TRUST_PROXY_HEADERS` | Não (`true` em prod) | Habilita leitura de `X-Forwarded-For` atrás de proxy reverso confiável. |

---

## Direitos Autorais e Propriedade Intelectual

**Copyright © 2026 Malu Roma (`mlrfs.dev@gmail.com`). Todos os direitos reservados.**

Todo o conteúdo deste repositório — incluindo, sem limitação, o código-fonte (backend e frontend), arquitetura de software, modelagem de banco de dados, migrations, mecanismos de segurança, identidade visual, layout, documentação, scripts de automação e a marca **Gately** — é de propriedade exclusiva de **Malu Roma**.

É estritamente **proibida** a cópia, reprodução, modificação, distribuição, publicação, sublicenciamento, engenharia reversa ou utilização comercial, total ou parcial, deste projeto ou de qualquer um de seus componentes sem autorização prévia e expressa por escrito da titular dos direitos autorais.
