package com.ninuna.losttales.config.server;

import com.ninuna.losttales.config.NextStartOptions;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ServerConfigApplyResult {

    public static final String WORDS = "losttales.config.";
    public static final String NO_FILE = WORDS + "no_file";
    public static final String RESTARTED_DISCORD = WORDS + "restarted.discord_bridge";
    public static final String RESTARTED_CHAT_ACCESS = WORDS + "restarted.chat_access";

    public static final class Refusal {
        private final String name;
        private final String reasonKey;
        private final List<String> reasonArguments;

        public Refusal(String name, String reasonKey, String... reasonArguments) {
            this.name = name == null ? "" : name;
            this.reasonKey = reasonKey == null ? "" : reasonKey;
            List<String> arguments = new ArrayList<String>();
            if (reasonArguments != null) {
                for (String argument : reasonArguments) {
                    arguments.add(argument == null ? "" : argument);
                }
            }
            this.reasonArguments = Collections.unmodifiableList(arguments);
        }

        public String getName() {
            return this.name;
        }

        public String getReasonKey() {
            return this.reasonKey;
        }

        public List<String> getReasonArguments() {
            return this.reasonArguments;
        }

        public String reason(LostTalesWords words) {
            return words.format(this.reasonKey, this.reasonArguments.toArray());
        }
    }

    private final List<String> applied;
    private final List<Refusal> refused;
    private final List<String> restarted;
    private final String message;

    public ServerConfigApplyResult(List<String> applied, List<Refusal> refused,
                                   List<String> restarted, String message) {
        this.applied = Collections.unmodifiableList(new ArrayList<String>(
                applied == null ? Collections.<String>emptyList() : applied));
        this.refused = Collections.unmodifiableList(new ArrayList<Refusal>(
                refused == null ? Collections.<Refusal>emptyList() : refused));
        this.restarted = Collections.unmodifiableList(new ArrayList<String>(
                restarted == null ? Collections.<String>emptyList() : restarted));
        this.message = message == null ? "" : message;
    }

    public static ServerConfigApplyResult refusedOutright(String message) {
        return new ServerConfigApplyResult(null, null, null, message);
    }

    public List<String> getApplied() {
        return this.applied;
    }

    public List<String> getAppliedNow() {
        return split(false);
    }

    public List<String> getWaiting() {
        return split(true);
    }

    private List<String> split(boolean waiting) {
        List<String> names = new ArrayList<String>();
        for (String name : this.applied) {
            if (NextStartOptions.waitsForNextStart(name) == waiting) {
                names.add(name);
            }
        }
        return names;
    }

    public List<Refusal> getRefused() {
        return this.refused;
    }

    public List<String> getRestarted() {
        return this.restarted;
    }

    public String getMessage() {
        return this.message;
    }

    public String restartedIn(LostTalesWords words) {
        StringBuilder joined = new StringBuilder();
        for (String key : this.restarted) {
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(words.format(key));
        }
        return joined.toString();
    }
}
