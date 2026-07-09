import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
  PermissionFlagsBits,
  GuildMember,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("timeout")
  .setDescription("Silencia um membro temporariamente")
  .setDefaultMemberPermissions(PermissionFlagsBits.ModerateMembers)
  .setDMPermission(false)
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Usuário a ser silenciado").setRequired(true),
  )
  .addIntegerOption((opt) =>
    opt
      .setName("minutos")
      .setDescription("Duração em minutos (1-40320)")
      .setRequired(true)
      .setMinValue(1)
      .setMaxValue(40320),
  )
  .addStringOption((opt) =>
    opt.setName("motivo").setDescription("Motivo do silenciamento"),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const target = interaction.options.getMember("usuário");
  const minutos = interaction.options.getInteger("minutos", true);
  const motivo = interaction.options.getString("motivo") ?? "Sem motivo informado";

  if (!(target instanceof GuildMember)) {
    return interaction.reply({ content: "❌ Usuário não encontrado no servidor.", ephemeral: true });
  }

  if (!target.moderatable) {
    return interaction.reply({ content: "❌ Não consigo silenciar este usuário. Verifique se meu cargo está acima do dele.", ephemeral: true });
  }

  if (target.id === interaction.user.id) {
    return interaction.reply({ content: "❌ Você não pode se silenciar.", ephemeral: true });
  }

  await target.timeout(minutos * 60 * 1000, `${interaction.user.tag}: ${motivo}`);

  const duracao =
    minutos < 60
      ? `${minutos} minuto(s)`
      : minutos < 1440
      ? `${Math.round(minutos / 60)} hora(s)`
      : `${Math.round(minutos / 1440)} dia(s)`;

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0xffcc00)
        .setTitle("🔇 Usuário Silenciado")
        .addFields(
          { name: "Usuário", value: `${target.user.tag}`, inline: true },
          { name: "Duração", value: duracao, inline: true },
          { name: "Motivo", value: motivo, inline: true },
          { name: "Por", value: `${interaction.user.tag}`, inline: true },
        )
        .setTimestamp(),
    ],
  });
}
