package org.l2jmobius.gameserver.portal;

import org.l2jmobius.gameserver.data.sql.CharInfoTable;
import org.l2jmobius.gameserver.data.xml.ItemData;
import org.l2jmobius.gameserver.data.xml.NpcData;
import org.l2jmobius.gameserver.data.xml.SkillData;
import org.l2jmobius.gameserver.model.World;
import org.l2jmobius.gameserver.model.actor.Player;
import org.l2jmobius.gameserver.model.actor.enums.creature.Race;
import org.l2jmobius.gameserver.model.item.ItemTemplate;
import org.l2jmobius.gameserver.model.item.enums.ItemProcessType;
import org.l2jmobius.gameserver.model.skill.Skill;

import com.eclipsesource.json.JsonObject;
import com.eclipsesource.json.JsonValue;

/**
 * Apply item, skill, rename, and gender-change payloads. Every check that can
 * decline runs before the journal is written: a REFUSED releases the player's
 * coins on the claim that nothing was mutated.
 */
final class GrantApplier
{
	record Result(String outcome, boolean durable, String errorCode)
	{
		static Result applied()
		{
			return new Result("APPLIED", true, null);
		}

		static Result refused(String code)
		{
			return new Result("REFUSED", true, code);
		}

		static Result retryable(String code)
		{
			return new Result("RETRYABLE_FAILURE", false, code);
		}
	}

	private GrantApplier()
	{
	}

	static Result apply(String commandId, JsonObject payload) throws Exception
	{
		// The payload nests the grant fields under "grant" and the target
		// under "target": {commandId, orderId, grantActionId, target: {...},
		// grant: {type, schemaVersion, ...}}.
		final JsonValue grantValue = payload.get("grant");
		final JsonObject grant = ((grantValue != null) && grantValue.isObject()) ? grantValue.asObject() : payload;
		final String type = string(grant, "type");
		if (type == null)
		{
			return Result.refused("UNSUPPORTED_GRANT_TYPE");
		}

		final String orderId = string(payload, "orderId");

		final JsonValue targetValue = payload.get("target");
		final JsonObject target = ((targetValue != null) && targetValue.isObject()) ? targetValue.asObject() : payload;
		final String accountName = string(target, "normalizedAccountName");
		final int characterId = target.getInt("characterId", 0);
		if ((accountName == null) || (characterId == 0))
		{
			return Result.refused("INVALID_TARGET");
		}

		// Grants and character services act on online characters only.
		final Player player = World.getInstance().getPlayer(characterId);
		if (player == null)
		{
			return Result.retryable("CHARACTER_OFFLINE");
		}
		if (!accountName.equalsIgnoreCase(player.getAccountName()))
		{
			// Nothing further down would notice an id belonging to someone else.
			return Result.refused("CHARACTER_NOT_ON_ACCOUNT");
		}

		return switch (type)
		{
			case "l2.grant_item" -> grantItem(commandId, orderId, grant, player);
			case "l2.grant_skill" -> grantSkill(commandId, orderId, grant, player);
			case "l2.character_rename" -> rename(commandId, orderId, grant, player);
			case "l2.gender_change" -> genderChange(commandId, orderId, grant, player);
			default -> refuseWithMessage(player, "UNSUPPORTED_GRANT_TYPE", "this purchase type is not supported");
		};
	}

	private static Result grantItem(String commandId, String orderId, JsonObject payload, Player player) throws Exception
	{
		final int itemId = payload.getInt("itemId", 0);
		final long count = payload.getLong("count", 0);
		final int enchantLevel = payload.getInt("enchantLevel", 0);

		final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
		if (template == null)
		{
			return refuseWithMessage(player, "UNKNOWN_ITEM", "the item does not exist on this server");
		}
		if (count < 1)
		{
			return refuseWithMessage(player, "INVALID_COUNT", "the item count was invalid");
		}

		PortalCommandStore.begin(commandId, orderId);
		if (template.isStackable())
		{
			player.addItem(ItemProcessType.REWARD, itemId, count, enchantLevel, player, true);
		}
		else
		{
			// A non-stackable purchase needs per-unit handling to carry the enchant.
			for (long i = 0; i < count; i++)
			{
				player.addItem(ItemProcessType.REWARD, itemId, 1, enchantLevel, player, true);
			}
		}
		return Result.applied();
	}

	private static Result grantSkill(String commandId, String orderId, JsonObject payload, Player player) throws Exception
	{
		final int skillId = payload.getInt("skillId", 0);
		final int skillLevel = payload.getInt("skillLevel", 0);

		// SkillData.getSkill falls back to the max level for a too-high request
		// instead of returning null, which would deliver a level the player did
		// not buy — validate the exact level first.
		final int maxLevel = SkillData.getInstance().getMaxLevel(skillId);
		if ((skillLevel < 1) || (maxLevel == 0) || (skillLevel > maxLevel))
		{
			return refuseWithMessage(player, "UNKNOWN_SKILL", "the skill does not exist on this server");
		}
		final Skill skill = SkillData.getInstance().getSkill(skillId, skillLevel);
		if (skill == null)
		{
			return refuseWithMessage(player, "UNKNOWN_SKILL", "the skill does not exist on this server");
		}

		// The live character is the only current copy — a skill learned this
		// session is not in character_skills until the character is saved.
		final Skill known = player.getKnownSkill(skillId);
		if ((known != null) && (known.getLevel() >= skillLevel))
		{
			return refuseWithMessage(player, "SKILL_ALREADY_KNOWN", "the character already knows this skill");
		}

		PortalCommandStore.begin(commandId, orderId);
		player.addSkill(skill, true);
		player.sendSkillList();
		return Result.applied();
	}

	private static Result rename(String commandId, String orderId, JsonObject payload, Player player) throws Exception
	{
		final String newName = string(payload, "newName");
		if ((newName == null) || !newName.matches("^[A-Za-z0-9]{1,16}$"))
		{
			return refuseWithMessage(player, "INVALID_CHARACTER_NAME", "that name is not allowed");
		}
		if (NpcData.getInstance().getTemplateByName(newName) != null)
		{
			return refuseWithMessage(player, "RESERVED_CHARACTER_NAME", "that name is reserved");
		}
		if (CharInfoTable.getInstance().doesCharNameExist(newName))
		{
			return refuseWithMessage(player, "CHARACTER_NAME_TAKEN", "that name is already taken");
		}

		PortalCommandStore.begin(commandId, orderId);
		player.setName(newName);
		// A rename that skips the name index leaves the character findable
		// only under the name it no longer has.
		CharInfoTable.getInstance().addName(player);
		player.storeMe();
		player.broadcastUserInfo();
		return Result.applied();
	}

	private static Result genderChange(String commandId, String orderId, JsonObject payload, Player player) throws Exception
	{
		final String newSex = string(payload, "newSex");
		if (!"male".equals(newSex) && !"female".equals(newSex))
		{
			return refuseWithMessage(player, "INVALID_CHARACTER_SEX", "that gender value is not valid");
		}
		if (player.getRace() == Race.KAMAEL)
		{
			return refuseWithMessage(player, "KAMAEL_GENDER_LOCKED", "Kamael classes are tied to gender");
		}
		final boolean wantFemale = "female".equals(newSex);
		if (player.getAppearance().isFemale() == wantFemale)
		{
			return refuseWithMessage(player, "GENDER_UNCHANGED", "the character already has that gender");
		}

		PortalCommandStore.begin(commandId, orderId);
		// A plain appearance update: the decay-and-respawn cycle of //set sex
		// causes a client-side protection fault on the local character. The
		// new model appears after the relog the player is getting anyway.
		if (wantFemale)
		{
			player.getAppearance().setFemale();
		}
		else
		{
			player.getAppearance().setMale();
		}
		player.storeMe();
		player.broadcastUserInfo();
		return Result.applied();
	}

	private static Result refuseWithMessage(Player player, String code, String because)
	{
		player.sendMessage("Portal: your purchase was not delivered — " + because + ".");
		return Result.refused(code);
	}

	private static String string(JsonObject json, String name)
	{
		final JsonValue value = json.get(name);
		return ((value != null) && value.isString()) ? value.asString() : null;
	}
}
