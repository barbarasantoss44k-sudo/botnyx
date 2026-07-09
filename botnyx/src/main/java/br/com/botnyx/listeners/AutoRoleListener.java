package br.com.botnyx.listeners;

import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Listener responsável pelo Auto Role.
 * Atribui automaticamente um cargo configurado a todo novo membro que entra no servidor.
 *
 * Verificações de segurança:
 *  - Bot precisa ter permissão MANAGE_ROLES
 *  - Cargo do bot precisa estar acima do cargo a ser atribuído na hierarquia
 */
public class AutoRoleListener extends ListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(AutoRoleListener.class);

    @Override
    public void onGuildMemberJoin(GuildMemberJoinEvent evento) {
        Guild  guild     = evento.getGuild();
        Member membro    = evento.getMember();
        Member botMembro = guild.getSelfMember();

        String sql = "SELECT cargo_id FROM auto_role WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guild.getId());
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) return; // Sem configuração de auto role neste servidor

            String cargoId = rs.getString("cargo_id");
            Role   cargo   = guild.getRoleById(cargoId);

            if (cargo == null) {
                log.warn("[AutoRole] Cargo {} não encontrado no servidor '{}'. Reconfigure com /nyxautorole configurar.",
                        cargoId, guild.getName());
                return;
            }

            // Verificação 1: bot possui permissão Gerenciar Cargos?
            if (!botMembro.hasPermission(Permission.MANAGE_ROLES)) {
                log.warn("[AutoRole] Bot sem permissão MANAGE_ROLES no servidor '{}'. Verifique as permissões.",
                        guild.getName());
                return;
            }

            // Verificação 2: cargo do bot está acima do cargo a ser atribuído?
            if (!botMembro.canInteract(cargo)) {
                log.warn("[AutoRole] O cargo '{}' está acima do cargo mais alto do bot no servidor '{}'. Ajuste a hierarquia.",
                        cargo.getName(), guild.getName());
                return;
            }

            guild.addRoleToMember(membro, cargo).queue(
                    ok  -> log.info("[AutoRole] Cargo '{}' atribuído a {} no servidor '{}'.",
                            cargo.getName(), membro.getUser().getAsTag(), guild.getName()),
                    err -> log.error("[AutoRole] Falha ao atribuir cargo a {}: {}",
                            membro.getUser().getAsTag(), err.getMessage())
            );

        } catch (SQLException e) {
            log.error("[AutoRole] Erro ao buscar configuração para o servidor '{}': {}", guild.getName(), e.getMessage(), e);
        }
    }
}
