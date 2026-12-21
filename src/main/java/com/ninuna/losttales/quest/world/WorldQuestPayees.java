package com.ninuna.losttales.quest.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class WorldQuestPayees {

    private WorldQuestPayees() {}

    public interface Accounts {
        UUID accountOf(UUID identity);
    }

    public static final Accounts EACH_ITS_OWN = new Accounts() {
        @Override
        public UUID accountOf(UUID identity) {
            return identity;
        }
    };

    public static List<UUID> podium(final Map<UUID, Integer> helpers, int least,
                                    Accounts accounts, int places) {
        List<UUID> ranked = new ArrayList<UUID>(of(helpers, least, accounts));
        final List<UUID> joined = new ArrayList<UUID>(helpers.keySet());
        java.util.Collections.sort(ranked, new java.util.Comparator<UUID>() {
            @Override
            public int compare(UUID left, UUID right) {
                int byPart = helpers.get(right).compareTo(helpers.get(left));
                return byPart != 0 ? byPart
                        : joined.indexOf(left) - joined.indexOf(right);
            }
        });
        return ranked.size() <= places ? ranked
                : new ArrayList<UUID>(ranked.subList(0, Math.max(0, places)));
    }

    public static List<UUID> of(Map<UUID, Integer> helpers, int least,
                                Accounts accounts) {
        Map<UUID, UUID> bestOfAccount = new LinkedHashMap<UUID, UUID>();
        Map<UUID, Integer> bestPart = new LinkedHashMap<UUID, Integer>();
        for (Map.Entry<UUID, Integer> helper : helpers.entrySet()) {
            int part = helper.getValue() == null ? 0 : helper.getValue().intValue();
            if (helper.getKey() == null || part < least) {
                continue;
            }
            UUID account = accounts == null ? null
                    : accounts.accountOf(helper.getKey());
            if (account == null) {
                account = helper.getKey();
            }
            Integer best = bestPart.get(account);
            if (best == null || part > best.intValue()) {
                bestOfAccount.put(account, helper.getKey());
                bestPart.put(account, Integer.valueOf(part));
            }
        }
        Set<UUID> chosen = new HashSet<UUID>(bestOfAccount.values());
        List<UUID> paid = new ArrayList<UUID>();
        for (UUID identity : helpers.keySet()) {
            if (chosen.contains(identity)) {
                paid.add(identity);
            }
        }
        return paid;
    }
}
