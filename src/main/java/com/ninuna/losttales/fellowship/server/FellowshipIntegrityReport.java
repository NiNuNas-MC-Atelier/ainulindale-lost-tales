package com.ninuna.losttales.fellowship.server;

// A check counts what a repair would remove. A repair counts what it removed.
public final class FellowshipIntegrityReport {

    private final int members;
    private final int invitations;
    private final int marks;

    FellowshipIntegrityReport(int members, int invitations, int marks) {
        this.members = members;
        this.invitations = invitations;
        this.marks = marks;
    }

    public int getMembers() {
        return this.members;
    }

    public int getInvitations() {
        return this.invitations;
    }

    public int getMarks() {
        return this.marks;
    }

    public boolean isClean() {
        return this.members == 0 && this.invitations == 0 && this.marks == 0;
    }
}
