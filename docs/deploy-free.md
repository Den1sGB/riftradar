# Deploy gratuito: Render + Neon + Upstash + Vercel

Stack de custo zero, sem cartão de crédito:

| Peça | Serviço | Plano |
| :--- | :--- | :--- |
| Backend (Docker) | [Render](https://render.com) | Free (512 MB; dorme após 15 min sem tráfego, ~50 s para acordar) |
| PostgreSQL | [Neon](https://neon.tech) | Free |
| Redis (rate limit/cache) | [Upstash](https://upstash.com) | Free (TLS obrigatório → `REDIS_SSL=true`) |
| Frontend | [Vercel](https://vercel.com) | Hobby |

## 1. Banco (Neon)
1. Crie um projeto. Em **Connection Details**, escolha a string **Java/JDBC** (ou monte):
   `DB_URL=jdbc:postgresql://<host>/<database>?sslmode=require`
2. Anote `DB_USERNAME` e `DB_PASSWORD`.

## 2. Redis (Upstash)
1. Crie um banco Redis (região mais próxima do backend).
2. Anote **Endpoint** (`REDIS_HOST`), **Port** (`6379`) e **Password** (`REDIS_PASSWORD`).

## 3. Backend (Render)
1. **New → Blueprint** e selecione este repositório. O [render.yaml](../render.yaml) já define o serviço, o healthcheck `/readyz`, a geração do `JWT_SECRET` e os ajustes de memória da JVM.
2. Preencha as variáveis pedidas (`DB_*`, `REDIS_HOST`, `REDIS_PASSWORD`, `CORS_ALLOWED_ORIGINS`).
3. Depois do deploy, teste `https://<seu-backend>.onrender.com/readyz`.

### Dados reais da Riot
1. Entre em [developer.riotgames.com](https://developer.riotgames.com) e copie a **Development API Key** (expira a cada 24h). Para um portfólio permanente, registre um **Personal API Key** em *Register Product* (não expira, mas passa por aprovação).
2. No Render → **Environment**: `RIOT_GATEWAY_MODE=http` e `RIOT_API_KEY=<sua chave>`. Salve e espere o redeploy.
3. Chave expirada aparece como `502 riot_auth_error`: gere outra e atualize a variável.

## 4. Frontend (Vercel)
Igual ao [guia do Railway](deploy-railway.md#passo-a-passo-frontend-na-vercel--custo-0), usando a URL do Render em `VITE_API_BASE_URL`.
Depois, atualize `CORS_ALLOWED_ORIGINS` no Render com a URL final da Vercel.

## Observações
- A porta privada `9091` (actuator/métricas) não é exposta pelo Render.
- O Render free usa um proxy próprio: se o rate limit tratar todos os usuários como o mesmo IP, ajuste `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES`.
