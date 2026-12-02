# Runbook Operacional — RiftRadar

## 1. Subir Stack Completa em Docker

```bash
cp .env.example .env
# Edite .env com senhas fortes e JWT_SECRET aleatório (64+ caracteres)
docker compose up -d --build
```

- Frontend: `http://localhost:3000`
- Backend Health (readiness, inclui banco): `http://localhost:8080/readyz` · liveness: `/livez`
- Com Prometheus: `docker compose --profile observability up -d` → `http://localhost:9090`
- Métricas e demais endpoints do actuator ficam na porta privada `9091` do backend, acessível só pela rede interna do Compose (o Prometheus coleta `backend:9091/actuator/prometheus`).

## 2. Alternar entre Modo Mock e Riot API Real

- **Modo estudo / offline / CI (`RIOT_GATEWAY_MODE=mock`):** gera invocadores e partidas determinísticas sem precisar de chave da Riot.
- **Modo produção/live (`RIOT_GATEWAY_MODE=http`):** gere uma Development API Key no Riot Developer Portal e atualize `RIOT_API_KEY` no `.env`:

```bash
docker compose up -d --no-deps backend
```

## 3. Backup e Restore do PostgreSQL

```bash
# Backup
docker compose exec -T postgres pg_dump -U riftradar riftradar > backup_$(date +%F).sql

# Restore
cat backup_2026-11-25.sql | docker compose exec -T postgres psql -U riftradar riftradar
```

## 4. Rotação de Segredos (`JWT_SECRET`)

1. Gere novo segredo (`openssl rand -hex 32`).
2. Atualize `JWT_SECRET` no `.env` e reinicie o `backend`.
3. Usuários reautenticarão automaticamente no próximo acesso expirado.

## 5. Respostas a Incidentes Comuns

| Sintoma | Causa provável | Ação |
| :--- | :--- | :--- |
| `503 riot_budget_exhausted` | Orçamento global de chamadas à Riot (`RIOT_OUTBOUND_RPM`) esgotado | Normal em picos; some em até 1 min. Se for constante, revise o tráfego ou peça chave de produção à Riot. |
| `502 riot_auth_error` | `RIOT_API_KEY` expirada (chaves de dev duram 24h) ou revogada | Gere nova chave no Riot Developer Portal, atualize a env var e reinicie o backend. |
| `429 rate_limit_exceeded` para todos os usuários | Backend vê o IP do proxy em vez do IP do cliente | Ajuste `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` (ver deploy-railway.md). |
| Logs `Refresh token replay detected` | Refresh token reutilizado: possível roubo de sessão | Sessões do usuário já foram revogadas automaticamente; investigue o `correlationId` nos logs. |
| `/readyz` retorna 503 | Banco indisponível | Verifique o PostgreSQL (`docker compose ps`, painel do Railway). Redis fora do ar não derruba a API (rate limit e cache falham abertos). |
