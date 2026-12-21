package com.ninuna.losttales.client.chat;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

final class ChatLineFilter {
    private final Set<ConversationPage> pages;
    private final Set<ConversationPage> mentionPages;
    private final boolean includeUntracked;

    private ChatLineFilter(Set<ConversationPage> pages, Set<ConversationPage> mentionPages,
                           boolean includeUntracked) {
        this.pages = pages;
        this.mentionPages = mentionPages;
        this.includeUntracked = includeUntracked;
    }

    static ChatLineFilter of(ConversationPage page) {
        if (page == null) {
            return new ChatLineFilter(Collections.<ConversationPage>emptySet(),
                    Collections.<ConversationPage>emptySet(), false);
        }
        return new ChatLineFilter(Collections.singleton(ConversationPage.viewedConversation(page)),
                Collections.<ConversationPage>emptySet(),
                page.getChannel() == ClientChatChannelViews.SYSTEM_LINE_VIEW);
    }

    static ChatLineFilter of(Collection<ConversationPage> pages,
                             Collection<ConversationPage> mentionPages) {
        Set<ConversationPage> set = new HashSet<ConversationPage>();
        boolean untracked = false;
        if (pages != null) {
            for (ConversationPage page : pages) {
                if (page != null) {
                    set.add(ConversationPage.viewedConversation(page));
                    untracked |= page.getChannel()
                            == ClientChatChannelViews.SYSTEM_LINE_VIEW;
                }
            }
        }
        Set<ConversationPage> mentions = new HashSet<ConversationPage>();
        if (mentionPages != null) {
            for (ConversationPage page : mentionPages) {
                if (page != null) {
                    mentions.add(ConversationPage.viewedConversation(page));
                }
            }
        }
        return new ChatLineFilter(set, mentions, untracked);
    }

    boolean isEmpty() {
        return this.pages.isEmpty() && this.mentionPages.isEmpty()
                && !this.includeUntracked;
    }

    ConversationPage only() {
        return this.pages.size() == 1 && this.mentionPages.isEmpty()
                && !this.includeUntracked ? this.pages.iterator().next() : null;
    }

    boolean accepts(ConversationPage page) {
        return page == null ? this.includeUntracked
                : this.pages.contains(ConversationPage.viewedConversation(page));
    }

    boolean accepts(ConversationPage page, boolean addressed) {
        return accepts(page) || (addressed && page != null
                && this.mentionPages.contains(ConversationPage.viewedConversation(page)));
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof ChatLineFilter)) {
            return false;
        }
        ChatLineFilter filter = (ChatLineFilter)other;
        return filter.pages.equals(this.pages)
                && filter.mentionPages.equals(this.mentionPages)
                && filter.includeUntracked == this.includeUntracked;
    }

    @Override
    public int hashCode() {
        return (this.pages.hashCode() * 31 + this.mentionPages.hashCode()) * 31
                + (this.includeUntracked ? 1 : 0);
    }
}
