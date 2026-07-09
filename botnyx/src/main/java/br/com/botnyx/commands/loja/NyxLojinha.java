package br.com.botnyx.commands.loja;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Comandos da lojinha:
 *   /nyxlojinha criar    — inicializa a loja no servidor
 *   /nyxlojinha adicionar — adiciona um produto
 *   /nyxlojinha remover   — remove um produto pelo nome
 */
public class NyxLojinha implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxLojinha.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxlojinha", "Gerencia a lojinha de pontos.")
                .addSubcommands(
                        new SubcommandData("criar",
                                "Inicializa a lojinha neste servidor e exibe os produtos cadastrados."),

                        new SubcommandData("adicionar", "Adiciona um produto à loja.")
                                .addOption(OptionType.STRING,  "nome",      "Nome do produto.",             true)
                                .addOption(OptionType.INTEGER, "preco",     "Preço em pontos.",             true)
                                .addOption(OptionType.ROLE,    "cargo",     "Cargo concedido ao comprar.",  true)
                                .addOption(OptionType.STRING,  "descricao", "Descrição do produto.",        false),

                        new SubcommandData("remover", "Remove um produto da loja pelo nome.")
                                .addOption(OptionType.STRING, "nome", "Nome exato do produto a remover.", true)
                )
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String sub = evento.getSubcommandName();
        if (sub == null) return;
        switch (sub) {
            case "criar"     -> criar(evento);
            case "adicionar" -> adicionar(evento);
            case "remover"   -> remover(evento);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private void criar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();
        String sql = "SELECT * FROM loja_produtos WHERE guild_id = ? ORDER BY preco ASC";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            ResultSet rs = stmt.executeQuery();

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(new Color(255, 204, 0))
                    .setTitle("🏪 Lojinha — " + evento.getGuild().getName())
                    .setFooter("Use /nyxcomprar <nome> para adquirir um item.");

            boolean vazia = true;
            while (rs.next()) {
                vazia = false;
                String nome    = rs.getString("nome");
                String desc    = rs.getString("descricao");
                int preco      = rs.getInt("preco");
                String cargoId = rs.getString("cargo_id");

                String cargoMencao = cargoId != null ? "<@&" + cargoId + ">" : "Sem cargo";
                embed.addField("🏷️ " + nome,
                        (desc != null && !desc.isBlank() ? desc + "\n" : "") +
                        "💰 **" + preco + " pontos** • Cargo: " + cargoMencao,
                        false);
            }

            if (vazia) {
                embed.setDescription("A lojinha ainda não possui produtos.\n" +
                        "Administradores podem adicionar com `/nyxlojinha adicionar`.");
            }

            evento.replyEmbeds(embed.build()).queue();

        } catch (SQLException e) {
            log.error("Erro ao exibir lojinha: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao carregar a loja.").setEphemeral(true).queue();
        }
    }

    private void adicionar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();
        String nome    = evento.getOption("nome").getAsString();
        int preco      = (int) evento.getOption("preco").getAsLong();
        var cargo      = evento.getOption("cargo").getAsRole();
        String desc    = evento.getOption("descricao") != null ? evento.getOption("descricao").getAsString() : "";

        if (preco <= 0) {
            evento.reply("❌ O preço deve ser maior que zero.").setEphemeral(true).queue();
            return;
        }

        String sql = "INSERT INTO loja_produtos (guild_id, nome, descricao, preco, tipo, cargo_id) VALUES (?, ?, ?, ?, 'cargo', ?)";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            stmt.setString(2, nome);
            stmt.setString(3, desc);
            stmt.setInt(4, preco);
            stmt.setString(5, cargo.getId());
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(0, 204, 100))
                    .setTitle("✅ Produto Adicionado")
                    .addField("Nome",  nome, true)
                    .addField("Preço", preco + " pontos", true)
                    .addField("Cargo", cargo.getAsMention(), true)
                    .build()).queue();

        } catch (SQLException e) {
            log.error("Erro ao adicionar produto: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao adicionar o produto.").setEphemeral(true).queue();
        }
    }

    private void remover(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();
        String nome    = evento.getOption("nome").getAsString();

        String sql = "DELETE FROM loja_produtos WHERE guild_id = ? AND LOWER(nome) = LOWER(?)";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            stmt.setString(2, nome);
            int removidos = stmt.executeUpdate();

            if (removidos == 0) {
                evento.reply("❌ Produto \"" + nome + "\" não encontrado na loja.").setEphemeral(true).queue();
            } else {
                evento.replyEmbeds(new EmbedBuilder()
                        .setColor(new Color(220, 50, 50))
                        .setTitle("🗑️ Produto Removido")
                        .setDescription("O produto **" + nome + "** foi removido da lojinha.")
                        .build()).queue();
            }

        } catch (SQLException e) {
            log.error("Erro ao remover produto: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao remover o produto.").setEphemeral(true).queue();
        }
    }
}
