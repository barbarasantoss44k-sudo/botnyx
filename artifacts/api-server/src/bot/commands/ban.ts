import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
  PermissionFlagsBits,
  GuildMember,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("ban")
  .setDescription("Bane um membro do servidor")
  .setDefaultMemberPermissions(PermissionFlagsBits.BanMembers)
  .setDMPermission(false)
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Usuário a ser banido").setRequired(true),
  )
  .addStringOption((opt) =>
    opt.setName("motivo").setDescription("Motivo do banimento"),
  )
  .addIntegerOption((opt) =>
    opt
      .setName("dias")
      .setDescription("Dias de mensagens a deletar (0-7)")
      .setMinValue(0)
      .setMaxValue(7),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const target = interaction.options.getMember("usuário");
  const motivo = interaction.options.getString("motivo") ?? "Sem motivo informado";
  const dias = interaction.options.getInteger("dias") ?? 0;

  if (!(target instanceof GuildMember)) {
    return interaction.reply({ content: "❌ Usuário não encontrado no servidor.", ephemeral: true });
  }

  if (!target.bannable) {
    return interaction.reply({ content: "❌ Não consigo banir este usuário. Verifique se meu cargo está acima do dele.", ephemeral: true });
  }

  if (target.id === interaction.user.id) {
    return interaction.reply({ content: "❌ Você não pode banir a si mesmo.", ephemeral: true });
  }

  await target.ban({ deleteMessageSeconds: dias * 86400, reason: `${interaction.user.tag}: ${motivo}` });

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0xff0000)
        .setTitle("🔨 Usuário Banido")
        .addFields(
          { name: "Usuário", value: `${target.user.tag}`, inline: true },
          { name: "Motivo", value: motivo, inline: true },
          { name: "Por", value: `${interaction.user.tag}`, inline: true },
        )
        .setTimestamp(),
    ],
  });
}
