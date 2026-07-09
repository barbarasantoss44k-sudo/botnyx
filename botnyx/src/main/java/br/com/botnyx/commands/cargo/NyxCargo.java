package br.com.botnyx.commands.cargo;

import br.com.botnyx.commands.IComando;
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

/**
 * Comando /nyxcargo criar — cria um cargo personalizado e o atribui ao usuário.
 * Útil como recompensa após compra na lojinha.
 */
public class NyxCargo implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxCargo.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxcargo", "Gerencia cargos personalizados.")
                .addSubcommands(
                        new SubcommandData("criar", "Cria um cargo personalizado e o atribui a um membro.")
                                .addOption(OptionType.STRING, "nome",
                                        "Nome do cargo a ser criado.", true)
                                .addOption(OptionType.USER, "membro",
                                        "Membro que receberá o cargo (padrão: você).", false)
                                .addOption(OptionType.STRING, "cor",
                                        "Cor do cargo em hexadecimal (ex: #FF5733).", false)
                )
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MANAGE_ROLES))
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String sub = evento.getSubcommandName();
        if ("criar".equals(sub)) criar(evento);
    }

    private void criar(SlashCommandInteractionEvent evento) {
        String nome = evento.getOption("nome").getAsString();

        // Destino do cargo: membro especificado ou o executor
        var membroOpt = evento.getOption("membro");
        var alvo = membroOpt != null
                ? evento.getGuild().getMember(membroOpt.getAsUser())
                : evento.getMember();

        if (alvo == null) {
            evento.reply("❌ Membro não encontrado.").setEphemeral(true).queue();
            return;
        }

        // Cor opcional
        Color corCargo = Color.WHITE;
        var corOpt = evento.getOption("cor");
        if (corOpt != null) {
            try {
                corCargo = Color.decode(corOpt.getAsString());
            } catch (NumberFormatException e) {
                evento.reply("❌ Cor inválida. Use o formato hexadecimal: `#FF5733`.")
                        .setEphemeral(true).queue();
                return;
            }
        }

        final Color corFinal = corCargo;
        final var alvoFinal  = alvo;

        evento.deferReply().queue(hook ->
                evento.getGuild().createRole()
                        .setName(nome)
                        .setColor(corFinal)
                        .setMentionable(false)
                        .queue(cargo -> {
                            // Atribui o cargo ao membro
                            evento.getGuild().addRoleToMember(alvoFinal, cargo).queue(
                                    ok -> hook.sendMessageEmbeds(new EmbedBuilder()
                                            .setColor(corFinal)
                                            .setTitle("🎭 Cargo Criado")
                                            .setDescription("O cargo " + cargo.getAsMention()
                                                    + " foi criado e atribuído a "
                                                    + alvoFinal.getAsMention() + "!")
                                            .addField("Nome", nome, true)
                                            .addField("Cor",  corFinal.equals(Color.WHITE) ? "Padrão" : ("#" + Integer.toHexString(corFinal.getRGB()).substring(2).toUpperCase()), true)
                                            .build()).queue(),
                                    err -> {
                                        log.error("Falha ao atribuir cargo: {}", err.getMessage());
                                        hook.sendMessage("⚠️ Cargo criado, mas não foi possível atribuí-lo. Verifique as permissões.").queue();
                                    }
                            );
                        }, err -> {
                            log.error("Falha ao criar cargo: {}", err.getMessage());
                            hook.sendMessage("❌ Não foi possível criar o cargo. Verifique se o bot tem permissão de **Gerenciar Cargos**.").queue();
                        })
        );
    }
}
