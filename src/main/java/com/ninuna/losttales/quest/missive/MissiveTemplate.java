package com.ninuna.losttales.quest.missive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MissiveTemplate {
    private final String id;
    private final String kind;
    private final String targetParam;
    private final String target;
    private final int leastCount;
    private final int mostCount;
    private final int experience;
    private final List<String> titles;
    private final List<String> issuers;
    private final List<String> flavours;
    private final boolean written;

    public MissiveTemplate(String id, String kind, String targetParam, String target,
                           int leastCount, int mostCount, int experience,
                           List<String> titles, List<String> issuers,
                           List<String> flavours, boolean written) {
        this.id = id == null ? "" : id;
        this.kind = kind == null ? "" : kind;
        this.targetParam = targetParam == null ? "" : targetParam;
        this.target = target == null ? "" : target;
        this.leastCount = leastCount;
        this.mostCount = mostCount;
        this.experience = experience;
        this.titles = copy(titles);
        this.issuers = copy(issuers);
        this.flavours = copy(flavours);
        this.written = written;
    }

    public String getId() {
        return this.id;
    }

    public String getKind() {
        return this.kind;
    }

    public boolean isKill() {
        return LostTalesMissiveObjectiveData.TYPE_KILL.equals(this.kind);
    }

    public String getTargetParam() {
        return this.targetParam;
    }

    public String getTarget() {
        return this.target;
    }

    public int getLeastCount() {
        return this.leastCount;
    }

    public int getMostCount() {
        return this.mostCount;
    }

    public int getExperience() {
        return this.experience;
    }

    public List<String> getTitles() {
        return this.titles;
    }

    public List<String> getIssuers() {
        return this.issuers;
    }

    public List<String> getFlavours() {
        return this.flavours;
    }

    public boolean isWritten() {
        return this.written;
    }

    private static List<String> copy(List<String> values) {
        return Collections.unmodifiableList(values == null ? new ArrayList<String>()
                : new ArrayList<String>(values));
    }
}
