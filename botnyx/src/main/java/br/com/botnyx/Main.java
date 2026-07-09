package br.com.botnyx;

import br.com.botnyx.commands.config.NyxBoasVindas;
import br.com.botnyx.database.DatabaseManager;
import br.com.botnyx.listeners.AutoRoleListener;
import br.com.botnyx.listeners.BotaoListener;
import br.com.botnyx.listeners.ComandoListener;
import br.com.botnyx.listeners.MensagemListener;
import br.com.botnyx.managers.ComandoManager;
import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.MemberCachePolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Classe principal do Botnyx.
 * Inicializa o bot, o banco de dados e registra todos os comandos.
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        // Carrega o arquivo .env (se existir) — em Replit as variáveis já estão no ambiente
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();

        // Lê o token do ambiente ou do .env
        String token = System.getenv("DISCORD_TOKEN");
        if (token == null || token.isBlank()) {
            token = dotenv.get("DISCORD_TOKEN", null);
        }
        if (token == null || token.isBlank()) {
            log.error("Token do Discord não encontrado! Configure DISCORD_TOKEN no ambiente ou no arquivo .env");
            System.exit(1);
        }

        // Inicializa o banco de dados SQLite
        log.info("Inicializando banco de dados...");
        DatabaseManager.inicializar();

        // Cria o gerenciador de comandos e registra todos os comandos
        ComandoManager gerenciador = new ComandoManager();

        // Constrói o cliente JDA com as permissões necessárias
        JDA jda = JDABuilder.createDefault(token)
                .enableIntents(
                        GatewayIntent.GUILD_MEMBERS,   // Necessário para eventos de membros e moderação
                        GatewayIntent.GUILD_MESSAGES   // Necessário para contar mensagens (não requer conteúdo)
                )
                .setMemberCachePolicy(MemberCachePolicy.ONLINE) // Cacheia apenas membros online (menor memória)
                .addEventListeners(
                        new ComandoListener(gerenciador),     // Listener de slash commands
                        new BotaoListener(),                   // Listener de botões
                        new MensagemListener(),                // Listener de mensagens (pontos)
                        new NyxBoasVindas(),                   // Listener de boas-vindas (GuildMemberJoin)
                        new AutoRoleListener()                 // Listener de auto role (GuildMemberJoin)
                )
                .setStatus(OnlineStatus.ONLINE)
                .setActivity(Activity.watching("use /nyxajuda"))
                .build();

        // Aguarda o bot estar pronto
        jda.awaitReady();

        // Registra todos os slash commands globalmente
        log.info("Registrando slash commands...");
        gerenciador.registrarComandos(jda);

        log.info("✅ Botnyx está online! Logado como: {}", jda.getSelfUser().getAsTag());
    }
}
