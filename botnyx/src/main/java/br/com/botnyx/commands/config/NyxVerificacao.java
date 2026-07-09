package br.com.botnyx.commands.config;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Comando /nyxverificacao criar — cria um painel de verificação no estilo Carl-bot.
 * Quando o usuário clica no botão, recebe automaticamente o cargo configurado.
 */
public class NyxVerificacao implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxVerificacao.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxverificacao", "Gerencia o sistema de verificação.")
                .addSubcommands(
                        new SubcommandData("criar", "Cria um painel de verificação no canal especificado.")
                                .addOption(OptionType.CHANNEL, "canal",
                                        "Canal onde o painel será enviado.", true)
                                .addOption(OptionType.ROLE, "cargo",
                                        "Cargo entregue ao usuário ao se verificar.", true)
                                .addOption(OptionType.STRING, "titulo",
                                        "Título do embed (padrão: Verificação).", false)
                                .addOption(OptionType.STRING, "descricao",
                                        "Descrição do embed.", false)
                                .addOption(OptionType.STRING, "emoji",
                                        "Emoji do botão de verificação (padrão: ✅).", false)
                )
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String sub = evento.getSubcommandName();
        if ("criar".equals(sub)) criar(evento);
    }

    private void criar(SlashCommandInteractionEvent evento) {
        var canalOpt = evento.getOption("canal");
        var cargoOpt = evento.getOption("cargo");
        if (canalOpt == null || cargoOpt == null) return;

        var destino = canalOpt.getAsChannel();
        if (destino.getType() != ChannelType.TEXT) {
            evento.reply("❌ O canal precisa ser um canal de texto.").setEphemeral(true).queue();
            return;
        }

        var cargo       = cargoOpt.getAsRole();
        String titulo   = evento.getOption("titulo")    != null ? evento.getOption("titulo").getAsString()    : "✅ Verificação";
        String desc     = evento.getOption("descricao") != null ? evento.getOption("descricao").getAsString() : "Clique no botão abaixo para se verificar e ter acesso ao servidor.";
        String emoji    = evento.getOption("emoji")     != null ? evento.getOption("emoji").getAsString()     : "✅";
        String guildId  = evento.getGuild().getId();
        String canalId  = destino.getId();
        String cargoId  = cargo.getId();

        // Monta o embed de verificação
        EmbedBuilder embed = new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle(titulo)
                .setDescription(desc)
                .addField("Cargo concedido", cargo.getAsMention(), true)
                .setFooter("Botnyx • Verificação");

        Button btnVerificar = Button.success("verificar", emoji + " Verificar");

        // Envia o painel para o canal de destino
        destino.asTextChannel().sendMessageEmbeds(embed.build())
                .addActionRow(btnVerificar)
                .queue(mensagem -> {
                    // Salva a configuração no banco
                    String sql = """
                        INSERT INTO verificacao (guild_id, canal_id, cargo_id, emoji, titulo, descricao, mensagem_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(guild_id) DO UPDATE SET
                            canal_id    = excluded.canal_id,
                            cargo_id    = excluded.cargo_id,
                            emoji       = excluded.emoji,
                            titulo      = excluded.titulo,
                            descricao   = excluded.descricao,
                            mensagem_id = excluded.mensagem_id
                    """;

                    try (Connection conn = DatabaseManager.conectar();
                         PreparedStatement stmt = conn.prepareStatement(sql)) {

                        stmt.setString(1, guildId);
                        stmt.setString(2, canalId);
                        stmt.setString(3, cargoId);
                        stmt.setString(4, emoji);
                        stmt.setString(5, titulo);
                        stmt.setString(6, desc);
                        stmt.setString(7, mensagem.getId());
                        stmt.executeUpdate();

                        evento.replyEmbeds(new EmbedBuilder()
                                .setColor(new Color(0, 204, 100))
                                .setTitle("✅ Verificação Criada")
                                .setDescription("Painel de verificação enviado em " + destino.getAsMention() + ".\n"
                                        + "Cargo a ser entregue: " + cargo.getAsMention())
                                .build()).setEphemeral(true).queue();

                    } catch (SQLException e) {
                        log.error("Erro ao salvar verificação: {}", e.getMessage(), e);
                        evento.reply("❌ Painel enviado, mas houve erro ao salvar no banco.").setEphemeral(true).queue();
                    }
                }, err -> evento.reply("❌ Não consegui enviar o painel. Verifique as permissões do bot no canal.")
                        .setEphemeral(true).queue());
    }
}
