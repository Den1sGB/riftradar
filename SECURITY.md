# Política de Segurança

## Como reportar uma vulnerabilidade

Não abra uma issue pública. Use **Security → Report a vulnerability** neste repositório
(GitHub Private Vulnerability Reporting). Inclua passos para reproduzir e o impacto esperado.

Resposta inicial em até 7 dias. Correções de severidade alta ou crítica têm prioridade.

## Escopo

- API do backend (`backend/`), frontend (`frontend/`) e a infraestrutura descrita em `compose.yaml` e `infra/`.
- Fora do escopo: a própria API da Riot Games e serviços de terceiros (Railway, Vercel).

## Controles existentes

O modelo de ameaças e as mitigações implementadas estão em [docs/threat-model.md](docs/threat-model.md).
