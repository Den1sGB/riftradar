# Deploy no Railway — RiftRadar

Guia passo a passo para publicar o **RiftRadar** no Railway mantendo **custo mínimo** (\$5/mês de crédito gratuito no plano Hobby/Trial).

## Arquitetura no Railway
1. **PostgreSQL** (plugin oficial Railway)
2. **Redis** (plugin oficial Railway)
3. **Backend (`backend/`)** usando [railway.json](../backend/railway.json) + `backend/Dockerfile`
4. **Frontend (`frontend/`)** — você pode hospedar gratuitamente na **Vercel / Cloudflare Pages** (custo \$0) apontando `VITE_API_BASE_URL` para a URL do backend no Railway, ou como serviço estático no próprio Railway.

## Passo a Passo (Backend + Bancos)

1. Acesse [railway.app](https://railway.app) e crie um **New Project** -> **Deploy from GitHub repo** -> selecione `Den1sGB/riftradar`.
2. Nas configurações do serviço do repo, defina **Root Directory** = `backend`.
3. No mesmo projeto, clique em **+ New** -> **Database** -> **Add PostgreSQL** e **Add Redis**.
4. Na aba **Variables** do serviço `backend`, configure:
   - `DB_URL`: `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}`
   - `DB_USERNAME`: `${{Postgres.PGUSER}}`
   - `DB_PASSWORD`: `${{Postgres.PGPASSWORD}}`
   - `REDIS_HOST`: `${{Redis.REDISHOST}}`
   - `REDIS_PORT`: `${{Redis.REDISPORT}}`
   - `REDIS_PASSWORD`: `${{Redis.REDISPASSWORD}}`
   - `JWT_SECRET`: gere uma string aleatória de 64+ caracteres
   - `RIOT_GATEWAY_MODE`: `mock` (ou `http` se tiver `RIOT_API_KEY`)
   - `CORS_ALLOWED_ORIGINS`: URL final do frontend (ex.: `https://riftradar.vercel.app`)
   - `RIOT_OUTBOUND_RPM` (opcional): orçamento global de chamadas à Riot por minuto. Padrão `50`, seguro para chave de desenvolvimento (100 req / 2 min).
5. Faça o deploy e valide `https://<seu-backend>.up.railway.app/readyz` (o healthcheck do Railway já usa esse caminho).
6. **Não** exponha a porta `9091` (actuator/Prometheus). Ela fica só na rede privada do Railway.
7. **IP real do cliente (rate limit):** o backend só confia no `X-Forwarded-For` vindo de proxies com IP interno (10/8, 172.16/12, 192.168/16, 100.64/10, loopback). Se os logs mostrarem todo mundo com o mesmo IP do proxy do Railway, defina `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` com uma regex para o IP do proxy.

## Passo a Passo (Frontend na Vercel — Custo \$0)

O arquivo [frontend/vercel.json](../frontend/vercel.json) já está configurado com *rewrite* para `/index.html`, garantindo que rotas do React Router (como `/watchlist`) funcionem ao atualizar a página.

1. Acesse [vercel.com](https://vercel.com) -> **Add New Project** -> importe `Den1sGB/riftradar` (via GitHub).
2. Configure:
   - **Root Directory:** `frontend`
   - **Framework Preset:** `Vite`
   - **Build Command:** `npm run build`
   - **Output Directory:** `dist`
3. Em **Environment Variables**, adicione:
   - `VITE_API_BASE_URL` = `https://<seu-backend>.up.railway.app` (sem barra no final).
4. Clique em **Deploy**.
5. Depois que a Vercel gerar a URL final (ex.: `https://riftradar.vercel.app`), volte no Railway -> **Variables** do `backend` e atualize:
   - `CORS_ALLOWED_ORIGINS` = `https://riftradar.vercel.app`
