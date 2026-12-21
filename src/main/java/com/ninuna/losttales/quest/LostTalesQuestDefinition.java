package com.ninuna.losttales.quest;

import com.ninuna.losttales.quest.missive.MissiveWords;
import com.ninuna.losttales.quest.progress.LostTalesQuestHistoryEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public final class LostTalesQuestDefinition {
    public static final String START_MODE_ITEM = "item";
    public static final String START_MODE_INTERACTION = "interaction";
    public static final String START_MODE_ANY = "any";
    public static final String START_MODE_LOCKED = "locked";

    private final String id;
    private final String title;
    private final String description;
    private final boolean repeatable;
    private final boolean restartable;
    private final String startMode;
    private final Map<String, String> prerequisites;
    private final Map<String, String> rewards;
    private final Map<String, String> interaction;
    private final Map<String, String> markers;
    private final Map<String, String> journalLog;
    private final Map<String, String> conversation;
    private final Map<String, String> world;
    private final List<LostTalesQuestStageDefinition> stages;
    private final boolean bundled;
    private final Map<String, String> words;
    private final Map<String, String> rules;

    public LostTalesQuestDefinition(String id, String title,
            String description, boolean repeatable, boolean restartable,
            String startMode, Map<String, String> prerequisites,
            Map<String, String> rewards, Map<String, String> interaction,
            Map<String, String> markers, Map<String, String> journalLog,
            Map<String, String> conversation, Map<String, String> world,
            List<LostTalesQuestStageDefinition> stages, boolean bundled,
            Map<String, String> words, Map<String, String> rules) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.repeatable = repeatable;
        this.restartable = restartable;
        this.startMode = normalizeStartMode(startMode);
        this.prerequisites = Collections.unmodifiableMap(new LinkedHashMap<String, String>(prerequisites == null ? Collections.<String, String>emptyMap() : prerequisites));
        this.rewards = Collections.unmodifiableMap(new LinkedHashMap<String, String>(rewards == null ? Collections.<String, String>emptyMap() : rewards));
        this.interaction = Collections.unmodifiableMap(new LinkedHashMap<String, String>(interaction == null ? Collections.<String, String>emptyMap() : interaction));
        this.markers = Collections.unmodifiableMap(new LinkedHashMap<String, String>(markers == null ? Collections.<String, String>emptyMap() : markers));
        this.journalLog = Collections.unmodifiableMap(new LinkedHashMap<String, String>(journalLog == null ? Collections.<String, String>emptyMap() : journalLog));
        this.conversation = Collections.unmodifiableMap(new LinkedHashMap<String, String>(conversation == null ? Collections.<String, String>emptyMap() : conversation));
        this.world = Collections.unmodifiableMap(new LinkedHashMap<String, String>(world == null ? Collections.<String, String>emptyMap() : world));
        this.stages = Collections.unmodifiableList(new ArrayList<LostTalesQuestStageDefinition>(stages == null ? Collections.<LostTalesQuestStageDefinition>emptyList()
                : !bundled && MissiveWords.isMissive(words)
                ? MissiveWords.wordedStages(stages) : stages));
        this.bundled = bundled;
        this.words = Collections.unmodifiableMap(new LinkedHashMap<String, String>(words == null ? Collections.<String, String>emptyMap() : words));
        this.rules = Collections.unmodifiableMap(new LinkedHashMap<String, String>(rules == null ? Collections.<String, String>emptyMap() : rules));
    }

    public Map<String, String> getRules() {
        return this.rules;
    }

    public boolean isBundled() {
        return this.bundled;
    }

    public Map<String, String> getWords() {
        return this.words;
    }

    public Map<String, String> getConversation() {
        return this.conversation;
    }

    // Empty for a quest a player takes for themselves. Read it through WorldQuestRules.
    public Map<String, String> getWorld() {
        return this.world;
    }

    public boolean isWorldQuest() {
        return !this.world.isEmpty();
    }

    public String getId() {
        return this.id;
    }

    public String getTitle() {
        return this.title;
    }

    public String getDescription() {
        return this.description;
    }

    public boolean isRepeatable() {
        return this.repeatable;
    }

    public boolean isRestartable() {
        return this.restartable;
    }

    public boolean mayTakeAgain(LostTalesQuestHistoryEntry history) {
        if (history == null) {
            return true;
        }
        return history.isCompleted() ? this.repeatable : this.restartable;
    }

    public boolean mayTakeAgain(LostTalesQuestHistoryEntry history, long now) {
        return mayTakeAgain(history) && now >= takenAgainAt(history);
    }

    public long takenAgainAt(LostTalesQuestHistoryEntry history) {
        long wait = LostTalesQuestRules.repeatAfterTicks(this);
        if (history == null || !history.isCompleted() || !this.repeatable
                || wait <= 0L) {
            return 0L;
        }
        return history.getWorldTime() + wait;
    }

    public String getStartMode() {
        return this.startMode;
    }

    public boolean canStartFromItem() {
        return START_MODE_ITEM.equals(this.startMode) || START_MODE_ANY.equals(this.startMode);
    }

    public boolean canStartFromInteraction() {
        return START_MODE_INTERACTION.equals(this.startMode) || START_MODE_ANY.equals(this.startMode);
    }

    public boolean canStartFromShare(boolean itemStarts,
                                     boolean interactionStarts) {
        return itemStarts && canStartFromItem()
                || interactionStarts && canStartFromInteraction();
    }

    public Map<String, String> getPrerequisites() {
        return this.prerequisites;
    }

    public Map<String, String> getRewards() {
        return this.rewards;
    }

    public Map<String, String> getInteraction() {
        return this.interaction;
    }

    public Map<String, String> getMarkers() {
        return this.markers;
    }

    public Map<String, String> getJournalLog() {
        return this.journalLog;
    }

    public List<LostTalesQuestStageDefinition> getStages() {
        return this.stages;
    }

    public LostTalesQuestStageDefinition getFirstStage() {
        return this.stages.isEmpty() ? null : this.stages.get(0);
    }

    public boolean isKnownStartMode() {
        return START_MODE_ITEM.equals(this.startMode)
                || START_MODE_INTERACTION.equals(this.startMode)
                || START_MODE_ANY.equals(this.startMode)
                || START_MODE_LOCKED.equals(this.startMode);
    }

    private static String normalizeStartMode(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.length() == 0 ? START_MODE_LOCKED : trimmed;
    }
}
