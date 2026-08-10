package net.sf.l2j.gameserver.portal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.sf.l2j.gameserver.data.xml.ItemData;
import net.sf.l2j.gameserver.model.item.kind.Armor;
import net.sf.l2j.gameserver.model.item.kind.EtcItem;
import net.sf.l2j.gameserver.model.item.kind.Item;
import net.sf.l2j.gameserver.model.item.kind.Weapon;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

/**
 * Answers {@code SEARCH_GAME_CATALOG} from the in-memory item templates, so the
 * Portal shop can offer item-name autocomplete instead of asking owners to know
 * numeric item ids. Read-only; touches no player state.
 */
public final class CatalogSearcher
{
	/**
	 * @param term : Case-insensitive substring of the item name (id also matches
	 *             when the term is numeric).
	 * @param limit : Maximum rows, clamped to 1..50.
	 * @return the protocol catalog array, best matches first.
	 */
	public static JsonArray search(String term, int limit)
	{
		final int cap = Math.max(1, Math.min(limit, 50));
		final String needle = term.toLowerCase(Locale.ROOT).trim();
		final Integer idNeedle = parseId(needle);

		// Rank: exact name, then prefix, then substring — so "Blessed Enchant"
		// surfaces the obvious items before incidental substring hits.
		final List<Item> exact = new ArrayList<>();
		final List<Item> prefix = new ArrayList<>();
		final List<Item> contains = new ArrayList<>();

		for (Item item : ItemData.getInstance().getTemplates())
		{
			if (item == null)
				continue;
			final String name = item.getName();
			if (name == null || name.isEmpty())
				continue;
			if (idNeedle != null && item.getItemId() == idNeedle.intValue())
			{
				exact.add(item);
				continue;
			}
			final String lower = name.toLowerCase(Locale.ROOT);
			if (lower.equals(needle))
				exact.add(item);
			else if (lower.startsWith(needle))
				prefix.add(item);
			else if (lower.contains(needle))
				contains.add(item);
		}

		final JsonArray items = new JsonArray();
		appendUntilFull(items, exact, cap);
		appendUntilFull(items, prefix, cap);
		appendUntilFull(items, contains, cap);
		return items;
	}

	private static void appendUntilFull(JsonArray items, List<Item> source, int cap)
	{
		for (Item item : source)
		{
			if (items.size() >= cap)
				return;
			items.add(toJson(item));
		}
	}

	private static JsonObject toJson(Item item)
	{
		final JsonObject entry = new JsonObject();
		entry.add("itemId", item.getItemId());
		entry.add("name", item.getName());
		entry.add("type", typeOf(item));
		entry.add("grade", gradeOf(item));
		entry.add("stackable", item.isStackable());
		return entry;
	}

	private static String typeOf(Item item)
	{
		if (item instanceof Weapon)
			return "Weapon";
		if (item instanceof Armor)
			return "Armor";
		if (item instanceof EtcItem)
			return "EtcItem";
		return "Item";
	}

	private static String gradeOf(Item item)
	{
		try
		{
			return item.getCrystalType().name();
		}
		catch (Exception e)
		{
			return null;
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

	private CatalogSearcher()
	{
	}
}
