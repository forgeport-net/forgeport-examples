package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLIntegrityConstraintViolationException;

import org.l2jmobius.commons.database.DatabaseFactory;

/**
 * Validate, hash, and insert a new game account. The account name arrives
 * already lower-cased and capped at 14 characters by the portal.
 */
final class GameAccountCreator
{
	private GameAccountCreator()
	{
	}

	static String create(String accountName, String password) throws Exception
	{
		if ((accountName == null) || !accountName.matches("^[a-z0-9]{4,14}$"))
		{
			return "INVALID_NAME";
		}

		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("INSERT INTO accounts (login, password) VALUES (?, ?)"))
		{
			ps.setString(1, accountName);
			ps.setString(2, GameCredentialVerifier.hash(password));
			ps.executeUpdate();
			return "CREATED";
		}
		catch (SQLIntegrityConstraintViolationException e)
		{
			// Two players can claim the same name between check and insert;
			// the duplicate key is ALREADY_EXISTS, not a fault.
			return "ALREADY_EXISTS";
		}
	}
}
