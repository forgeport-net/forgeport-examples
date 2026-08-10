package net.sf.l2j.gameserver.portal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import net.sf.l2j.commons.pool.ConnectionPool;

import net.sf.l2j.gameserver.model.World;
import net.sf.l2j.gameserver.model.actor.Player;
import net.sf.l2j.gameserver.skills.L2Skill;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * What a character already knows, so the portal can decline to sell a level it holds rather than
 * take the money and refuse at delivery.
 * <p>
 * A live character answers from memory and everyone else from the database: a skill learned this
 * session is not written back until the character is saved, and selling it in the meantime is the
 * exact purchase this query exists to prevent.
 * <p>
 * Only the active class. {@code character_skills} keeps a row per class index, so answering with
 * all of them would refuse a skill the player genuinely cannot use on the class they are playing.
 */
public final class CharacterSkillLister
{
	// characters has no class-index column: the active index is 0 on the base class, otherwise the
	// class_index of the character_subclasses row matching the current classid.
	private static final String SELECT_SKILLS = "SELECT s.skill_id, s.skill_level FROM character_skills s JOIN characters c ON c.obj_Id = s.char_obj_id LEFT JOIN character_subclasses sub ON sub.char_obj_id = c.obj_Id AND sub.class_id = c.classid WHERE s.char_obj_id = ? AND c.account_name = ? AND s.class_index = CASE WHEN c.classid = c.base_class THEN 0 ELSE COALESCE(sub.class_index, 0) END";
	private static final String SELECT_OWNER = "SELECT 1 FROM characters WHERE obj_Id = ? AND account_name = ?";

	/**
	 * @param accountName : The account that must own the character.
	 * @param characterId : The character to inspect.
	 * @return the skills array, or null when that account does not own that character. Null and
	 *         empty are different answers: a fresh character knows nothing, and saying so is not
	 *         the same as saying the character is not there.
	 * @throws Exception on database failure; the caller reports FAILED to the gateway.
	 */
	public static JsonArray list(String accountName, int characterId) throws Exception
	{
		final Player online = World.getInstance().getPlayer(characterId);
		if (online != null && accountName.equalsIgnoreCase(online.getAccountName()))
		{
			final JsonArray skills = new JsonArray();
			for (L2Skill skill : online.getSkills().values())
				skills.add(entry(skill.getId(), skill.getLevel()));

			return skills;
		}

		try (Connection con = ConnectionPool.getConnection())
		{
			final JsonArray skills = new JsonArray();
			boolean owned = false;
			try (PreparedStatement ps = con.prepareStatement(SELECT_SKILLS))
			{
				ps.setInt(1, characterId);
				ps.setString(2, accountName);
				try (ResultSet rs = ps.executeQuery())
				{
					while (rs.next())
					{
						owned = true;
						skills.add(entry(rs.getInt("skill_id"), rs.getInt("skill_level")));
					}
				}
			}
			if (owned)
				return skills;

			try (PreparedStatement ps = con.prepareStatement(SELECT_OWNER))
			{
				ps.setInt(1, characterId);
				ps.setString(2, accountName);
				try (ResultSet rs = ps.executeQuery())
				{
					return rs.next() ? skills : null;
				}
			}
		}
	}

	private static JsonObject entry(int skillId, int level)
	{
		return new JsonObject().add("skillId", skillId).add("level", level);
	}

	private CharacterSkillLister()
	{
	}
}
