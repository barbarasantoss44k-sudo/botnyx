package br.com.botnyx.listeners;

import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Listener que contabiliza mensagens e distribui pontos automaticamente.
 * Cada mensagem enviada em um servidor concede pontos ao autor.
 */
public class MensagemListener extends ListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(MensagemListener.class);

    /** Pontos concedidos por mensagem (configurável via variável de ambiente) */
    private static final int PONTOS_POR_MENSAGEM;

    static {
        String env = System.getenv("PONTOS_POR_MENSAGEM");
        int valor = 1;
        if (env != null) {
            try { valor = Integer.parseInt(env); } catch (NumberFormatException ignored) {}
        }
        PONTOS_POR_MENSAGEM = valor;
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent evento) {
        // Ignora bots e mensagens fora de servidores
        if (evento.getAuthor().isBot()) return;
        if (!evento.isFromGuild()) return;

        String userId  = evento.getAuthor().getId();
        String guildId = evento.getGuild().getId();

        // Atualiza pontos e contagem de mensagens no banco de dados
        String sql = """
            INSERT INTO pontos (user_id, guild_id, pontos, mensagens)
            VALUES (?, ?, ?, 1)
            ON CONFLICT(user_id, guild_id) DO UPDATE SET
                pontos    = pontos    + excluded.pontos,
                mensagens = mensagens + 1
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, userId);
            stmt.setString(2, guildId);
            stmt.setInt(3, PONTOS_POR_MENSAGEM);
            stmt.executeUpdate();

        } catch (SQLException e) {
            log.error("Erro ao registrar mensagem de {}: {}", evento.getAuthor().getAsTag(), e.getMessage());
        }
    }
}
