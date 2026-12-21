package com.ninuna.losttales.progression;

import com.ninuna.losttales.progression.skill.SkillAct;

public enum GrantSource {
    ACT,
    FINISHED_QUEST,
    // A LOTR region or waypoint, a map marker or a waystone.
    FIRST_FIND,
    QUEST,
    GIVE;

    public static GrantSource of(SkillAct act) {
        if (act == SkillAct.QUEST) {
            return FINISHED_QUEST;
        }
        return act == SkillAct.DISCOVER ? FIRST_FIND : ACT;
    }

    public boolean isCapped(HourlyCap cap) {
        switch (this) {
            case ACT:
                return true;
            case FINISHED_QUEST:
                return cap == null || !cap.finishedQuestsPass();
            case FIRST_FIND:
                return cap == null || !cap.firstFindsPass();
            default:
                return false;
        }
    }

    public double allow(RepeatMemory memory, String skillId, double amount, HourlyCap cap,
                        long nowMillis) {
        if (!isCapped(cap) || cap == null) {
            return amount;
        }
        return memory.allowWithinHour(skillId, amount, cap.amount(), nowMillis);
    }
}
