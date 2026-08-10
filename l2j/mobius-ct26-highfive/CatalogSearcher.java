package org.l2jmobius.gameserver.portal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.l2jmobius.gameserver.data.xml.ItemData;
import org.l2jmobius.gameserver.model.item.ItemTemplate;
import org.l2jmobius.gameserver.model.item.enums.ItemGrade;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Search loaded item templates in memory — the same objects the server uses,
 * so custom items are included with no extra work and no query.
 */
final class CatalogSearcher
{
	private CatalogSearcher()
	{
	}

	static JsonArray search(String term, int limit)
	{
		final int clamped = Math.max(1, Math.min(50, limit));
		final String needle = term == null ? "" : term.trim().toLowerCase(Locale.ROOT);
		final List<Match> matches = new ArrayList<>();
		for (ItemTemplate template : ItemData.getInstance().getAllItems())
		{
			if (template == null)
			{
				continue;
			}
			final int rank = rank(template.getId(), template.getName(), needle);
			if (rank >= 0)
			{
				matches.add(new Match(rank, template));
			}
		}
		matches.sort(Comparator.<Match> comparingInt(m -> m.rank).thenComparingInt(m -> m.template.getId()));

		final JsonArray result = new JsonArray();
		for (int i = 0; (i < matches.size()) && (i < clamped); i++)
		{
			final ItemTemplate template = matches.get(i).template;
			final ItemGrade grade = template.getItemGrade();
			final JsonObject row = new JsonObject();
			row.add("itemId", template.getId());
			row.add("name", template.getName());
			row.add("type", template.getClass().getSimpleName());
			row.add("grade", grade == ItemGrade.NONE ? Json.NULL : Json.value(grade.name()));
			row.add("stackable", template.isStackable());
			result.add(row);
		}
		return result;
	}

	/**
	 * Exact id or name first, then name prefix, then substring; -1 is no match.
	 */
	static int rank(int id, String name, String needle)
	{
		if (needle.isEmpty())
		{
			return 2;
		}
		final String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (needle.equals(String.valueOf(id)) || needle.equals(lower))
		{
			return 0;
		}
		if (lower.startsWith(needle))
		{
			return 1;
		}
		if (lower.contains(needle))
		{
			return 2;
		}
		return -1;
	}

	private record Match(int rank, ItemTemplate template)
	{
	}
}
