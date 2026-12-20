# Gately — Plataforma de Gestão de Eventos e Check-in com QR Code

Plataforma full-stack para organizadores, participantes e equipes de portaria (`STAFF`), focada em:

- **Zero overbooking** em lotes limitados (lock pessimista `PESSIMISTIC_WRITE` no PostgreSQL);
- **Check-in instantâneo e idempotente** via QR Code (`UNIQUE` em `check_ins.registration_id`);
- **Envio assíncrono de ingressos** com QR Code PNG anexado (`@Async` sem bloquear a resposta HTTP);
- **Gestão centralizada** de eventos, lotes, equipe de portaria, dashboard analítico e certificados em PDF.

## Stack Tecnológica

- **Backend:** Java 21, Spring Boot 3.5, Spring Security + JWT, Spring Data JPA, Flyway, PostgreSQL 16, Springdoc OpenAPI (Swagger UI), JUnit 5 + Mockito.
- **Frontend (Fase 4):** Angular Standalone + Signals, Tailwind CSS, Lucide Angular, `html5-qrcode`, Chart.js + `ng2-charts`.

## Status das Fases

- [x] **Fase 1 — Fundação do Backend:** Maven Wrapper, Docker Compose (PostgreSQL 16), Flyway `V1__init.sql`, autenticação JWT stateless, Swagger UI e testes automatizados.
- [x] **Fase 2 — Regras de Negócio Core:** Eventos, lotes, inscrição com lock pessimista, QR Code ZXing, e-mail assíncrono, check-in, certificados PDF, métricas e staff.
- [x] **Fase 3 — Qualidade:** Cobertura de testes das regras críticas, JaCoCo e integração com Testcontainers.
- [ ] **Fase 4 — Frontend Angular:** Telas, guards, interceptor HTTP, dashboard Chart.js e scanner de portaria.
- [ ] **Fase 5 — Deploy e Portfólio:** Dockerfile multi-stage, CI/CD, Supabase + Render/Railway + Vercel e documentação final.

## Como Rodar Localmente

### Pré-requisitos
- **Java 21** (JDK 21 configurado em `JAVA_HOME`)
- **Docker** e Docker Compose (para PostgreSQL local)

### 1. Subir o PostgreSQL com Docker Compose
```bash
docker compose up -d
```

*(Opcional)* Para subir também o Mailpit local de e-mails (`http://localhost:8025`):
```bash
docker compose --profile mail up -d
```

### 2. Executar o Backend (Spring Boot 3)
No Linux/macOS:
```bash
cd backend
./mvnw spring-boot:run
```

No Windows (PowerShell):
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

### 3. Acessar a Documentação Swagger UI
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

### 4. Rodar os Testes Automatizados
```powershell
cd backend
.\mvnw.cmd test
```

## Variáveis de Ambiente

Consulte o arquivo [`.env.example`](.env.example) para todas as variáveis configuráveis (`DB_URL`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `APP_CORS_ALLOWED_ORIGINS`, SMTP etc.).