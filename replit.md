# Botnyx

Bot de Discord com comandos de moderação, utilidade e diversão, construído com discord.js v14 e Node.js.

## Run & Operate

- `pnpm --filter @workspace/api-server run dev` — inicia o servidor e o bot Discord
- `pnpm run typecheck` — verifica tipos em todos os pacotes

## Stack

- pnpm workspaces, Node.js 24, TypeScript 5.9
- API: Express 5
- Discord: discord.js v14
- Build: esbuild (ESM bundle)

## Where things live

- `artifacts/api-server/src/bot/` — código do bot Discord
- `artifacts/api-server/src/bot/commands/` — comandos slash individuais
- `artifacts/api-server/src/bot/index.ts` — cliente Discord, carregamento de comandos
- `artifacts/api-server/src/bot/deploy-commands.ts` — registro dos slash commands na API do Discord

## Comandos disponíveis

### Moderação
- `/ban` — Bane um membro
- `/kick` — Expulsa um membro
- `/timeout` — Silencia temporariamente
- `/clear` — Apaga mensagens em massa

### Utilidade
- `/ping` — Latência do bot
- `/userinfo` — Info de um usuário
- `/serverinfo` — Info do servidor
- `/avatar` — Ver avatar de alguém
- `/help` — Lista de comandos

### Diversão
- `/8ball` — Bola mágica
- `/roll` — Rolar dados (ex: 2d6)
- `/coinflip` — Cara ou coroa

## Architecture decisions

- Bot inicia junto com o servidor Express no mesmo processo (`src/index.ts`)
- Comandos slash são registrados globalmente via Discord REST API na inicialização
- Todos os comandos de moderação usam `interaction.inCachedGuild()` para evitar crashes em DMs
- Intent `MessageContent` removido (privilegiado e desnecessário para slash commands)

## User preferences

_Populate as you build._

## Gotchas

- O bot precisa das permissões corretas no servidor Discord (Administrator ou permissões específicas por comando)
- O cargo do bot deve estar acima dos cargos dos usuários que ele vai moderar
- Comandos slash globais podem levar até 1 hora para aparecer em novos servidores após o primeiro registro
