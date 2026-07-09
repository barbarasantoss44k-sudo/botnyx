package br.com.botnyx.commands.pontos;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Comando /nyxmensagens — mostra quantas mensagens um membro enviou no servidor.
 */
public class NyxMensagens implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxmensagens", "Mostra quantas mensagens um membro possui.")
                .addOption(OptionType.USER, "usuário", "O membro a consultar (padrão: você).", false)
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        User alvo = evento.getOption("usuário") != null
                ? evento.getOption("usuário").getAsUser()
                : evento.getUser();

        String guildId = evento.getGuild().getId();

        String sql = "SELECT mensagens FROM pontos WHERE user_id = ? AND guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, alvo.getId());
            stmt.setString(2, guildId);
            ResultSet rs = stmt.executeQuery();

            long mensagens = rs.next() ? rs.getLong("mensagens") : 0L;

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setAuthor(alvo.getAsTag(), null, alvo.getEffectiveAvatarUrl())
                    .setTitle("💬 Contagem de Mensagens")
                    .setDescription(alvo.getAsMention() + " enviou **" + mensagens + "** mensagem(ns) neste servidor.")
                    .setFooter("Botnyx • Pontos são concedidos automaticamente por mensagens");

            evento.replyEmbeds(embed.build()).queue();

        } catch (SQLException e) {
            evento.reply("❌ Erro ao buscar dados. Tente novamente.").setEphemeral(true).queue();
        }
    }
}
