import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("avatar")
  .setDescription("Mostra o avatar de um usuário")
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Usuário a consultar"),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  const user = interaction.options.getUser("usuário") ?? interaction.user;
  const avatarUrl = user.displayAvatarURL({ size: 512, extension: "png" });

  const embed = new EmbedBuilder()
    .setColor(0x5865f2)
    .setTitle(`🖼️ Avatar de ${user.tag}`)
    .setImage(avatarUrl)
    .addFields({ name: "🔗 Link direto", value: `[Clique aqui](${avatarUrl})` });

  return interaction.reply({ embeds: [embed] });
}
