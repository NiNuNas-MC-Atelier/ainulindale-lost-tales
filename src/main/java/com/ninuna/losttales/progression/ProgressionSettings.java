package com.ninuna.losttales.progression;

import com.ninuna.losttales.config.LostTalesConfig;

public final class ProgressionSettings {
    private ProgressionSettings() {}

    public static SkillCurve curve() {
        return new SkillCurve(LostTalesConfig.skillCurveFirstLevel,
                LostTalesConfig.skillCurveGrowthPercent);
    }

    public static CharacterLevelRule characterRule() {
        return new CharacterLevelRule(LostTalesConfig.characterLevelBase,
                LostTalesConfig.characterLevelStep);
    }

    public static int pointsPerLevel() {
        return LostTalesConfig.perkPointsPerLevel;
    }

    public static HourlyCap hourlyCap() {
        return new HourlyCap(LostTalesConfig.skillHourlyCap,
                LostTalesConfig.finishedQuestsPassHourlyCap,
                LostTalesConfig.firstFindsPassHourlyCap);
    }

    public static RepeatRule repeatRule() {
        return new RepeatRule(LostTalesConfig.repeatsCountedInFull,
                LostTalesConfig.repeatShrinkPercent, LostTalesConfig.repeatFloorPercent,
                LostTalesConfig.repeatRecoverySeconds);
    }
}
