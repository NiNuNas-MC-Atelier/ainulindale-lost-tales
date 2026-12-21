package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.TabSelection;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowDrawing;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowSplit;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.client.window.WindowView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.StatCollector;

public final class ChatPageActions {
    private final ChatInputBar bar;
    private final ChatInputCompletion completion;
    private final ChatComposer composer;
    private Minecraft mc;
    private GuiTextField field;
    private ConversationPage lastSelected;

    ChatPageActions(ChatInputBar bar, ChatInputCompletion completion,
                   ChatComposer composer) {
        this.bar = bar;
        this.completion = completion;
        this.composer = composer;
    }

    void bind(Minecraft mc, GuiTextField field) {
        this.mc = mc;
        this.field = field;
        this.lastSelected = ClientChatChannelState.getSelected();
    }

    private void swapDraft(ConversationPage previous, ConversationPage selected) {
        if (this.field == null) {
            return;
        }
        ClientChatChannelState.endSentBrowse();
        if (previous != null) {
            ClientChatChannelState.setDraft(previous, this.field.getText());
        }
        this.field.setText(ClientChatChannelState.getDraft(selected));
        this.field.setCursorPositionEnd();
    }

    void syncSelection() {
        ConversationPage selected = ClientChatChannelState.getSelected();
        TabSelection.prune();
        if (TabSelection.windowId() != null
                && !TabSelection.isSelected(selected)) {
            TabSelection.clear();
        }
        boolean moved = false;
        Window holding = WindowLayout.windowOf(selected);
        if (WindowLayout.showsPage(holding)
                || holding != null && !WindowView.shows(selected)) {
            ConversationPage elsewhere = frontConversationElsewhere();
            if (elsewhere != null) {
                ClientChatChannelState.lendInput(elsewhere);
                selected = ClientChatChannelState.getSelected();
                moved = true;
            }
        }
        if (!WindowLayout.showsPage(WindowLayout.windowOf(selected))) {
            WindowLayout.setActiveTab(selected);
        }
        if (!selected.equals(this.lastSelected)) {
            ConversationPage previous = this.lastSelected;
            this.lastSelected = selected;
            this.completion.dismissCompletion();
            ClientChatChannelViews.dismissSeenDivider(previous);
            Window selectedWindow = WindowLayout.windowOf(selected);
            if (selectedWindow != null && !moved) {
                WindowLayout.raise(selectedWindow.getId());
            }
            this.bar.updateInputBounds();
            swapDraft(previous, selected);

        }
        List<Window> windows = WindowLayout.windows();
        for (int index = 0; index < windows.size(); index++) {
            Window window = windows.get(index);
            WindowPage shown = ChatFrame.activeTab(window,
                    ChatFrame.visibleTabs(window));
            ConversationPage front = ConversationPage.from(shown);
            if (front != null) {
                ClientChatChannelViews.markViewed(front);
            }
            WindowSplit split = shown == null ? null : window.splitOf(shown);
            ConversationPage beside = WindowDrawing.shows(split, shown)
                    ? ConversationPage.from(split.other(shown)) : null;
            if (beside != null) {
                ClientChatChannelViews.markViewed(beside);
            }
        }
    }

    private static ConversationPage frontConversationElsewhere() {
        List<Window> stacked = WindowLayout.stacked();
        for (int index = stacked.size() - 1; index >= 0; index--) {
            Window window = stacked.get(index);
            ConversationPage front = ConversationPage.from(ChatFrame.activeTab(window,
                    ChatFrame.visibleTabs(window)));
            if (front != null && ClientChatChannelState.isSelectable(front)) {
                return front;
            }
        }
        return null;
    }

    public void selectWindow(Window window) {
        if (window == null) {
            return;
        }
        WindowPage front = ChatFrame.activeTab(window,
                ChatFrame.visibleTabs(window));
        if (front instanceof OtherPage) {
            WindowLayout.raise(window.getId());
            return;
        }
        if (front != null && !front.equals(
                ClientChatChannelState.getSelected())) {
            selectChannel(front);
        }
    }

    public void selectChannel(WindowPage picked) {
        if (picked instanceof OtherPage) {
            Window holding = WindowLayout.holds(picked)
                    ? WindowLayout.windowOf(picked) : null;
            if (holding != null) {
                WindowLayout.setActiveTab(picked);
                WindowLayout.raise(holding.getId());
            } else {
                WindowLayout.showPage((OtherPage)picked);
            }
            syncSelection();
            return;
        }
        ConversationPage page = ConversationPage.from(picked);
        this.composer.onPageSelected(page);
        ClientChatChannelState.select(page);
        if (page != null && page.equals(ClientChatChannelState.getSelected())) {
            WindowLayout.setActiveTab(page);
        }
        syncSelection();
        this.field.setFocused(true);
        this.completion.invalidateMentionCandidates();
    }

    ConversationPage openWhisperPage(String account) {
        String[] played = ClientChatChannelState.playedBy(account);
        return played == null ? openWhisperPage(account, "")
                : openWhisperPage(played[0], played[1]);
    }

    ConversationPage openWhisperPage(String account, String identity) {
        String name = account == null ? "" : account.trim();
        if (name.length() == 0) {
            return null;
        }
        if (this.mc.thePlayer != null && name.equalsIgnoreCase(
                this.mc.thePlayer.getCommandSenderName())) {
            this.bar.showNotice(StatCollector.translateToLocal(
                    "chat.losttales.whisper.self"));
            return null;
        }
        Window current = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        ConversationPage page = ChatLayout.openWhisper(name, identity,
                current == null ? null : current.getId());
        if (page != null) {
            selectChannel(page);
        }
        return page;
    }

    void closeWindow(Window window) {
        if (window == null
                || !WindowLayout.closeWindow(window.getId())) {
            return;
        }
        TabSelection.prune();
        syncSelection();
    }

    void closeTab(WindowPage page) {
        ConversationPage conversation = ConversationPage.from(page);
        if (conversation != null ? ClientChatChannelState.close(conversation)
                : WindowLayout.close(page)) {
            TabSelection.clear();
            syncSelection();
        }
    }

    void closeMarkedOrActiveTabs() {
        if (!TabSelection.isGroup()) {
            closeTab(ClientChatChannelState.getSelected());
            return;
        }
        List<WindowPage> marked = TabSelection.selectedIn(
                WindowLayout.window(TabSelection.windowId()));
        boolean closed = false;
        for (int index = 0; index < marked.size(); index++) {
            ConversationPage conversation = ConversationPage.from(marked.get(index));
            closed |= conversation != null
                    ? ClientChatChannelState.close(conversation)
                    : WindowLayout.close(marked.get(index));
        }
        if (closed) {
            TabSelection.clear();
            syncSelection();
        }
    }
}
