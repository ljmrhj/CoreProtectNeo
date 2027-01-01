package net.coreprotect.database.statement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import net.coreprotect.config.ConfigHandler;
import net.coreprotect.database.Database;
import net.coreprotect.utility.ErrorReporter;

/**
 * The {@code skull} table (head owner / skin), ported from the original {@code SkullStatement}.
 *
 * <p>The original also had a {@code getData(BlockState, query)} helper which restored the head
 * owner/skin during rollback using the Bukkit {@code Skull} block state; that part is not ported
 * yet (NeoForge uses {@code SkullBlockEntity#setOwner(ResolvableProfile)}).
 */
public class SkullStatement {

    private SkullStatement() {
        throw new IllegalStateException("Database class");
    }

    /** Inserts one skull row and returns its row id (or -1). */
    public static int insert(Connection connection, int time, String owner, String skin) {
        int id = -1;
        PreparedStatement preparedStmt = null;
        try {
            String sql = "INSERT INTO " + ConfigHandler.prefix + "skull (time, owner, skin) VALUES (?, ?, ?)";
            if (Database.hasReturningKeys()) {
                preparedStmt = connection.prepareStatement(sql + " RETURNING rowid");
            }
            else {
                preparedStmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            }
            preparedStmt.setInt(1, time);
            preparedStmt.setString(2, owner);
            preparedStmt.setString(3, skin);

            if (Database.hasReturningKeys()) {
                ResultSet resultSet = preparedStmt.executeQuery();
                if (resultSet.next()) {
                    id = resultSet.getInt(1);
                }
                resultSet.close();
            }
            else {
                preparedStmt.executeUpdate();
                ResultSet keys = preparedStmt.getGeneratedKeys();
                if (keys.next()) {
                    id = keys.getInt(1);
                }
                keys.close();
            }
        }
        catch (Exception e) {
            ErrorReporter.report(e);
        }
        finally {
            if (preparedStmt != null) {
                try {
                    preparedStmt.close();
                }
                catch (Exception ignored) {
                    // ignore
                }
            }
        }
        return id;
    }
}
