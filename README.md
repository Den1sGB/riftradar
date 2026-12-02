# RiftRadar

[![CI](https://github.com/Den1sGB/riftradar/actions/workflows/ci.yml/badge.svg)](https://github.com/Den1sGB/riftradar/actions/workflows/ci.yml) [![CodeQL](https://github.com/Den1sGB/riftradar/actions/workflows/codeql.yml/badge.svg)](https://github.com/Den1sGB/riftradar/actions/workflows/codeql.yml)

Sistema **end-to-end** de analytics para **League of Legends**: busca de invocadores, histórico de partidas, cálculo de **Tilt Index**, Watchlist privada e notas táticas pós-jogo.

## Arquitetura & Stack

- **Backend:** Java 21 + Spring Boot 4.1 + Spring Security (JWT OAuth2 Resource Server) + Flyway + PostgreSQL 16 + Redis 7
- **Frontend:** React 19 + TypeScript + Vite + Vitest
- **Infraestrutura & Segurança:** Docker multi-stage (non-root), Docker Compose, Nginx headers CSP/XSS, Caddy TLS, GitHub Actions CI + Trivy, rate limiting distribuído via Lua no Redis, rotação de refresh token com detecção de replay e proteção anti-IDOR.

## Destaques de Segurança

- Refresh token opaco guardado só como hash SHA-256, com rotação, lock contra corrida e detecção de replay (revoga todas as sessões).
- Rate limit distribuído (Lua no Redis) por IP real do cliente, imune a `X-Forwarded-For` forjado, e orçamento global de chamadas à Riot API para proteger a chave.
- Anti-IDOR: toda query de Watchlist/Notas filtra por `userId` do JWT (coberto por teste de integração).
- Actuator/Prometheus numa porta privada; na porta pública só `/livez` e `/readyz`.
- Containers non-root, CSP restritiva, Trivy + CodeQL + Dependabot no CI.

## Rodando Localmente

### Via Docker Compose (recomendado)
```bash
cp .env.example .env
docker compose up -d --build
```
Acesse `http://localhost:3000`.

### Rodando Testes Manualmente
- **Backend (unitários):**
  ```bash
  cd backend
  ./mvnw test
  ```
- **Backend (integração completa com PostgreSQL + Redis via Testcontainers — requer Docker ativo):**
  ```bash
  cd backend
  ./mvnw verify
  ```
- **Frontend:**
  ```bash
  cd frontend
  npm ci
  npm run typecheck
  npm test
  npm run build
  ```

## Documentação Adicional
- [Threat Model (Segurança do Negócio)](docs/threat-model.md)
- [Runbook Operacional](docs/runbook.md)
- [Deploy gratuito (Render + Neon + Upstash + Vercel)](docs/deploy-free.md)
- [Deploy no Railway](docs/deploy-railway.md)
- [Política de Segurança](SECURITY.md)
