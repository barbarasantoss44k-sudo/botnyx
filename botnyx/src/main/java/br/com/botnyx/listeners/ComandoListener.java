package br.com.botnyx.listeners;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.managers.ComandoManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;

/**
 * Listener responsável por capturar e despachar slash commands.
 */
public class ComandoListener extends ListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(ComandoListener.class);
    private final ComandoManager gerenciador;

    public ComandoListener(ComandoManager gerenciador) {
        this.gerenciador = gerenciador;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent evento) {
        // Ignora interações fora de servidores
        if (!evento.isFromGuild()) {
            evento.reply("❌ Este comando só pode ser usado em servidores.")
                    .setEphemeral(true).queue();
            return;
        }

        IComando comando = gerenciador.obter(evento.getName());

        if (comando == null) {
            log.warn("Comando desconhecido recebido: /{}", evento.getName());
            return;
        }

        try {
            log.info("/{} executado por {} no servidor {}",
                    evento.getName(),
                    evento.getUser().getAsTag(),
                    evento.getGuild() != null ? evento.getGuild().getName() : "desconhecido");

            comando.executar(evento);

        } catch (Exception e) {
            log.error("Erro ao executar /{}: {}", evento.getName(), e.getMessage(), e);

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(Color.RED)
                    .setTitle("❌ Erro inesperado")
                    .setDescription("Ocorreu um erro ao executar este comando. Tente novamente mais tarde.");

            if (evento.isAcknowledged()) {
                evento.getHook().sendMessageEmbeds(embed.build()).setEphemeral(true).queue();
            } else {
                evento.replyEmbeds(embed.build()).setEphemeral(true).queue();
            }
        }
    }
}
