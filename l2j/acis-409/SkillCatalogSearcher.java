package net.sf.l2j.gameserver.portal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.sf.l2j.gameserver.data.SkillTable;
import net.sf.l2j.gameserver.skills.L2Skill;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Answers {@code SEARCH_SKILL_CATALOG} from aCis' in-memory skill table. One
 * result is returned per skill id together with the highest normal level.
 */
public final class SkillCatalogSearcher
{
	public static JsonArray search(String term, int limit)
	{
		final int cap = Math.max(1, Math.min(limit, 50));
		final String needle = term.toLowerCase(Locale.ROOT).trim();
		final Integer idNeedle = parseId(needle);
		final Map<Integer, L2Skill> unique = new HashMap<>();

		for (L2Skill skill : SkillTable.getInstance().getSkills())
		{
			if (skill == null || skill.getLevel() >= 99)
				continue;
			final int maxLevel = SkillTable.getInstance().getMaxLevel(skill.getId());
			if (maxLevel <= 0)
				continue;
			final L2Skill current = unique.get(skill.getId());
			if (current == null || skill.getLevel() > current.getLevel())
				unique.put(skill.getId(), skill);
		}

		final List<L2Skill> exact = new ArrayList<>();
		final List<L2Skill> prefix = new ArrayList<>();
		final List<L2Skill> contains = new ArrayList<>();
		for (L2Skill skill : unique.values())
		{
			final String name = skill.getName();
			if (name == null || name.isEmpty())
				continue;
			if (idNeedle != null && skill.getId() == idNeedle.intValue())
			{
				exact.add(skill);
				continue;
			}
			final String lower = name.toLowerCase(Locale.ROOT);
			if (lower.equals(needle))
				exact.add(skill);
			else if (lower.startsWith(needle))
				prefix.add(skill);
			else if (lower.contains(needle))
				contains.add(skill);
		}

		sortByNameAndId(exact);
		sortByNameAndId(prefix);
		sortByNameAndId(contains);
		final JsonArray skills = new JsonArray();
		appendUntilFull(skills, exact, cap);
		appendUntilFull(skills, prefix, cap);
		appendUntilFull(skills, contains, cap);
		return skills;
	}

	private static void sortByNameAndId(List<L2Skill> skills)
	{
		skills.sort((left, right) ->
		{
			final int byName = left.getName().compareToIgnoreCase(right.getName());
			return byName != 0 ? byName : Integer.compare(left.getId(), right.getId());
		});
	}

	private static void appendUntilFull(JsonArray skills, List<L2Skill> source, int cap)
	{
		for (L2Skill skill : source)
		{
			if (skills.size() >= cap)
				return;
			skills.add(new JsonObject()
				.add("skillId", skill.getId())
				.add("name", skill.getName())
				.add("maxLevel", SkillTable.getInstance().getMaxLevel(skill.getId())));
		}
	}

	private static Integer parseId(String value)
	{
		if (value.isEmpty() || value.length() > 9)
			return null;
		for (int i = 0; i < value.length(); i++)
		{
			if (!Character.isDigit(value.charAt(i)))
				return null;
		}
		try
		{
			return Integer.valueOf(value);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	private SkillCatalogSearcher()
	{
	}
}
