package org.l2jmobius.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.l2jmobius.commons.database.DatabaseFactory;

import com.eclipsesource.json.JsonArray;

/**
 * Query account characters and map them to protocol JSON.
 */
final class CharacterLister
{
	private CharacterLister()
	{
	}

	static JsonArray list(String accountName) throws Exception
	{
		final JsonArray result = new JsonArray();
		try (Connection con = DatabaseFactory.getConnection();
			PreparedStatement ps = con.prepareStatement("SELECT " + CharacterRows.SELECT_COLUMNS + " FROM " + CharacterRows.FROM_JOIN + " WHERE c.account_name = ? ORDER BY c.level DESC LIMIT 30"))
		{
			ps.setString(1, accountName);
			try (ResultSet rs = ps.executeQuery())
			{
				while (rs.next())
				{
					result.add(CharacterRows.toJson(rs));
				}
			}
		}
		return result;
	}
}
