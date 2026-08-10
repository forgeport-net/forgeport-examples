package org.l2jmobius.gameserver.portal;

import org.l2jmobius.gameserver.model.World;
import org.l2jmobius.gameserver.portal.PortalCommandStore.CommandRecord;

import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;

import net.forgeport.connector.GameBridge;
import net.forgeport.connector.GrantResult;

/**
 * GameBridge example for a stock Mobius CT_2.6 (High Five) source.
 *
 * Each method delegates to a focused helper that owns the corresponding
 * Mobius database query or runtime operation.
 */
public final class MobiusGameBridge implements GameBridge
{
	@Override
	public String[] capabilities()
	{
		return new String[]
		{
			"VERIFY_GAME_CREDENTIALS",
			"CREATE_GAME_ACCOUNT",
			"GET_SERVER_STATUS",
			"GET_ONLINE_COUNT",
			"LIST_ACCOUNT_CHARACTERS",
			"LIST_CHARACTER_SKILLS",
			"LIST_RANKINGS",
			"SEARCH_GAME_CATALOG",
			"SEARCH_SKILL_CATALOG",
			"DELIVER_ITEM_GRANT",
			"DELIVER_SKILL_GRANT",
			"CHARACTER_SERVICES",
			"PLAYER_ONLINE_EVENT",
			"UNSTUCK_CHARACTER"
		};
	}

	@Override
	public void init()
	{
		PortalCommandStore.init();
	}

	@Override
	public int onlineCount()
	{
		return World.getInstance().getPlayers().size();
	}

	@Override
	public JsonArray listCharacters(String accountName) throws Exception
	{
		return CharacterLister.list(accountName);
	}

	@Override
	public JsonArray listCharacterSkills(String accountName, int characterId) throws Exception
	{
		return CharacterSkillLister.list(accountName, characterId);
	}

	@Override
	public JsonArray listRankings(String metric, int limit) throws Exception
	{
		return RankingLister.list(metric, limit);
	}

	@Override
	public String verifyCredentials(String accountName, String password) throws Exception
	{
		return GameCredentialVerifier.verify(accountName, password);
	}

	@Override
	public String createGameAccount(String accountName, String password) throws Exception
	{
		return GameAccountCreator.create(accountName, password);
	}

	@Override
	public String unstuck(String accountName, int characterId) throws Exception
	{
		return Unstucker.unstuck(accountName, characterId);
	}

	@Override
	public JsonArray searchCatalog(String term, int limit)
	{
		return CatalogSearcher.search(term, limit);
	}

	@Override
	public JsonArray searchSkillCatalog(String term, int limit)
	{
		return SkillCatalogSearcher.search(term, limit);
	}

	@Override
	public GrantResult applyGrant(String commandId, JsonObject payload)
	{
		final CommandRecord existing = PortalCommandStore.find(commandId);
		if (existing != null)
		{
			switch (existing.status())
			{
				case "APPLIED":
					return GrantResult.alreadyApplied();

				case "PERMANENT_FAILURE":
					return GrantResult.permanent(existing.errorCode());

				default:
					return GrantResult.reconciliation("AMBIGUOUS_PRIOR_ATTEMPT");
			}
		}

		try
		{
			final GrantApplier.Result result = GrantApplier.apply(commandId, payload);
			if ("APPLIED".equals(result.outcome()))
			{
				PortalCommandStore.settle(commandId, "APPLIED", null);
			}

			return new GrantResult(result.outcome(), result.durable(), result.errorCode());
		}
		catch (Exception e)
		{
			return GrantResult.reconciliation("ADAPTER_EXCEPTION");
		}
	}
}
