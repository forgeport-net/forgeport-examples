package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

import net.sf.l2j.commons.crypt.BCrypt;
import net.sf.l2j.commons.pool.ConnectionPool;

/**
 * Creates a game login on demand for the portal's self-service registration,
 * without retaining or logging the supplied password. The account is inserted
 * with a fresh BCrypt hash exactly as the login server would store it, so the
 * player can log into the game client immediately.
 */
public final class GameAccountCreator
{
	/** aCis logins are lower-cased alphanumerics; the gateway already lower-cases. */
	private static final Pattern VALID_LOGIN = Pattern.compile("^[a-z0-9]{4,45}$");
	private static final String SELECT_ACCOUNT = "SELECT login FROM accounts WHERE login = ?";
	private static final String INSERT_ACCOUNT = "INSERT INTO accounts (login, password) VALUES (?, ?)";

	public static String create(String accountName, String password) throws Exception
	{
		if (accountName == null || !VALID_LOGIN.matcher(accountName).matches())
			return "INVALID_NAME";

		try (Connection con = ConnectionPool.getConnection())
		{
			try (PreparedStatement check = con.prepareStatement(SELECT_ACCOUNT))
			{
				check.setString(1, accountName);
				try (ResultSet rs = check.executeQuery())
				{
					if (rs.next())
						return "ALREADY_EXISTS";
				}
			}

			try (PreparedStatement insert = con.prepareStatement(INSERT_ACCOUNT))
			{
				insert.setString(1, accountName);
				insert.setString(2, BCrypt.hashPw(password));
				insert.executeUpdate();
				return "CREATED";
			}
			catch (SQLException e)
			{
				// login is the primary key: a concurrent create lands here as a
				// duplicate-key violation, which is the same outcome as ALREADY_EXISTS.
				if (isDuplicateKey(e))
					return "ALREADY_EXISTS";
				throw e;
			}
		}
	}

	private static boolean isDuplicateKey(SQLException e)
	{
		return "23000".equals(e.getSQLState()) || e.getErrorCode() == 1062;
	}

	private GameAccountCreator()
	{
	}
}
