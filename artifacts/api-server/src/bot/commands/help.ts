import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("help")
  .setDescription("Lista todos os comandos do Botnyx");

export async function execute(interaction: ChatInputCommandInteraction) {
  const embed = new EmbedBuilder()
    .setColor(0x5865f2)
    .setTitle("🤖 Botnyx — Comandos")
    .setThumbnail(interaction.client.user?.displayAvatarURL() ?? null)
    .addFields(
      {
        name: "🛡️ Moderação",
        value: [
          "`/ban` — Bane um membro",
          "`/kick` — Expulsa um membro",
          "`/timeout` — Silencia temporariamente",
          "`/clear` — Apaga mensagens",
        ].join("\n"),
      },
      {
        name: "🔧 Utilidade",
        value: [
          "`/ping` — Latência do bot",
          "`/userinfo` — Info de um usuário",
          "`/serverinfo` — Info do servidor",
          "`/avatar` — Ver avatar de alguém",
          "`/help` — Esta mensagem",
        ].join("\n"),
      },
      {
        name: "🎮 Diversão",
        value: [
          "`/8ball` — Bola mágica",
          "`/roll` — Rolar dados",
          "`/coinflip` — Cara ou coroa",
        ].join("\n"),
      },
    )
    .setFooter({ text: "Botnyx • Use os comandos com /" })
    .setTimestamp();

  return interaction.reply({ embeds: [embed], ephemeral: true });
}
