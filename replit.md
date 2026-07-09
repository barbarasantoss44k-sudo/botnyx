# Botnyx

Bot Discord profissional em português (Brasil), construído com **Java + JDA 5**.  
Todos os comandos começam com `/nyx`. Banco de dados SQLite local. 100% em português.

## Executar

- Workflow **"Botnyx — Bot Discord (Java)"** — compila e inicia o bot automaticamente
- Build manual: `cd botnyx && mvn package && java -jar target/botnyx-1.0.0.jar`
- Gerar o `.jar` para hospedagem: `cd botnyx && mvn package` → `botnyx/target/botnyx-1.0.0.jar`

## Stack

- Java 19 (GraalVM) + Apache Maven 3.8
- JDA 5.3.0 — API do Discord para Java
- SQLite via xerial/sqlite-jdbc 3.47
- Logback — sistema de logs
- dotenv-java — leitura do `.env`
- maven-shade-plugin — fat JAR executável

## Estrutura do projeto

```
botnyx/
├── pom.xml                         ← dependências e build
├── .env.example                    ← copie para .env com seu token
├── botnyx.db                       ← banco SQLite (gerado em runtime)
└── src/main/java/br/com/botnyx/
    ├── Main.java                   ← ponto de entrada
    ├── database/DatabaseManager.java
    ├── managers/ComandoManager.java
    ├── listeners/
    │   ├── ComandoListener.java    ← despacha slash commands
    │   ├── BotaoListener.java      ← verificação e tickets
    │   └── MensagemListener.java   ← contador de pontos automático
    └── commands/
        ├── IComando.java           ← interface base
        ├── ajuda/                  ← /nyxajuda, /nyxpainel
        ├── moderacao/              ← /nyxlimpar, /nyxping
        ├── config/                 ← /nyxboasvindas, /nyxverificacao, /nyxticket
        ├── pontos/                 ← /nyxpontos, /nyxmensagens
        ├── loja/                   ← /nyxlojinha, /nyxcomprar
        └── cargo/                  ← /nyxcargo
```

## Comandos disponíveis

| Comando | Descrição |
|---|---|
| `/nyxajuda` | Lista todos os comandos |
| `/nyxpainel` | Painel detalhado (3 páginas) |
| `/nyxping` | Latência do bot |
| `/nyxlimpar <quantidade>` | Apaga mensagens (até 100) |
| `/nyxboasvindas configurar` | Define canal de boas-vindas |
| `/nyxboasvindas editar` | Edita título, descrição, cor, imagem, mensagem, cargo |
| `/nyxverificacao criar` | Painel de verificação estilo Carl-bot |
| `/nyxticket configurar` | Configura sistema de tickets |
| `/nyxticket abrir` | Envia painel de abertura de tickets |
| `/nyxticket editar` | Edita configuração de tickets |
| `/nyxmensagens` | Mostra contagem de mensagens |
| `/nyxpontos ver` | Vê pontos de um membro |
| `/nyxpontos adicionar` | Adiciona pontos (admin) |
| `/nyxpontos remover` | Remove pontos (admin) |
| `/nyxlojinha criar` | Exibe a loja |
| `/nyxlojinha adicionar` | Adiciona produto à loja |
| `/nyxlojinha remover` | Remove produto da loja |
| `/nyxcomprar` | Compra item com pontos |
| `/nyxcargo criar` | Cria cargo personalizado |

## Banco de dados (SQLite)

Tabelas: `pontos`, `loja_produtos`, `boas_vindas`, `verificacao`, `tickets_config`, `tickets_abertos`

## Variáveis de ambiente (Secrets)

- `DISCORD_TOKEN` — token do bot
- `DISCORD_CLIENT_ID` — client ID do aplicativo
- `PONTOS_POR_MENSAGEM` — pontos por mensagem (padrão: 1)

## Permissões necessárias no Discord

O bot precisa das seguintes permissões no servidor:
- Gerenciar Cargos, Gerenciar Canais, Gerenciar Mensagens
- Banir/Expulsar Membros, Moderar Membros
- Ver Canais, Enviar Mensagens, Incorporar Links

## Para hospedar em outro servidor

1. `cd botnyx && mvn package`
2. Copie `target/botnyx-1.0.0.jar` e um arquivo `.env` com o token
3. Execute: `java -jar botnyx-1.0.0.jar`

## User preferences

- Bot 100% em português (Brasil)
- Todos os comandos prefixados com `/nyx`
