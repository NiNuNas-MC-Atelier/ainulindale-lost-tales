package com.ninuna.losttales.command;

import com.ninuna.losttales.util.LostTalesLog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

final class ReloadAnswer {
    static final String SAY = "chat.losttales.command.reload.";
    static final int MOST_REASONS = 64;

    private ReloadAnswer() {}

    interface Reader {
        Outcome read(ReloadKind kind);

        void spread(ReloadKind kind);
    }

    static final class Outcome {
        final ReloadKind kind;
        final Object[] counts;
        final List<String> reasons;
        final String failure;
        String unsent;

        private Outcome(ReloadKind kind, Object[] counts, List<String> reasons, String failure) {
            this.kind = kind;
            this.counts = counts == null ? new Object[0] : counts;
            this.reasons = Collections.unmodifiableList(new ArrayList<String>(
                    reasons == null ? Collections.<String>emptyList() : reasons));
            this.failure = failure;
        }

        static Outcome read(ReloadKind kind, List<String> reasons, Object... counts) {
            return new Outcome(kind, counts, reasons, null);
        }

        static Outcome failed(ReloadKind kind, String why) {
            return new Outcome(kind, null, null, why == null ? "" : why);
        }
    }

    static List<Outcome> run(List<ReloadKind> kinds, Reader reader) {
        List<Outcome> outcomes = new ArrayList<Outcome>();
        for (ReloadKind kind : kinds) {
            Outcome outcome;
            try {
                outcome = reader.read(kind);
            } catch (RuntimeException failure) {
                LostTalesLog.warning("Could not reload the %s, they stay as they were: %s",
                        kind.id, failure.toString());
                outcomes.add(Outcome.failed(kind, describe(failure)));
                continue;
            }
            try {
                reader.spread(kind);
            } catch (RuntimeException failure) {
                LostTalesLog.warning("Reloaded the %s, but could not send them to everyone: %s",
                        kind.id, failure.toString());
                outcome.unsent = describe(failure);
            }
            outcomes.add(outcome);
        }
        return outcomes;
    }

    static List<IChatComponent> lines(List<Outcome> outcomes) {
        List<IChatComponent> lines = new ArrayList<IChatComponent>();
        int said = 0;
        for (Outcome outcome : outcomes) {
            IChatComponent kind = LostTalesCommandBase.words(outcome.kind.wordsKey);
            if (outcome.failure != null) {
                lines.add(LostTalesCommandBase.line(EnumChatFormatting.RED, SAY + "failed",
                        kind, outcome.failure));
                continue;
            }
            IChatComponent counts = LostTalesCommandBase.words(outcome.kind.countKey,
                    outcome.counts);
            if (outcome.reasons.isEmpty()) {
                lines.add(LostTalesCommandBase.line(EnumChatFormatting.GREEN, SAY + "done",
                        kind, counts));
            } else {
                lines.add(LostTalesCommandBase.line(EnumChatFormatting.YELLOW, SAY + "left_out",
                        kind, counts));
                int shown = Math.max(0, Math.min(outcome.reasons.size(), MOST_REASONS - said));
                for (int index = 0; index < shown; index++) {
                    lines.add(LostTalesCommandBase.line(EnumChatFormatting.GRAY,
                            SAY + "reason", outcome.reasons.get(index)));
                }
                said += shown;
                if (outcome.reasons.size() > shown) {
                    lines.add(LostTalesCommandBase.line(EnumChatFormatting.GRAY, SAY + "more",
                            Integer.valueOf(outcome.reasons.size() - shown)));
                }
            }
            if (outcome.unsent != null) {
                lines.add(LostTalesCommandBase.line(EnumChatFormatting.RED, SAY + "unsent",
                        outcome.unsent));
            }
            if (outcome.kind.noteKey != null) {
                lines.add(LostTalesCommandBase.line(EnumChatFormatting.GRAY,
                        outcome.kind.noteKey));
            }
        }
        return lines;
    }

    private static String describe(RuntimeException failure) {
        String message = failure.getMessage();
        return message == null || message.trim().length() == 0
                ? failure.getClass().getSimpleName() : message.trim();
    }
}
