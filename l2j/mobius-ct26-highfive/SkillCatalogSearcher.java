package org.l2jmobius.gameserver.portal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.l2jmobius.gameserver.data.xml.SkillData;
import org.l2jmobius.gameserver.model.skill.Skill;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Search loaded skill templates. One entry per skill id, with maxLevel the
 * highest normal, non-enchanted level — enchant routes (101+, 201+) are out
 * of scope because the portal builders never offer them.
 */
final class SkillCatalogSearcher
{
	private SkillCatalogSearcher()
	{
	}

	static JsonArray search(String term, int limit)
	{
		final int clamped = Math.max(1, Math.min(50, limit));
		final String needle = term == null ? "" : term.trim().toLowerCase(Locale.ROOT);
		final Set<Integer> seen = new HashSet<>();
		final List<Match> matches = new ArrayList<>();
		for (Skill skill : SkillData.getInstance().getAllSkills())
		{
			if ((skill == null) || (skill.getLevel() > 99) || !seen.add(skill.getId()))
			{
				continue;
			}
			final int rank = CatalogSearcher.rank(skill.getId(), skill.getName(), needle);
			if (rank >= 0)
			{
				matches.add(new Match(rank, skill));
			}
		}
		matches.sort(Comparator.<Match> comparingInt(m -> m.rank).thenComparingInt(m -> m.skill.getId()));

		final JsonArray result = new JsonArray();
		for (int i = 0; (i < matches.size()) && (i < clamped); i++)
		{
			final Skill skill = matches.get(i).skill;
			result.add(new JsonObject().add("skillId", skill.getId()).add("name", skill.getName()).add("maxLevel", SkillData.getInstance().getMaxLevel(skill.getId())));
		}
		return result;
	}

	private record Match(int rank, Skill skill)
	{
	}
}
