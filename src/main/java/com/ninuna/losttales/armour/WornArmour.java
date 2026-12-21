package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WornArmour {
    public static final WornArmour NONE = of(new EnumMap<ArmourSlot, Piece>(ArmourSlot.class),
            ArmourCatalogue.EMPTY);

    private final Map<ArmourSlot, Piece> pieces;
    private final Map<ArmourSlot, ArmourWeight> weights;
    private final Map<NamedSet, Integer> setCounts;
    private final String key;

    private WornArmour(Map<ArmourSlot, Piece> pieces, Map<ArmourSlot, ArmourWeight> weights,
                       Map<NamedSet, Integer> setCounts, String key) {
        this.pieces = pieces;
        this.weights = weights;
        this.setCounts = setCounts;
        this.key = key;
    }

    public static final class Piece {
        final String itemId;
        final String material;
        final String relicId;
        final int points;

        public Piece(String itemId, String material, String relicId, int points) {
            this.itemId = itemId == null ? "" : itemId;
            this.material = material == null ? "" : material;
            this.relicId = relicId == null ? "" : relicId;
            this.points = Math.max(0, points);
        }

        public String getItemId() {
            return this.itemId;
        }

        public String getRelicId() {
            return this.relicId;
        }

        public int getPoints() {
            return this.points;
        }
    }

    public static WornArmour of(Map<ArmourSlot, Piece> worn, ArmourCatalogue catalogue) {
        Map<ArmourSlot, Piece> pieces = new EnumMap<ArmourSlot, Piece>(ArmourSlot.class);
        Map<ArmourSlot, ArmourWeight> weights =
                new EnumMap<ArmourSlot, ArmourWeight>(ArmourSlot.class);
        Map<NamedSet, Integer> counts = new LinkedHashMap<NamedSet, Integer>();
        StringBuilder key = new StringBuilder()
                .append(System.identityHashCode(catalogue)).append('|');
        for (ArmourSlot slot : ArmourSlot.values()) {
            Piece piece = worn == null ? null : worn.get(slot);
            if (piece == null) {
                weights.put(slot, ArmourWeight.NEITHER);
                key.append('|');
                continue;
            }
            pieces.put(slot, piece);
            weights.put(slot, catalogue.weightOf(piece.itemId, piece.material));
            for (NamedSet set : catalogue.setsOf(slot, piece.itemId, piece.relicId)) {
                Integer before = counts.get(set);
                counts.put(set, Integer.valueOf(before == null ? 1 : before.intValue() + 1));
            }
            key.append(piece.itemId).append('#').append(piece.relicId).append('#')
                    .append(piece.points).append('|');
        }
        return new WornArmour(pieces, weights, counts, key.toString());
    }

    public Piece piece(ArmourSlot slot) {
        return this.pieces.get(slot);
    }

    public ArmourWeight weight(ArmourSlot slot) {
        return this.weights.get(slot);
    }

    public int count(ArmourWeight weight) {
        int count = 0;
        for (ArmourWeight worn : this.weights.values()) {
            if (worn == weight) {
                count++;
            }
        }
        return count;
    }

    public int points(ArmourWeight weight) {
        int points = 0;
        for (Map.Entry<ArmourSlot, Piece> entry : this.pieces.entrySet()) {
            if (this.weights.get(entry.getKey()) == weight) {
                points += entry.getValue().points;
            }
        }
        return points;
    }

    public int totalPoints() {
        int points = 0;
        for (Piece piece : this.pieces.values()) {
            points += piece.points;
        }
        return points;
    }

    public ArmourWeight weightSet() {
        for (ArmourWeight weight : new ArmourWeight[] { ArmourWeight.LIGHT, ArmourWeight.HEAVY }) {
            if (count(weight) == ArmourSlot.values().length) {
                return weight;
            }
        }
        return null;
    }

    public int count(NamedSet set) {
        Integer count = this.setCounts.get(set);
        return count == null ? 0 : count.intValue();
    }

    public List<NamedSet> sets() {
        return Collections.unmodifiableList(new ArrayList<NamedSet>(this.setCounts.keySet()));
    }

    public List<NamedSet> completeSets() {
        List<NamedSet> complete = new ArrayList<NamedSet>();
        for (Map.Entry<NamedSet, Integer> entry : this.setCounts.entrySet()) {
            if (entry.getValue().intValue() >= ArmourSlot.values().length) {
                complete.add(entry.getKey());
            }
        }
        return complete;
    }

    public boolean hasCompleteSet() {
        return !completeSets().isEmpty();
    }

    public double bonus(SetEffect effect) {
        double total = 0.0D;
        for (NamedSet set : completeSets()) {
            for (SetBonus bonus : set.getBonuses()) {
                if (bonus.getEffect() == effect) {
                    total += bonus.getAmount();
                }
            }
        }
        return total;
    }

    public double left(SetEffect effect) {
        double left = 1.0D;
        for (NamedSet set : completeSets()) {
            for (SetBonus bonus : set.getBonuses()) {
                if (bonus.getEffect() == effect) {
                    left *= 1.0D - Math.min(1.0D, bonus.getAmount());
                }
            }
        }
        return left;
    }

    public double experience(String skillId) {
        double total = 0.0D;
        for (NamedSet set : completeSets()) {
            for (SetBonus bonus : set.getBonuses()) {
                if (bonus.getEffect() == SetEffect.EXPERIENCE
                        && bonus.getSkill().equals(skillId)) {
                    total += bonus.getAmount();
                }
            }
        }
        return total;
    }

    public double slowdown(ArmourSettings settings) {
        double slow = 0.0D;
        for (ArmourSlot slot : ArmourSlot.values()) {
            if (this.weights.get(slot) == ArmourWeight.HEAVY) {
                slow += settings.slowOf(slot);
            }
        }
        return Math.min(1.0D, slow);
    }

    public String key() {
        return this.key;
    }
}
