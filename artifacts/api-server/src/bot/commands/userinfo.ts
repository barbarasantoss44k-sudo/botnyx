import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
  GuildMember,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("userinfo")
  .setDescription("Mostra informações de um usuário")
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Usuário a consultar"),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const targetMember = interaction.options.getMember("usuário");
  const member =
    targetMember instanceof GuildMember ? targetMember : interaction.member;

  const user = member.user;
  const roles = member.roles.cache
    .filter((r) => r.id !== interaction.guildId)
    .map((r) => `<@&${r.id}>`)
    .join(", ") || "Nenhum";

  const embed = new EmbedBuilder()
    .setColor(member.displayColor || 0x5865f2)
    .setTitle(`👤 ${user.tag}`)
    .setThumbnail(user.displayAvatarURL({ size: 256 }))
    .addFields(
      { name: "🆔 ID", value: user.id, inline: true },
      { name: "📅 Conta criada", value: `<t:${Math.floor(user.createdTimestamp / 1000)}:R>`, inline: true },
      {
        name: "📥 Entrou no servidor",
        value: member.joinedTimestamp
          ? `<t:${Math.floor(member.joinedTimestamp / 1000)}:R>`
          : "Desconhecido",
        inline: true,
      },
      { name: "🎭 Apelido", value: member.nickname ?? "Nenhum", inline: true },
      { name: "🤖 Bot", value: user.bot ? "Sim" : "Não", inline: true },
      { name: `📋 Cargos (${member.roles.cache.size - 1})`, value: roles.slice(0, 1024) },
    )
    .setFooter({ text: `Solicitado por ${interaction.user.tag}` })
    .setTimestamp();

  return interaction.reply({ embeds: [embed] });
}
