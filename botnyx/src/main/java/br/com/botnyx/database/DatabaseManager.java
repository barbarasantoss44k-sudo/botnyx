package br.com.botnyx.database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Gerenciador do banco de dados SQLite.
 * Responsável por criar a conexão e inicializar as tabelas.
 */
public class DatabaseManager {

    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);
    private static final String URL = "jdbc:sqlite:botnyx.db";

    /** Retorna uma nova conexão com o banco de dados. */
    public static Connection conectar() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    /**
     * Inicializa o banco de dados criando todas as tabelas necessárias,
     * caso ainda não existam.
     */
    public static void inicializar() {
        try (Connection conn = conectar(); Statement stmt = conn.createStatement()) {

            // Ativa suporte a chaves estrangeiras
            stmt.execute("PRAGMA foreign_keys = ON");

            // ── Tabela de pontos e mensagens dos usuários ──────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS pontos (
                    user_id     TEXT NOT NULL,
                    guild_id    TEXT NOT NULL,
                    pontos      INTEGER NOT NULL DEFAULT 0,
                    mensagens   INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (user_id, guild_id)
                )
            """);

            // ── Tabela de produtos da lojinha ──────────────────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS loja_produtos (
                    id          INTEGER PRIMARY KEY AUTOINCREMENT,
                    guild_id    TEXT NOT NULL,
                    nome        TEXT NOT NULL,
                    descricao   TEXT NOT NULL DEFAULT '',
                    preco       INTEGER NOT NULL DEFAULT 0,
                    tipo        TEXT NOT NULL DEFAULT 'cargo',
                    cargo_id    TEXT
                )
            """);

            // ── Configuração de boas-vindas por servidor ───────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS boas_vindas (
                    guild_id    TEXT PRIMARY KEY,
                    canal_id    TEXT NOT NULL,
                    titulo      TEXT NOT NULL DEFAULT 'Bem-vindo(a)!',
                    descricao   TEXT NOT NULL DEFAULT 'Olá {membro}, seja bem-vindo(a) ao {servidor}!',
                    cor         TEXT NOT NULL DEFAULT '#5865F2',
                    imagem      TEXT,
                    mensagem    TEXT,
                    cargo_id    TEXT
                )
            """);

            // ── Configuração de verificação por servidor ───────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS verificacao (
                    guild_id        TEXT PRIMARY KEY,
                    canal_id        TEXT NOT NULL,
                    cargo_id        TEXT NOT NULL,
                    emoji           TEXT NOT NULL DEFAULT '✅',
                    titulo          TEXT NOT NULL DEFAULT 'Verificação',
                    descricao       TEXT NOT NULL DEFAULT 'Clique no botão abaixo para se verificar.',
                    mensagem_id     TEXT
                )
            """);

            // ── Configuração de tickets por servidor ───────────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS tickets_config (
                    guild_id        TEXT PRIMARY KEY,
                    categoria_id    TEXT,
                    cargo_equipe_id TEXT,
                    titulo          TEXT NOT NULL DEFAULT 'Suporte',
                    descricao       TEXT NOT NULL DEFAULT 'Clique no botão abaixo para abrir um ticket.',
                    cor             TEXT NOT NULL DEFAULT '#5865F2',
                    emoji           TEXT NOT NULL DEFAULT '🎫',
                    canal_painel_id TEXT
                )
            """);

            // ── Registro de tickets abertos ────────────────────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS tickets_abertos (
                    canal_id    TEXT PRIMARY KEY,
                    guild_id    TEXT NOT NULL,
                    user_id     TEXT NOT NULL,
                    criado_em   INTEGER NOT NULL
                )
            """);

            // ── Configuração de auto role por servidor ─────────────────────────────
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS auto_role (
                    guild_id    TEXT PRIMARY KEY,
                    cargo_id    TEXT NOT NULL
                )
            """);

            // ── Migração: adiciona colunas novas à tabela verificacao ──────────────
            // SQLite não suporta IF NOT EXISTS em ALTER TABLE; usamos try-catch por coluna
            executarMigracao(conn, "ALTER TABLE verificacao ADD COLUMN cargo_inicial_id TEXT");
            executarMigracao(conn, "ALTER TABLE verificacao ADD COLUMN canal_logs_id TEXT");

            log.info("Banco de dados inicializado com sucesso.");

        } catch (SQLException e) {
            log.error("Erro ao inicializar o banco de dados: {}", e.getMessage(), e);
            System.exit(1);
        }
    }

    /**
     * Executa uma instrução DDL de migração (ex.: ALTER TABLE ADD COLUMN).
     * Ignora silenciosamente o erro "duplicate column name" caso a coluna já exista,
     * pois o SQLite não suporta IF NOT EXISTS em ALTER TABLE.
     */
    private static void executarMigracao(Connection conn, String sql) {
        try (var stmt = conn.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            // SQLite retorna código 1 (SQLITE_ERROR) e mensagem "duplicate column name: X"
            // quando a coluna já existe — isso é esperado em re-inicializações; ignorar silenciosamente.
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            boolean jaExiste = msg.contains("duplicate column name")  // SQLite JDBC (xerial)
                            || msg.contains("already exists");         // variante menos comum
            if (!jaExiste) {
                log.warn("Migração não aplicada: [{}] — {}", sql, e.getMessage());
            }
        }
    }
}
