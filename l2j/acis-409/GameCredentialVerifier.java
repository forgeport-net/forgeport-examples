package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.crypt.BCrypt;
import net.sf.l2j.commons.pool.ConnectionPool;

/** Verifies a game login without retaining or logging the supplied password. */
public final class GameCredentialVerifier
{
	private static final String SELECT_ACCOUNT = "SELECT password, access_level FROM accounts WHERE login = ?";

	public static String verify(String accountName, String password) throws Exception
	{
		try (Connection con = ConnectionPool.getConnection(); PreparedStatement ps = con.prepareStatement(SELECT_ACCOUNT))
		{
			ps.setString(1, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				if (!rs.next())
					return "INVALID_CREDENTIALS";
				if (rs.getInt("access_level") < 0)
					return "ACCOUNT_DISABLED";
				return BCrypt.checkPw(password, rs.getString("password")) ? "VALID" : "INVALID_CREDENTIALS";
			}
		}
	}

	private GameCredentialVerifier()
	{
	}
}
