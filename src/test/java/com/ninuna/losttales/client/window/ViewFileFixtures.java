package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.mapmarker.LostTalesMapPage;
import com.ninuna.losttales.client.motion.MotionLabPage;
import com.ninuna.losttales.client.progression.ResetStatuePage;
import com.ninuna.losttales.client.progression.SkillsPage;
import com.ninuna.losttales.config.client.ServerSettingsPage;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.gui.hud.placement.HudPlacementPage;
import com.ninuna.losttales.gui.screen.character.CharacterEditorPage;
import com.ninuna.losttales.gui.screen.character.CharactersPage;
import com.ninuna.losttales.gui.screen.fellowship.FellowshipPage;
import com.ninuna.losttales.gui.screen.missive.MissiveBoardPage;
import com.ninuna.losttales.gui.screen.missive.MissiveLetterPage;
import com.ninuna.losttales.gui.screen.quest.QuestJournalPage;
import com.ninuna.losttales.gui.screen.waystone.WaystonePage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class ViewFileFixtures {
    static final Set<String> PAGES = new HashSet<String>(Arrays.asList(
            NewPage.PAGE_ID, QuestJournalPage.PAGE_ID, FellowshipPage.PAGE_ID,
            LostTalesMapPage.PAGE_ID, CharactersPage.PAGE_ID,
            SkillsPage.PAGE_ID, ClientSettingsPage.PAGE_ID,
            MotionLabPage.PAGE_ID, HudPlacementPage.PAGE_ID,
            ServerSettingsPage.PAGE_ID));
    static final Set<String> GAME_PAGES = new HashSet<String>(Arrays.asList(
            WaystonePage.PAGE_ID, MissiveBoardPage.PAGE_ID,
            MissiveLetterPage.PAGE_ID, ResetStatuePage.PAGE_ID,
            CharacterEditorPage.PAGE_ID));
    static final Set<String> SETS = new HashSet<String>(Arrays.asList(
            ViewDefaults.CHAT, ViewDefaults.FELLOWSHIP_CHATS));

    static final ViewFile.Known GAME_IDS = new ViewFile.Known() {
        @Override
        public boolean isPage(String id) {
            return PAGES.contains(id) || GAME_PAGES.contains(id);
        }

        @Override
        public boolean opensByGame(String id) {
            return GAME_PAGES.contains(id);
        }

        @Override
        public boolean isSet(String name) {
            return SETS.contains(name);
        }
    };

    private ViewFileFixtures() {}

    static DataFiles.Result<ViewFile> bundled() {
        return DataFiles.readBundled(ViewFiles.CLASSPATH, ViewFiles.INDEX,
                ViewFiles.LIST_KEY, ViewFiles.kind(GAME_IDS));
    }

    public static void useBundled() {
        DataFiles.Result<ViewFile> bundled = bundled();
        if (!bundled.problems.isEmpty()) {
            throw new IllegalStateException("the mod's view files: "
                    + bundled.problems);
        }
        ViewDefaults.use(bundled.values);
    }
}
