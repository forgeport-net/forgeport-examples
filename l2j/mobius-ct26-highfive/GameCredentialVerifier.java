package org.l2jmobius.gameserver.portal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Base64;

import org.l2jmobius.commons.database.DatabaseFactory;

/**
 * Verify the Mobius SHA-1/Base64 password and account status, mirroring
 * loginserver LoginController#retriveAccountInfo.
 */
final class GameCredentialVerifier
{
	private GameCredentialVerifier()
	{
	}

	static String verify(String accountName, String password) throws Exception
	{
		final String storedHash;
		final int accessLevel;
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT password, accessLevel FROM accounts WHERE login = ?"))
		{
			ps.setString(1, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				if (!rs.next())
				{
					return "NO_SUCH_ACCOUNT";
				}
				storedHash = rs.getString("password");
				accessLevel = rs.getInt("accessLevel");
			}
		}

		if (accessLevel < 0)
		{
			return "ACCOUNT_DISABLED";
		}

		return hash(password).equals(storedHash) ? "VALID" : "INVALID_CREDENTIALS";
	}

	static String hash(String password) throws Exception
	{
		final MessageDigest md = MessageDigest.getInstance("SHA");
		return Base64.getEncoder().encodeToString(md.digest(password.getBytes(StandardCharsets.UTF_8)));
	}
}
