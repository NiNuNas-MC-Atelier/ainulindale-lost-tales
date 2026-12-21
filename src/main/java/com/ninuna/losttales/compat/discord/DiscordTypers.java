package com.ninuna.losttales.compat.discord;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DiscordTypers {
    static final long SHOWN_MILLIS = 10000L;
    static final long RESEND_MILLIS = 5000L;
    static final int MAX_TYPERS = 64;

    static final class Typer {
        final String discordChannelId;
        final String authorId;
        final String name;
        long until;
        long nextSend;

        Typer(String discordChannelId, String authorId, String name) {
            this.discordChannelId = discordChannelId;
            this.authorId = authorId;
            this.name = name;
        }
    }

    private final Map<String, Typer> typers = new LinkedHashMap<String, Typer>();

    synchronized Typer typing(String discordChannelId, String authorId, String name,
                              long now) {
        String key = discordChannelId + ">" + authorId;
        Typer typer = this.typers.remove(key);
        if (typer == null) {
            typer = new Typer(discordChannelId, authorId, name);
        }
        typer.until = now + SHOWN_MILLIS;
        this.typers.put(key, typer);
        Iterator<String> oldest = this.typers.keySet().iterator();
        while (this.typers.size() > MAX_TYPERS && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
        if (now < typer.nextSend) {
            return null;
        }
        typer.nextSend = now + RESEND_MILLIS;
        return typer;
    }

    synchronized List<Typer> due(long now) {
        List<Typer> due = new ArrayList<Typer>();
        Iterator<Typer> each = this.typers.values().iterator();
        while (each.hasNext()) {
            Typer typer = each.next();
            if (now >= typer.until) {
                each.remove();
            } else if (now >= typer.nextSend) {
                typer.nextSend = now + RESEND_MILLIS;
                due.add(typer);
            }
        }
        return due;
    }

    synchronized Typer stopped(String discordChannelId, String authorId) {
        return this.typers.remove(discordChannelId + ">" + authorId);
    }

    synchronized void clear() {
        this.typers.clear();
    }
}
