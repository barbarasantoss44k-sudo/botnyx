package br.com.botnyx.commands.ajuda;

import br.com.botnyx.commands.IComando;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.awt.*;

/**
 * Comando /nyxajuda — lista todos os comandos disponíveis.
 */
public class NyxAjuda implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxajuda", "Mostra todos os comandos do Botnyx.");
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        EmbedBuilder embed = new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle("🤖 Botnyx — Lista de Comandos")
                .setThumbnail(evento.getJDA().getSelfUser().getEffectiveAvatarUrl())
                .addField("📋 Geral",
                        "`/nyxajuda` — Lista de comandos\n" +
                        "`/nyxpainel` — Painel detalhado\n" +
                        "`/nyxping` — Latência do bot",
                        false)
                .addField("🛡️ Moderação",
                        "`/nyxlimpar` — Apaga mensagens do canal",
                        false)
                .addField("⚙️ Configuração",
                        "`/nyxboasvindas configurar` — Configura boas-vindas\n" +
                        "`/nyxboasvindas editar` — Edita boas-vindas\n" +
                        "`/nyxverificacao criar` — Cria painel de verificação\n" +
                        "`/nyxticket configurar` — Configura sistema de tickets\n" +
                        "`/nyxticket abrir` — Envia painel de tickets\n" +
                        "`/nyxticket editar` — Edita configuração de tickets",
                        false)
                .addField("⭐ Pontos",
                        "`/nyxpontos ver` — Vê seus pontos\n" +
                        "`/nyxpontos adicionar` — Adiciona pontos\n" +
                        "`/nyxpontos remover` — Remove pontos\n" +
                        "`/nyxmensagens` — Total de mensagens",
                        false)
                .addField("🛒 Lojinha",
                        "`/nyxlojinha criar` — Cria a loja\n" +
                        "`/nyxlojinha adicionar` — Adiciona produto\n" +
                        "`/nyxlojinha remover` — Remove produto\n" +
                        "`/nyxcomprar` — Compra um item\n" +
                        "`/nyxcargo criar` — Cria cargo personalizado",
                        false)
                .setFooter("Botnyx • Use /nyxpainel para mais detalhes");

        evento.replyEmbeds(embed.build()).setEphemeral(true).queue();
    }
}
