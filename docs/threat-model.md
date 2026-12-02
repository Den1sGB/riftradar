# Threat Model — RiftRadar

Modelo de ameaças enxuto (STRIDE) cobrindo riscos de **código, infraestrutura e negócio**.

## 1. Ativos Críticos
- **`RIOT_API_KEY`**: chave externa sujeita a revogação e rate limits rígidos da Riot Games.
- **`JWT_SECRET` & `refresh_tokens`**: controle de sessão e identidade dos usuários.
- **Cota da Riot API & Recursos de Banco/Cache**: disponibilidade do serviço contra abuso.
- **Dados do Usuário (`users`, `watchlist_entries`, `match_notes`)**: privacidade e isolamento por conta.

## 2. Ameaças e Mitigações Implementadas

| Categoria | Ameaça | Mitigação no RiftRadar |
| :--- | :--- | :--- |
| **Information Disclosure** | Vazamento da `RIOT_API_KEY` no frontend ou Git | Chave fica apenas no backend via env var (`HttpRiotGateway`); `.env` no `.gitignore`; header `X-Riot-Token` nunca exposto em logs ou respostas. |
| **Denial of Service / Cota** | Bot esgotar cota da Riot API ou derrubar login | `RateLimitFilter` com script Lua no Redis por IP e escopo (`/auth`, `/summoners`, `/api`), cache Redis + PostgreSQL, cooldown de 30s em `?refresh=true` e **orçamento global de saída** para a Riot API (`RIOT_OUTBOUND_RPM`) que devolve 503 antes de estourar a cota da chave. |
| **Spoofing** | Forjar `X-Forwarded-For` para escapar do rate limit | O IP vem de `request.getRemoteAddr()`, resolvido pelo `RemoteIpValve` do Tomcat (`forward-headers-strategy: native`), que só aceita o header vindo de proxies internos confiáveis. Coberto por `SecurityIntegrationIT`. |
| **Information Disclosure** | Enumerar e-mails cadastrados pelo tempo de resposta do login | Para e-mail inexistente o `AuthService` roda o BCrypt contra um hash descartável, igualando o tempo de resposta. |
| **Broken Access Control (IDOR)** | Usuário A ler, editar ou deletar Watchlist/Notas do Usuário B | Todas as queries de escrita/leitura filtram por `(id, userId)` extraído do `Jwt.subject` (`WatchlistService`). |
| **Session Hijacking / Replay** | Reuso de Refresh Token roubado | Refresh tokens são armazenados apenas como hash SHA-256 (`refresh_tokens.token_hash`). Ao detectar reuso de token já revogado, `AuthService.refresh` revoga **todas** as sessões ativas do usuário. A busca usa lock pessimista na linha, então dois refresh simultâneos com o mesmo token não podem ambos vencer. |
| **SSRF / Path Injection** | Manipular `{platform}` na URL para redirecionar chamadas Riot | `RiotRegion.fromPlatform()` valida contra uma allowlist estrita de regiões antes de montar o host da Riot API. |
| **Privilege Escalation em Container** | Container comprometido rodar como `root` | Ambos os `Dockerfile` rodam com usuário não-privilegiado (`riftradar` / `nginx-unprivileged`). |
| **Observability Exposure** | Expor `/actuator/metrics` ou `/actuator/env` na internet | O actuator roda numa **porta de gerenciamento separada (9091)** que nunca é publicada; na porta pública só `/livez` e `/readyz` respondem e o resto de `/actuator/**` exige `ROLE_ADMIN`. |
| **Supply Chain** | Dependência ou imagem base com CVE conhecida | Trivy reprova o CI com CVE HIGH/CRITICAL que já tenha correção, imagens de runtime rodam `apk upgrade`, Dependabot abre PRs semanais (Maven, npm, Docker, Actions) e CodeQL analisa Java e TypeScript. |
| **XSS / Clickjacking** | Injeção de script ou embutir o app num iframe | React escapa saída por padrão; CSP restritiva no Nginx (`default-src 'self'`, imagens só do Data Dragon, `frame-ancestors 'none'`, `object-src 'none'`). |

## 3. Riscos Aceitos / Próximos Passos
- O refresh token fica em `sessionStorage` (some ao fechar a aba). Migrar para cookie `HttpOnly; Secure; SameSite=Strict` reduziria o impacto de um XSS, mas exige backend e frontend no mesmo site.
- Rate limit e cache **falham abertos** se o Redis cair: prioriza disponibilidade em vez de proteção total.
- Não há papel `ADMIN` atribuível pela API, de propósito; operações administrativas usam a porta privada.
