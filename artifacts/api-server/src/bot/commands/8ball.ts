import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

const respostas = [
  // Positivas
  { text: "Com certeza!", color: 0x00ff00 },
  { text: "Definitivamente sim.", color: 0x00ff00 },
  { text: "Sem dúvida.", color: 0x00ff00 },
  { text: "Pode contar com isso.", color: 0x00ff00 },
  { text: "Sim, absolutamente.", color: 0x00ff00 },
  { text: "Tudo indica que sim.", color: 0x00ff00 },
  { text: "As perspectivas são boas.", color: 0x00ff00 },
  // Neutras
  { text: "Resposta confusa, tente novamente.", color: 0xffcc00 },
  { text: "Pergunte novamente mais tarde.", color: 0xffcc00 },
  { text: "Melhor não te dizer agora.", color: 0xffcc00 },
  { text: "Não consigo prever agora.", color: 0xffcc00 },
  { text: "Concentre-se e pergunte novamente.", color: 0xffcc00 },
  // Negativas
  { text: "Não conte com isso.", color: 0xff0000 },
  { text: "Minha resposta é não.", color: 0xff0000 },
  { text: "Minhas fontes dizem não.", color: 0xff0000 },
  { text: "As perspectivas não são boas.", color: 0xff0000 },
  { text: "Muito duvidoso.", color: 0xff0000 },
];

export const data = new SlashCommandBuilder()
  .setName("8ball")
  .setDescription("Faça uma pergunta à bola mágica")
  .addStringOption((opt) =>
    opt.setName("pergunta").setDescription("Sua pergunta").setRequired(true),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  const pergunta = interaction.options.getString("pergunta", true);
  const resposta = respostas[Math.floor(Math.random() * respostas.length)];

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(resposta.color)
        .setTitle("🎱 Bola Mágica")
        .addFields(
          { name: "❓ Pergunta", value: pergunta },
          { name: "🔮 Resposta", value: resposta.text },
        )
        .setFooter({ text: `Perguntado por ${interaction.user.tag}` }),
    ],
  });
}
