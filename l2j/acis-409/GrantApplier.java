package net.sf.l2j.gameserver.portal;

import net.sf.l2j.commons.logging.CLogger;

import net.sf.l2j.gameserver.data.SkillTable;
import net.sf.l2j.gameserver.data.sql.PlayerInfoTable;
import net.sf.l2j.gameserver.data.xml.ItemData;
import net.sf.l2j.gameserver.data.xml.NpcData;
import net.sf.l2j.gameserver.enums.actors.Sex;
import net.sf.l2j.gameserver.model.World;
import net.sf.l2j.gameserver.model.actor.Player;
import net.sf.l2j.gameserver.model.item.instance.ItemInstance;
import net.sf.l2j.gameserver.network.SystemMessageId;
import net.sf.l2j.gameserver.network.serverpackets.SkillList;
import net.sf.l2j.gameserver.network.serverpackets.SystemMessage;
import net.sf.l2j.gameserver.skills.L2Skill;

import com.eclipsesource.json.JsonObject;

/**
 * Applies a single Portal deliver_grant payload to the game world.<br>
 * <br>
 * Outcomes follow the Portal protocol: every grant type requires the target character online —
 * an offline target is RETRYABLE_FAILURE / CHARACTER_OFFLINE, and the gateway redelivers once the
 * character logs back in. Kept deliberately uniform (no offline-warehouse special case for items)
 * so the adapter stays the smallest possible surface to integrate into a pack. The APPLYING marker
 * is written to {@link PortalCommandStore} immediately before any world mutation.
 */
public final class GrantApplier
{
	private static final CLogger LOGGER = new CLogger(GrantApplier.class.getName());

	public record Result(String outcome, boolean durable, String errorCode)
	{
		static Result applied()
		{
			return new Result("APPLIED", true, null);
		}

		static Result retryable(String errorCode)
		{
			return new Result("RETRYABLE_FAILURE", false, errorCode);
		}

		/** Declined before touching anything: nothing written, journal included, and a retry
		 * declines again. The portal releases the player's reservation on it, so it belongs only
		 * to a check that ran before any mutation. */
		static Result refused(String errorCode)
		{
			return new Result("REFUSED", true, errorCode);
		}

		static Result permanent(String errorCode)
		{
			return new Result("PERMANENT_FAILURE", true, errorCode);
		}
	}

	public static Result apply(String commandId, JsonObject payload)
	{
		final JsonObject target = payload.get("target").asObject();
		final String accountName = target.getString("normalizedAccountName", "");
		final int characterId = target.getInt("characterId", 0);
		final String orderId = payload.getString("orderId", "");
		final JsonObject grant = payload.get("grant").asObject();
		final String type = grant.getString("type", "");

		switch (type)
		{
			case "l2.grant_item":
				return applyToOnlinePlayer(commandId, accountName, characterId, player ->
				{
					final int itemId = grant.getInt("itemId", 0);
					final int count = grant.getInt("count", 0);
					if (ItemData.getInstance().getTemplate(itemId) == null)
						return refuse(player, "UNKNOWN_ITEM", "that item does not exist on this server");

					if (count < 1)
						return refuse(player, "INVALID_COUNT", "the item count was invalid");

					if (!PortalCommandStore.markApplying(commandId, orderId))
						return Result.retryable("STORE_UNAVAILABLE");

					// Absent means +0, which is what every grant meant before enchanting existed. A
					// stackable item has no enchant level, so the value is simply not applied there.
					final int enchantLevel = grant.getInt("enchantLevel", 0);
					grantItems(player, itemId, count, enchantLevel);
					LOGGER.info("Granted item {} x{} +{} to {} ({}) online.", itemId, count, enchantLevel, player.getName(), accountName);
					return Result.applied();
				});

			case "l2.grant_skill":
				return applyToOnlinePlayer(commandId, accountName, characterId, player ->
				{
					final int skillId = grant.getInt("skillId", 0);
					final int skillLevel = grant.getInt("skillLevel", 0);
					final L2Skill skill = SkillTable.getInstance().getInfo(skillId, skillLevel);
					if (skill == null)
						return refuse(player, "UNKNOWN_SKILL", "that skill does not exist on this server");

					// Never a downgrade, and never a silent one either: someone who buys level 1 of
					// a skill they hold at level 3 keeps level 3, and the portal is told the
					// purchase could not be delivered so it gives the coins back. Refused before
					// anything is written, journal included — there is nothing to be idempotent
					// about when no mutation happened, and the portal releases the reservation on
					// the strength of this answer.
					final L2Skill known = player.getSkill(skillId);
					if (known != null && known.getLevel() >= skillLevel)
					{
						LOGGER.info("{} already holds skill {} at level {}; refused.", player.getName(), skillId, known.getLevel());
						return refuse(player, "SKILL_ALREADY_KNOWN", "you already have that skill at the same level or higher");
					}

					if (!PortalCommandStore.markApplying(commandId, orderId))
						return Result.retryable("STORE_UNAVAILABLE");

					player.addSkill(skill, true);
					player.sendPacket(new SkillList(player));
					// The same line a trainer sends on learning one. Without it a bought skill
					// simply exists, and the player has nothing to point at when it does not.
					player.sendPacket(SystemMessage.getSystemMessage(SystemMessageId.LEARNED_SKILL_S1).addSkillName(skill));
					LOGGER.info("Granted skill {} lv{} to {} ({}).", skillId, skillLevel, player.getName(), accountName);
					return Result.applied();
				});

			case "l2.character_rename":
				return applyToOnlinePlayer(commandId, accountName, characterId, player ->
				{
					final String newName = grant.getString("newName", "");
					if (!newName.matches("^[A-Za-z0-9]{1,16}$"))
						return refuse(player, "INVALID_CHARACTER_NAME", "that name is not allowed here");

					if (NpcData.getInstance().getTemplateByName(newName) != null)
						return refuse(player, "RESERVED_CHARACTER_NAME", "that name is reserved here");

					final int existingId = PlayerInfoTable.getInstance().getPlayerObjectId(newName);
					if (existingId > 0 && existingId != player.getObjectId())
						return refuse(player, "CHARACTER_NAME_TAKEN", "that name is already taken");

					if (!PortalCommandStore.markApplying(commandId, orderId))
						return Result.retryable("STORE_UNAVAILABLE");

					player.setName(newName);
					PlayerInfoTable.getInstance().updatePlayerData(player, false);
					player.store();
					player.broadcastUserInfo();
					LOGGER.info("Renamed character {} to {} for account {}.", characterId, newName, accountName);
					return Result.applied();
				});

			case "l2.gender_change":
				return applyToOnlinePlayer(commandId, accountName, characterId, player ->
				{
					final String newSex = grant.getString("newSex", "");
					if (!"male".equals(newSex) && !"female".equals(newSex))
						return refuse(player, "INVALID_CHARACTER_SEX", "that gender was not valid");

					// The portal picks the opposite of what it last saw, which is a snapshot: a
					// character whose gender changed in game since would be flipped back to where it
					// started, for money. Refused before the journal write — nothing touched yet.
					final Sex wanted = "male".equals(newSex) ? Sex.MALE : Sex.FEMALE;
					if (player.getAppearance().getSex() == wanted)
						return refuse(player, "GENDER_UNCHANGED", "your character already has that gender");

					if (!PortalCommandStore.markApplying(commandId, orderId))
						return Result.retryable("STORE_UNAVAILABLE");

					// Tried mirroring the built-in //set sex admin command's decay+respawn
					// cycle here (synchronously, no delay) to fix the client showing the old
					// model until relog — it caused a client-side General protection fault
					// (UNetworkHandler::Tick / UIPacket) instead. Self-decay/respawn of the
					// locally-controlled character appears unsafe for the classic client in a
					// way that doesn't affect decaying *other* objects/players; reverted to
					// the plain appearance update. The client still needs a relog to render
					// the new model correctly — cosmetic only, not a crash.
					player.getAppearance().setSex("male".equals(newSex) ? Sex.MALE : Sex.FEMALE);
					player.store();
					player.broadcastUserInfo();
					LOGGER.info("Changed gender of character {} to {} for account {}.", characterId, newSex, accountName);
					return Result.applied();
				});

			default:
				return Result.refused("UNSUPPORTED_GRANT_TYPE");
		}
	}

	/**
	 * Puts the purchase in the player's inventory, enchanted if it was bought that way.
	 * <p>
	 * addItem returns one {@link ItemInstance} while the container underneath creates one per unit
	 * for anything that does not stack, so enchanting what it returns enchants a single weapon out
	 * of five. Anything enchanted is added a unit at a time, and setEnchantLevel takes the owner so
	 * the client is shown the level rather than being told after the fact — the same call
	 * {@code //enchant} makes.
	 */
	private static void grantItems(Player player, int itemId, int count, int enchantLevel)
	{
		if (enchantLevel <= 0 || ItemData.getInstance().getTemplate(itemId).isStackable())
		{
			player.addItem(itemId, count, true);
			return;
		}

		for (int i = 0; i < count; i++)
		{
			// sendMessage false: addItem would say "you picked up 1" and lose the level. Announced
			// per object instead, in the form that names it — five weapons are five objects, and
			// the level belongs to each one rather than to the purchase.
			final ItemInstance created = player.addItem(itemId, 1, false);
			if (created == null)
				continue;

			created.setEnchantLevel(enchantLevel, player);
			player.sendPacket(SystemMessage.getSystemMessage(SystemMessageId.OBTAINED_S1_S2).addString(enchantLevel + " ").addItemName(created));
		}
	}

	/**
	 * Refuses, and tells the player why where they are standing.
	 * <p>
	 * Every refusal here happens with the character in the world, so the one place the player is
	 * certainly looking is the game. Without this the purchase simply does not arrive and the only
	 * explanation is on a web page they may not open for hours.
	 */
	private static Result refuse(Player player, String errorCode, String because)
	{
		player.sendMessage("Portal: your purchase was not delivered - " + because + ".");
		return Result.refused(errorCode);
	}

	private interface OnlineGrant
	{
		Result apply(Player player);
	}

	private static Result applyToOnlinePlayer(String commandId, String accountName, int characterId, OnlineGrant grant)
	{
		final Player player = World.getInstance().getPlayer(characterId);
		if (player == null)
			return Result.retryable("CHARACTER_OFFLINE");

		if (!player.getAccountName().equalsIgnoreCase(accountName))
			return Result.refused("CHARACTER_NOT_ON_ACCOUNT");

		return grant.apply(player);
	}

	private GrantApplier()
	{
	}
}
