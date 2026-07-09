package br.com.botnyx.commands.ajuda;

import br.com.botnyx.commands.IComando;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Comando /nyxpainel — exibe um painel completo e detalhado de todos os comandos.
 */
public class NyxPainel implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxpainel", "Exibe o painel detalhado com todos os comandos e descrições.");
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        List<EmbedBuilder> paginas = new ArrayList<>();

        // ── Página 1: Geral e Moderação ────────────────────────────────────────
        paginas.add(new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle("📋 Painel de Comandos — Geral & Moderação")
                .setThumbnail(evento.getJDA().getSelfUser().getEffectiveAvatarUrl())
                .addField("🤖 `/nyxping`",
                        "Mostra a latência do bot e do WebSocket.", false)
                .addField("📋 `/nyxajuda`",
                        "Exibe a lista resumida de todos os comandos.", false)
                .addField("📋 `/nyxpainel`",
                        "Exibe este painel detalhado de comandos.", false)
                .addField("🗑️ `/nyxlimpar <quantidade>`",
                        "Apaga entre 1 e 100 mensagens do canal atual.\n" +
                        "⚠️ Requer permissão de **Gerenciar Mensagens**.", false)
                .setFooter("Botnyx • Página 1/3 — use /nyxajuda para o resumo"));

        // ── Página 2: Configuração ─────────────────────────────────────────────
        paginas.add(new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle("⚙️ Painel de Comandos — Configuração")
                .addField("🎉 `/nyxboasvindas configurar <canal>`",
                        "Configura o canal onde o bot enviará mensagens de boas-vindas para novos membros.", false)
                .addField("✏️ `/nyxboasvindas editar [titulo] [descricao] [cor] [imagem] [mensagem] [cargo]`",
                        "Edita o conteúdo da mensagem de boas-vindas. Todos os campos são opcionais.\n" +
                        "Variáveis disponíveis: `{membro}`, `{servidor}`, `{membros}`.", false)
                .addField("✅ `/nyxverificacao criar <canal> <cargo> [emoji] [titulo] [descricao]`",
                        "Cria um painel de verificação no canal especificado.\n" +
                        "Quando o usuário clicar no botão, recebe o cargo automaticamente.", false)
                .addField("🎫 `/nyxticket configurar [categoria] [cargo_equipe] [titulo] [descricao] [cor] [emoji]`",
                        "Configura o sistema de tickets do servidor.\n" +
                        "⚠️ Requer permissão de **Administrador**.", false)
                .addField("📨 `/nyxticket abrir <canal>`",
                        "Envia o painel de tickets para o canal especificado.", false)
                .addField("✏️ `/nyxticket editar [categoria] [cargo_equipe] [titulo] [descricao] [cor] [emoji]`",
                        "Edita as configurações já salvas do sistema de tickets.", false)
                .setFooter("Botnyx • Página 2/3"));

        // ── Página 3: Pontos e Lojinha ─────────────────────────────────────────
        paginas.add(new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle("⭐ Painel de Comandos — Pontos & Lojinha")
                .addField("💬 `/nyxmensagens [@usuário]`",
                        "Mostra a quantidade total de mensagens enviadas pelo usuário.", false)
                .addField("👁️ `/nyxpontos ver [@usuário]`",
                        "Mostra a quantidade de pontos do usuário.", false)
                .addField("➕ `/nyxpontos adicionar <@usuário> <quantidade>`",
                        "Adiciona pontos para um membro.\n⚠️ Requer permissão de **Administrador**.", false)
                .addField("➖ `/nyxpontos remover <@usuário> <quantidade>`",
                        "Remove pontos de um membro.\n⚠️ Requer permissão de **Administrador**.", false)
                .addField("🏪 `/nyxlojinha criar`",
                        "Inicializa a lojinha no servidor.", false)
                .addField("➕ `/nyxlojinha adicionar <nome> <preco> <@cargo> [descricao]`",
                        "Adiciona um produto à loja.\n⚠️ Requer permissão de **Administrador**.", false)
                .addField("➖ `/nyxlojinha remover <nome>`",
                        "Remove um produto da loja pelo nome.\n⚠️ Requer permissão de **Administrador**.", false)
                .addField("🛒 `/nyxcomprar <nome_do_produto>`",
                        "Compra um item da loja usando seus pontos.", false)
                .addField("🎭 `/nyxcargo criar <nome> [cor]`",
                        "Cria um cargo personalizado para você (após compra na loja).", false)
                .setFooter("Botnyx • Página 3/3 — Sistema de pontos: cada mensagem gera pontos!"));

        // Envia as 3 páginas como embeds separados (resposta visível só para o autor)
        evento.replyEmbeds(
                paginas.get(0).build(),
                paginas.get(1).build(),
                paginas.get(2).build()
        ).setEphemeral(true).queue();
    }
}
