import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/**
 * Messenger-style staff messages: a list of chats on the left (their department's group chat,
 * every department's group chat for the administrator, plus one-to-one chats) and the open chat on the right with bubbles, a typing
 * indicator and a text box. Messages between the demo logins (admin, receptionist, staff) are
 * real and saved; other team members answer automatically.
 */
public class MessagesPanel extends VBox {
    private final Main main;
    private final String me;
    private final VBox chatList = new VBox(2);
    private final VBox messages = new VBox(6);
    private final ScrollPane messageScroll = new ScrollPane(messages);
    private final Label chatTitle = new Label();
    private final Label chatSub = new Label();
    private final Button resetChat = new Button("End & reset chat");
    private final MenuButton deleteGroup = new MenuButton("\u22EE");   // three dots (up and down): group settings
    private final StackPane chatAvatar = new StackPane();
    private final TextField input = new TextField();
    private final TextField search = new TextField();
    private String open;
    /** "Team" (staff and management chats) or "Customers" (guests asking for a receptionist). */
    private String tab = "Team";
    /** Admin: the Groups tab shows deleted groups (history) instead of the live ones. */
    private boolean showHistory;
    /** Feedback tab (receptionist, manager, admin): feedback shows here like a chat list. */
    private FeedbackStore.Feedback openFeedback;
    private final VBox feedbackPane = new VBox(14);
    private FeedbackPanel feedbackHelper;
    private HBox body;
    private VBox rightCard;
    private final java.util.Map<String, ToggleButton> tabButtons = new java.util.LinkedHashMap<>();

    private static final String SEND = "M2,21 L23,12 2,3 2,10 17,12 2,14 Z";
    private static final String GROUP = "M9,11 a3.5,3.5 0 1,0 -0.01,0 Z M16,11 a3,3 0 1,0 -0.01,0 Z M2,20 c0,-3.5 3.2,-5.5 7,-5.5 s7,2 7,5.5 Z "
            + "M15.5,14.6 c3.3,0 6.5,1.8 6.5,5.4 h-4.5 c0,-2.2 -0.8,-3.9 -2,-5.4 Z";

    public MessagesPanel(Main main) {
        this.main = main;
        StaffData.Staff mine = StaffData.forAccount(main.getSignedInUser());
        me = mine != null ? mine.name() : "Andrea Villanueva";
        getStyleClass().addAll("apple-page", "messages-page");
        setSpacing(16);

        // ---------- Left: chats ----------
        Label title = new Label("Chats");
        title.getStyleClass().add("summary-title");
        Button compose = new Button("+");
        compose.getStyleClass().add("compose-button");
        compose.setTooltip(new Tooltip("New message"));
        compose.setId("new-message");
        compose.setOnAction(e -> newMessage());
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(8, title, g, compose);
        top.setAlignment(Pos.CENTER_LEFT);
        search.setPromptText("Search chats or people");
        search.getStyleClass().add("chat-search");
        search.textProperty().addListener((obs, o, n) -> {
            if (tab.equals("Feedback")) showFeedbackTab();
            else refreshList();
        });
        ScrollPane listScroll = new ScrollPane(chatList);
        listScroll.setFitToWidth(true);
        listScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        listScroll.getStyleClass().add("chat-scroll");
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        HBox tabs = new HBox(6);
        tabs.setAlignment(Pos.CENTER_LEFT);
        ToggleGroup tabGroup = new ToggleGroup();
        for (String t : new String[]{"Team", "Groups", "Customers", "Feedback"}) {
            ToggleButton b = new ToggleButton(t);
            b.getStyleClass().add("filter-chip");
            b.setToggleGroup(tabGroup);
            b.setId("messages-tab-" + t.toLowerCase());
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setSelected(t.equals(tab));
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                tab = t;
                open = null;
                showHistory = false;
                refreshData();
            });
            tabButtons.put(t, b);
            tabs.getChildren().add(b);
        }
        // Customers tab only for receptionists and the admin.
        if (!MessageStore.answersGuests(me)) {
            tabs.getChildren().remove(tabButtons.remove("Customers"));
        }
        // Feedback tab: receptionists, managers and the admin.
        Role r0 = main.getRole();
        if (r0 != Role.RECEPTIONIST && r0 != Role.MANAGER && r0 != Role.ADMIN) {
            tabs.getChildren().remove(tabButtons.remove("Feedback"));
        }
        // One fixed line of tabs that share the width (smaller chips so four fit).
        tabs.getStyleClass().add("chat-tabs");
        tabs.setSpacing(4);
        for (Node n : tabs.getChildren()) {
            HBox.setHgrow(n, Priority.ALWAYS);
            ((Region) n).setMaxWidth(Double.MAX_VALUE);
        }
        VBox left = new VBox(12, top, tabs, search, listScroll);
        left.getStyleClass().addAll("apple-card", "chat-list-card");
        left.setPrefWidth(350);
        left.setMinWidth(330);
        left.setMaxWidth(360);

        // ---------- Right: open chat ----------
        chatAvatar.getStyleClass().add("chat-head-avatar");
        chatAvatar.setMinSize(42, 42);
        chatAvatar.setMaxSize(42, 42);
        chatTitle.getStyleClass().add("summary-room");
        chatSub.getStyleClass().add("summary-muted");
        // The assistant's chat button sits here, top right of the open chat (not floating over the page).
        SVGPath bubbleIcon = new SVGPath();
        bubbleIcon.setContent("M12,3 C6.5,3 2,6.9 2,11.6 c0,2.6 1.4,5 3.6,6.5 L5,22 l4.1,-2.2 c0.9,0.2 1.9,0.4 2.9,0.4 5.5,0 10,-3.9 10,-8.6 S17.5,3 12,3 Z");
        bubbleIcon.getStyleClass().add("chat-launcher-icon");
        bubbleIcon.setScaleX(0.8);
        bubbleIcon.setScaleY(0.8);
        Button assistant = new Button();
        assistant.setGraphic(new Group(bubbleIcon));
        assistant.getStyleClass().addAll("chat-launcher", "chat-head-launcher");
        assistant.setId("messages-assistant");
        assistant.setMinSize(44, 44);
        assistant.setMaxSize(44, 44);
        assistant.setTooltip(new Tooltip("Ask the hotel assistant"));
        assistant.setOnAction(e -> main.openChat());
        Region headGap = new Region();
        HBox.setHgrow(headGap, Priority.ALWAYS);
        deleteGroup.getStyleClass().add("group-menu");
        deleteGroup.setId("group-menu");
        deleteGroup.setTooltip(new Tooltip("Group settings"));
        deleteGroup.setMinWidth(Region.USE_PREF_SIZE);
        MenuItem rename = new MenuItem("Change group name");
        rename.setId("group-rename");
        rename.setOnAction(e -> renameOpenGroup());
        MenuItem addPeople = new MenuItem("Add people");
        addPeople.setId("group-add");
        addPeople.setOnAction(e -> addToOpenGroup());
        MenuItem removePeople = new MenuItem("Remove people");
        removePeople.setId("group-remove");
        removePeople.setOnAction(e -> removeFromOpenGroup());
        MenuItem delete = new MenuItem("Delete group");
        delete.setId("delete-group");
        delete.getStyleClass().add("danger-item");
        delete.setOnAction(e -> deleteOpenGroup());
        deleteGroup.getItems().addAll(rename, addPeople, removePeople, new SeparatorMenuItem(), delete);
        resetChat.getStyleClass().add("pill-danger");
        resetChat.setId("reset-chat");
        resetChat.setMinWidth(Region.USE_PREF_SIZE);
        resetChat.setOnAction(e -> resetOpenChat());
        HBox head = new HBox(12, chatAvatar, new VBox(1, chatTitle, chatSub), headGap, resetChat, deleteGroup, assistant);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("chat-head");

        messages.setPadding(new Insets(14, 18, 14, 18));
        messageScroll.setFitToWidth(true);
        messageScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        messageScroll.getStyleClass().add("chat-scroll");
        VBox.setVgrow(messageScroll, Priority.ALWAYS);
        messages.heightProperty().addListener((obs, o, h) -> messageScroll.setVvalue(1));
        SmoothScroll.apply(messageScroll);

        input.setPromptText("Aa");
        input.setId("staff-chat-input");
        input.getStyleClass().add("chat-input");
        HBox.setHgrow(input, Priority.ALWAYS);
        SVGPath sendIcon = new SVGPath();
        sendIcon.setContent(SEND);
        sendIcon.getStyleClass().add("chat-send-icon");
        sendIcon.setScaleX(0.8);
        sendIcon.setScaleY(0.8);
        Button send = new Button();
        send.setGraphic(new Group(sendIcon));
        send.getStyleClass().add("chat-send");
        send.setId("staff-chat-send");
        send.setMinSize(38, 38);
        send.disableProperty().bind(input.textProperty().isEmpty());
        send.setOnAction(e -> send());
        input.setOnAction(e -> send());
        HBox composer = new HBox(8, input, send);
        composer.setAlignment(Pos.CENTER);
        composer.getStyleClass().add("chat-input-row");

        VBox right = new VBox(0, head, messageScroll, composer);
        right.getStyleClass().addAll("apple-card", "chat-open-card");
        HBox.setHgrow(right, Priority.ALWAYS);

        rightCard = right;
        feedbackPane.getStyleClass().addAll("apple-card", "chat-open-card", "msg-feedback-pane");
        HBox.setHgrow(feedbackPane, Priority.ALWAYS);
        body = new HBox(16, left, right);
        body.setPrefHeight(620);
        body.setMinHeight(520);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().add(body);

        refreshData();
    }

    // =================================================================
    // List
    // =================================================================

    public void refreshData() {
        if (tab.equals("Feedback")) {
            updateTabCounts();
            showFeedbackTab();
            return;
        }
        if (body.getChildren().contains(feedbackPane)) body.getChildren().set(1, rightCard);
        List<String> ids = inTab();
        if (open == null || !ids.contains(open)) open = ids.isEmpty() ? null : ids.get(0);
        updateTabCounts();
        refreshList();
        showChat();
    }

    /** The chats in the current tab: team chats, or customer chats. */
    private List<String> inTab() {
        List<String> ids = new java.util.ArrayList<>();
        for (String id : MessageStore.conversationsFor(me)) {
            if (!tabOf(id).equals(tab)) continue;
            // Deleted groups live behind the admin's small History button, not in the normal list.
            boolean history = MessageStore.isDeletedGroup(id) || MessageStore.isGuestHistory(id);
            if (history != showHistory) continue;
            ids.add(id);
        }
        // Sorted into sections (see sectionOf); the list keeps newest-first inside each section.
        ids.sort(java.util.Comparator.comparingInt(this::sectionRank));
        return ids;
    }

    /** Section headings so groups, admin views, direct messages and history aren't mixed. */
    private String sectionOf(String id) {
        if (MessageStore.isGuest(id) || MessageStore.isGuestHistory(id)) return null;
        if (MessageStore.isDeletedGroup(id)) return "Deleted groups  \u00b7  history (read only)";
        if (MessageStore.isCustom(id)) return member(id) ? "Your groups" : "Other groups  \u00b7  admin view (read only)";
        if (MessageStore.isGroup(id)) return member(id) ? "Your department" : "Other departments  \u00b7  admin view";
        return "Direct messages";
    }

    private int sectionRank(String id) {
        if (MessageStore.isGuest(id) || MessageStore.isGuestHistory(id)) return 0;
        if (MessageStore.isDeletedGroup(id)) return 3;
        if (MessageStore.isCustom(id)) return member(id) ? 0 : 1;
        if (MessageStore.isGroup(id)) return member(id) ? 0 : 1;
        return 2;
    }

    private static String tabOf(String id) {
        if (MessageStore.isGuest(id) || MessageStore.isGuestHistory(id)) return "Customers";
        if (MessageStore.isCustom(id) || MessageStore.isDeletedGroup(id)) return "Groups";
        return "Team";
    }

    private boolean member(String id) {
        return MessageStore.participants(id).contains(me);
    }

    private void updateTabCounts() {
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        for (String id : MessageStore.conversationsFor(me)) {
            if (MessageStore.isCustom(id) && !member(id)) continue;   // admin view: not counted as unread
            counts.merge(tabOf(id), MessageStore.unread(me, id), Integer::sum);
        }
        int fresh = 0;
        for (FeedbackStore.Feedback f : visibleFeedback()) if (f.status.equals("New")) fresh++;
        counts.put("Feedback", fresh);
        tabButtons.forEach((t, b) -> {
            int n = counts.getOrDefault(t, 0);
            b.setText(n > 0 ? t + " (" + n + ")" : t);
        });
    }

    private void refreshList() {
        if (tab.equals("Feedback")) {   // the Feedback tab has its own list
            showFeedbackTab();
            return;
        }
        chatList.getChildren().clear();
        String filter = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        if (tab.equals("Customers") && filter.isEmpty() && MessageStore.isAdmin(me)) {
            HBox bar = new HBox(8);
            bar.setAlignment(Pos.CENTER_LEFT);
            if (showHistory) {
                Button back = new Button("\u2039  Back to customers");
                back.getStyleClass().add("pill-outline");
                back.setOnAction(e -> { showHistory = false; open = null; refreshData(); });
                Label what = new Label("Ended chats \u00b7 read only");
                what.getStyleClass().add("chat-section-label");
                bar.getChildren().addAll(back, what);
            } else {
                Label what = new Label("Live customer chats");
                what.getStyleClass().add("chat-section-label");
                Region push = new Region();
                HBox.setHgrow(push, Priority.ALWAYS);
                Button history = new Button("\u21BA " + MessageStore.GUEST_HISTORY.size());
                history.getStyleClass().add("history-mini");
                history.setId("customers-history");
                history.setMinWidth(Region.USE_PREF_SIZE);
                history.setTooltip(new Tooltip("History: ended customer chats (" + MessageStore.GUEST_HISTORY.size() + ")"));
                history.setOnAction(e -> { showHistory = true; open = null; refreshData(); });
                bar.getChildren().addAll(what, push, history);
            }
            chatList.getChildren().add(bar);
        }
        if (tab.equals("Groups") && filter.isEmpty()) {
            HBox bar = new HBox(8);
            bar.setAlignment(Pos.CENTER_LEFT);
            if (showHistory) {
                Button back = new Button("\u2039  Back to groups");
                back.getStyleClass().add("pill-outline");
                back.setId("groups-back");
                back.setOnAction(e -> { showHistory = false; open = null; refreshData(); });
                Label what = new Label("Deleted groups \u00b7 read only");
                what.getStyleClass().add("chat-section-label");
                bar.getChildren().addAll(back, what);
            } else {
                Button make = new Button("+  New group");
                make.getStyleClass().add("pill-primary-small");
                make.setId("new-group");
                make.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(make, Priority.ALWAYS);
                make.setOnAction(e -> newGroup());
                bar.getChildren().add(make);
                if (MessageStore.isAdmin(me)) {
                    // Small history button: deleted groups (with all their messages) are kept here.
                    Button history = new Button("\u21BA " + MessageStore.DELETED_GROUPS.size());
                    history.getStyleClass().add("history-mini");
                    history.setId("groups-history");
                    history.setMinWidth(Region.USE_PREF_SIZE);
                    history.setTooltip(new Tooltip("History: deleted groups (" + MessageStore.DELETED_GROUPS.size() + ")"));
                    history.setOnAction(e -> { showHistory = true; open = null; refreshData(); });
                    bar.getChildren().add(history);
                }
            }
            chatList.getChildren().add(bar);
        }
        String lastSection = "";
        for (String id : inTab()) {
            String section = sectionOf(id);
            if (section != null && !section.equals(lastSection) && filter.isEmpty()) {
                lastSection = section;
                Label h = new Label(section);
                h.getStyleClass().add("chat-section-label");
                h.setWrapText(true);
                chatList.getChildren().add(h);
            }
            String name = MessageStore.title(id, me);
            if (!filter.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(filter)) continue;
            chatList.getChildren().add(chatRow(id, name));
        }
        // Searching for someone you haven't chatted with yet: offer to start a chat.
        if (!filter.isEmpty() && tab.equals("Team")) {
            for (StaffData.Staff s : StaffData.TEAM) {
                if (s.name().equals(me) || !s.name().toLowerCase(Locale.ROOT).contains(filter)) continue;
                String id = MessageStore.dm(me, s.name());
                if (!MessageStore.messages(id).isEmpty()) continue;
                Button start = new Button("Message " + s.name() + "  ›");
                start.getStyleClass().add("pill-link");
                start.setOnAction(e -> openChat(id));
                chatList.getChildren().add(start);
            }
        }
        if (tab.equals("Groups") && inTab().isEmpty() && filter.isEmpty()) {
            Label none = new Label(showHistory ? "No deleted groups yet."
                    : "No groups yet. Make one for your team, a shift or a project.");
            none.getStyleClass().add("summary-muted");
            none.setWrapText(true);
            chatList.getChildren().add(none);
        }
        if (chatList.getChildren().isEmpty()) {
            Label none = new Label(tab.equals("Customers")
                    ? "No customer chats yet. When a guest asks for a receptionist, it shows up here."
                    : "No chats yet. Tap + to message someone.");
            none.getStyleClass().add("summary-muted");
            none.setWrapText(true);
            chatList.getChildren().add(none);
        }
    }

    private Node chatRow(String id, String name) {
        Node avatar = avatar(id, name, 44);
        Label who = new Label(name);
        who.getStyleClass().add("chat-row-name");
        if (MessageStore.isGuest(id)) {
            String agent = MessageStore.agentOf(id);
            Label tag = new Label(agent == null ? "Waiting" : agent.equals(me) ? "You" : agent.split(" ")[0]);
            tag.getStyleClass().addAll("chat-tag", agent == null ? "waiting" : "group");
            who.setGraphic(tag);
            who.setContentDisplay(ContentDisplay.RIGHT);
            who.setGraphicTextGap(6);
        } else if (MessageStore.isGuestHistory(id)) {
            Label tag = new Label("Ended");
            tag.getStyleClass().addAll("chat-tag", "deleted");
            who.setGraphic(tag);
            who.setContentDisplay(ContentDisplay.RIGHT);
            who.setGraphicTextGap(6);
        } else if (MessageStore.isDeletedGroup(id)) {
            Label tag = new Label("Deleted");
            tag.getStyleClass().addAll("chat-tag", "deleted");
            who.setGraphic(tag);
            who.setContentDisplay(ContentDisplay.RIGHT);
            who.setGraphicTextGap(6);
        } else if (MessageStore.isGroup(id)) {
            boolean member = MessageStore.participants(id).contains(me);
            Label tag = new Label(member ? "Group" : "Admin view");
            tag.getStyleClass().addAll("chat-tag", member ? "group" : "watch");
            who.setGraphic(tag);
            who.setContentDisplay(ContentDisplay.RIGHT);
            who.setGraphicTextGap(6);
        }
        List<MessageStore.Message> list = MessageStore.messages(id);
        MessageStore.Message last = list.isEmpty() ? null : list.get(list.size() - 1);
        String preview = last == null ? "No messages yet"
                : (last.from.equals(me) ? "You: " : MessageStore.isGroup(id)
                        || MessageStore.isGuest(id) && !last.from.startsWith("@") ? last.from.split(" ")[0] + ": " : "") + last.text;
        Label text = new Label(preview);
        text.getStyleClass().add("chat-row-preview");
        text.setMaxWidth(190);
        VBox words = new VBox(2, who, text);
        HBox.setHgrow(words, Priority.ALWAYS);
        Label time = new Label(last == null ? "" : last.clock());
        time.getStyleClass().add("chat-time");
        int unread = MessageStore.unread(me, id);
        Label badge = new Label(String.valueOf(unread));
        badge.getStyleClass().add("chat-unread");
        badge.setVisible(unread > 0 && !id.equals(open));
        badge.setManaged(badge.isVisible());
        VBox side = new VBox(4, time, badge);
        side.setAlignment(Pos.TOP_RIGHT);
        HBox row = new HBox(12, avatar, words, side);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("chat-row");
        if (id.equals(open)) row.getStyleClass().add("selected");
        if (unread > 0 && !id.equals(open)) row.getStyleClass().add("unread");
        row.setId("chat-" + name.toLowerCase().replace(' ', '-'));
        row.setOnMouseClicked(e -> openChat(id));
        return row;
    }

    // =================================================================
    // Feedback tab
    // =================================================================

    /** Receptionists see guest feedback; managers and the admin also see (anonymous) staff feedback. */
    private List<FeedbackStore.Feedback> visibleFeedback() {
        Role r = main.getRole();
        if (r == Role.RECEPTIONIST) return FeedbackStore.customers();
        if (r == Role.MANAGER || r == Role.ADMIN) return new java.util.ArrayList<>(FeedbackStore.ALL);
        return List.of();
    }

    private void showFeedbackTab() {
        if (feedbackHelper == null) {
            feedbackHelper = new FeedbackPanel(main);
            feedbackHelper.onChange = this::refreshData;
        }
        if (!body.getChildren().contains(feedbackPane)) body.getChildren().set(1, feedbackPane);
        String filter = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        List<FeedbackStore.Feedback> list = new java.util.ArrayList<>();
        for (FeedbackStore.Feedback f : visibleFeedback()) {
            String hay = (FeedbackPanel.senderFor(f, main.getRole()) + " " + f.topic + " " + f.text).toLowerCase(Locale.ROOT);
            if (filter.isEmpty() || hay.contains(filter)) list.add(f);
        }
        if (openFeedback == null || !list.contains(openFeedback)) openFeedback = list.isEmpty() ? null : list.get(0);

        chatList.getChildren().clear();
        // Two sections: customers, then staff (staff and receptionists together).
        for (boolean staffSection : new boolean[]{false, true}) {
            List<FeedbackStore.Feedback> part = new java.util.ArrayList<>();
            for (FeedbackStore.Feedback f : list) if (f.fromStaff == staffSection) part.add(f);
            if (part.isEmpty()) continue;
            int fresh = 0;
            for (FeedbackStore.Feedback f : part) if (f.status.equals("New")) fresh++;
            Label h = new Label((staffSection ? "STAFF" : "CUSTOMERS") + "  \u00b7  " + part.size()
                    + (fresh > 0 ? "  \u00b7  " + fresh + " new" : ""));
            h.getStyleClass().addAll("chat-section-label", staffSection ? "fb-section-staff" : "fb-section-cust");
            chatList.getChildren().add(h);
            for (FeedbackStore.Feedback f : part) chatList.getChildren().add(feedbackRow(f));
        }
        if (list.isEmpty()) {
            Label none = new Label(filter.isEmpty() ? "No feedback yet." : "Nothing matches.");
            none.getStyleClass().add("summary-muted");
            none.setPadding(new Insets(10, 6, 6, 6));
            chatList.getChildren().add(none);
        }

        feedbackPane.getChildren().clear();
        Label head = new Label("Feedback");
        head.getStyleClass().add("summary-room");
        Label note = new Label(main.getRole() == Role.ADMIN
                ? "You see guests' names. Staff feedback is always anonymous."
                : main.getRole() == Role.MANAGER ? "Guests and staff are shown as anonymous."
                : "Guests are shown as anonymous. Only the administrator sees names.");
        note.getStyleClass().add("summary-muted");
        Button all = new Button("Open full Feedback page");
        all.getStyleClass().add("mg-btn");
        all.setOnAction(e -> main.showPage("Feedback"));
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(10, new VBox(1, head, note), g, all);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("chat-head");
        feedbackPane.getChildren().add(top);
        if (openFeedback != null) {
            ScrollPane scroll = new ScrollPane(feedbackHelper.cardFor(openFeedback));
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("chat-scroll");
            scroll.setPadding(new Insets(4, 16, 16, 16));
            VBox.setVgrow(scroll, Priority.ALWAYS);
            feedbackPane.getChildren().add(scroll);
        } else {
            Label empty = new Label("Pick feedback on the left to read it and reply.");
            empty.getStyleClass().add("summary-muted");
            empty.setPadding(new Insets(20));
            feedbackPane.getChildren().add(empty);
        }
    }

    private Node feedbackRow(FeedbackStore.Feedback f) {
        String who = FeedbackPanel.senderFor(f, main.getRole());
        boolean anon = who.startsWith("Anonymous");
        String[] p = who.split("\\s+");
        Label avatar = new Label(anon ? "?" : (p[0].substring(0, 1) + (p.length > 1 ? p[p.length - 1].substring(0, 1) : "")).toUpperCase());
        avatar.getStyleClass().addAll("fb-avatar", f.fromStaff ? "fb-avatar-staff" : "fb-avatar-cust");
        avatar.setMinSize(44, 44);
        avatar.setMaxSize(44, 44);
        avatar.setAlignment(Pos.CENTER);
        Label name = new Label(who);
        name.getStyleClass().add("chat-row-name");
        Label tag = new Label(f.fromStaff ? "Staff" : "Customer");
        tag.getStyleClass().addAll("fb-group-tag", f.fromStaff ? "fb-group-staff" : "fb-group-cust");
        name.setGraphic(tag);
        name.setContentDisplay(ContentDisplay.RIGHT);
        name.setGraphicTextGap(6);
        Label preview = new Label(f.topic + " \u00b7 " + f.text);
        HBox starRow = new HBox(FeedbackPanel.starsLabel(f.rating));
        preview.getStyleClass().add("chat-row-preview");
        preview.setMaxWidth(190);
        VBox words = new VBox(2, name, starRow, preview);
        HBox.setHgrow(words, Priority.ALWAYS);
        Label date = new Label(f.at.split(",")[0]);
        date.getStyleClass().add("chat-time");
        Label isNew = new Label("New");
        isNew.getStyleClass().add("chat-unread");
        isNew.setVisible(f.status.equals("New"));
        isNew.setManaged(isNew.isVisible());
        VBox side = new VBox(4, date, isNew);
        side.setAlignment(Pos.TOP_RIGHT);
        HBox row = new HBox(12, avatar, words, side);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("chat-row");
        if (f == openFeedback) row.getStyleClass().add("selected");
        if (f.status.equals("New") && f != openFeedback) row.getStyleClass().add("unread");
        row.setId("feedback-row-" + f.id);
        row.setOnMouseClicked(e -> { openFeedback = f; showFeedbackTab(); });
        return row;
    }

    /** Open a chat from another page (e.g. Team › Message). */
    public void openConversation(String id) {
        tab = tabOf(id);
        showHistory = false;
        tabButtons.forEach((t, b) -> b.setSelected(t.equals(tab)));
        openChat(id);
        updateTabCounts();
    }

    private void openChat(String id) {
        open = id;
        search.clear();
        refreshList();
        showChat();
        Platform.runLater(input::requestFocus);
    }

    // =================================================================
    // Open chat
    // =================================================================

    private void showChat() {
        if (body != null && body.getChildren().contains(feedbackPane)) body.getChildren().set(1, rightCard);   // back from Feedback
        messages.getChildren().clear();
        if (open == null) {
            chatTitle.setText("Messages");
            chatSub.setText("Pick a chat on the left, or tap + to start one.");
            chatAvatar.getChildren().clear();
            input.setDisable(true);
            deleteGroup.setVisible(false);
            deleteGroup.setManaged(false);
            resetChat.setVisible(false);
            resetChat.setManaged(false);
            return;
        }
        input.setDisable(false);
        input.setPromptText("Aa");
        boolean canDelete = MessageStore.canDelete(me, open);
        boolean canReset = MessageStore.isGuest(open) && MessageStore.answersGuests(me);
        resetChat.setVisible(canReset);
        resetChat.setManaged(canReset);
        deleteGroup.setVisible(canDelete);
        deleteGroup.setManaged(canDelete);
        String name = MessageStore.title(open, me);
        chatTitle.setText(name);
        chatAvatar.getChildren().setAll(avatar(open, name, 42));
        if (MessageStore.isGuest(open)) {
            String agent = MessageStore.agentOf(open);
            chatSub.setText("Customer  \u00b7  " + (agent == null ? "waiting for a receptionist \u2014 reply to take it"
                    : "handled by " + (agent.equals(me) ? "you" : agent)));
        } else if (MessageStore.isGuestHistory(open)) {
            MessageStore.GuestArchive a = MessageStore.GUEST_HISTORY.get(open);
            chatSub.setText(a == null ? "Ended chat" : "Customer chat ended by " + a.endedBy + " on " + a.endedAt + "  \u00b7  history (read only)");
            input.setDisable(true);
            input.setPromptText("History \u2014 this chat was ended");
        } else if (MessageStore.isDeletedGroup(open)) {
            MessageStore.DeletedGroup d = MessageStore.DELETED_GROUPS.get(open);
            chatSub.setText(d == null ? "Deleted group" : "Deleted by " + d.deletedBy + " on " + d.deletedAt
                    + "  \u00b7  made by " + d.group.createdBy.split(" ")[0] + "  \u00b7  " + d.group.members.size() + " members");
            input.setDisable(true);
            input.setPromptText("History \u2014 this group was deleted");
        } else if (MessageStore.isGroup(open)) {
            List<String> members = MessageStore.participants(open);
            boolean watching = !members.contains(me);   // the admin checking another group
            String made = "";
            if (MessageStore.isCustom(open) && MessageStore.CUSTOM_GROUPS.get(open) != null) {
                made = "  \u00b7  made by " + MessageStore.CUSTOM_GROUPS.get(open).createdBy.split(" ")[0];
            }
            chatSub.setText((watching ? "Admin view \u00b7 " : "Group chat \u00b7 ") + members.size() + " members: "
                    + String.join(", ", firstNames(members)) + made);
            if (watching && MessageStore.isCustom(open)) {
                input.setDisable(true);
                input.setPromptText("Admin view \u2014 you can read this group but not post");
            } else {
                input.setPromptText("Aa");
            }
        } else {
            StaffData.Staff other = StaffData.find(name);
            chatSub.setText(other == null ? "" : other.job() + "  ·  " + other.status(LocalTime.now()));
        }

        String lastDay = "";
        String lastFrom = "";
        for (MessageStore.Message m : MessageStore.messages(open)) {
            String day = m.time().toLocalDate().toString();
            if (!day.equals(lastDay)) {
                Label sep = new Label(m.time().toLocalDate().equals(java.time.LocalDate.now()) ? "Today"
                        : m.time().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)));
                sep.getStyleClass().add("chat-day");
                HBox center = new HBox(sep);
                center.setAlignment(Pos.CENTER);
                messages.getChildren().add(center);
                lastDay = day;
                lastFrom = "";
            }
            messages.getChildren().add(bubble(m, !m.from.equals(lastFrom), false));
            lastFrom = m.from;
        }
        MessageStore.markRead(me, open);
        main.refreshMessageBadge();
    }

    private Node bubble(MessageStore.Message m, boolean showName, boolean animate) {
        boolean mine = m.from.equals(me);
        Label text = new Label(m.text);
        text.setWrapText(true);
        text.setMaxWidth(380);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.getStyleClass().addAll("chat-bubble", mine ? "mine" : "theirs");
        Label time = new Label(m.clock());
        time.getStyleClass().add("chat-time");
        VBox col = new VBox(2);
        boolean many = MessageStore.isGroup(open) || MessageStore.isGuest(open);
        if (!mine && showName && many) {
            Label from = new Label(m.from.split(" ")[0]);
            from.getStyleClass().add("chat-from");
            col.getChildren().add(from);
        }
        col.getChildren().addAll(text, time);
        col.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox row = new HBox(8);
        if (!mine && many) {
            Node face = showName ? avatar(null, m.from, 28) : spacer(28);
            row.getChildren().add(face);
        }
        row.getChildren().add(col);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.TOP_LEFT);
        if (animate) {
            row.setOpacity(0);
            row.setTranslateY(10);
            Interpolator ease = Interpolator.SPLINE(0.2, 0.9, 0.2, 1);
            new Timeline(new KeyFrame(Duration.millis(260),
                    new KeyValue(row.opacityProperty(), 1, ease),
                    new KeyValue(row.translateYProperty(), 0, ease))).play();
        }
        return row;
    }

    private void send() {
        String text = input.getText() == null ? "" : input.getText().trim();
        if (text.isEmpty() || open == null) return;
        input.clear();
        String chat = open;
        MessageStore.Message m = new MessageStore.Message(me, text, LocalDateTime.now());
        MessageStore.messages(chat).add(m);
        MessageStore.markRead(me, chat);
        messages.getChildren().add(bubble(m, true, true));
        DataStore.save();
        refreshList();

        if (MessageStore.isGuest(chat)) return;   // customers answer themselves (next time they open the chat)

        // Someone without a demo login answers automatically after a moment.
        String replier = null;
        if (MessageStore.isGroup(chat)) {
            for (String p : MessageStore.participants(chat)) {
                if (!p.equals(me) && !MessageStore.hasLogin(p) && StaffData.find(p) != null
                        && StaffData.find(p).active(LocalTime.now())) { replier = p; break; }
            }
        } else {
            String other = MessageStore.title(chat, me);
            if (!MessageStore.hasLogin(other)) replier = other;
        }
        if (replier == null) return;
        String who = replier;
        Node typing = typingRow(who);
        PauseTransition wait = new PauseTransition(Duration.millis(700));
        wait.setOnFinished(e -> { if (chat.equals(open)) messages.getChildren().add(typing); });
        PauseTransition reply = new PauseTransition(Duration.millis(2000));
        reply.setOnFinished(e -> {
            messages.getChildren().remove(typing);
            MessageStore.Message answer = new MessageStore.Message(who, MessageStore.autoReply(text), LocalDateTime.now());
            MessageStore.messages(chat).add(answer);
            if (chat.equals(open)) {
                messages.getChildren().add(bubble(answer, true, true));
                MessageStore.markRead(me, chat);
            }
            DataStore.save();
            refreshList();
            main.refreshMessageBadge();
        });
        wait.play();
        reply.play();
    }

    private Node typingRow(String who) {
        HBox dots = new HBox(4);
        dots.getStyleClass().addAll("chat-bubble", "theirs", "chat-typing");
        ParallelTransition all = new ParallelTransition();
        for (int i = 0; i < 3; i++) {
            javafx.scene.shape.Circle c = new javafx.scene.shape.Circle(3.5);
            c.getStyleClass().add("chat-dot");
            dots.getChildren().add(c);
            TranslateTransition hop = new TranslateTransition(Duration.millis(300), c);
            hop.setByY(-4);
            hop.setAutoReverse(true);
            hop.setCycleCount(2);
            hop.setDelay(Duration.millis(i * 120));
            all.getChildren().add(hop);
        }
        all.setCycleCount(Animation.INDEFINITE);
        all.play();
        Label name = new Label(who.split(" ")[0] + " is typing…");
        name.getStyleClass().add("chat-from");
        VBox col = new VBox(2, name, dots);
        HBox row = new HBox(col);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Pick someone to message. */
    private void renameOpenGroup() {
        if (open == null || !MessageStore.canDelete(me, open)) return;
        String id = open;
        TextInputDialog ask = new TextInputDialog(MessageStore.title(id, me));
        ask.setTitle("Change group name");
        ask.setHeaderText(null);
        ask.setContentText("Group name:");
        Ui.prepareDialog(ask, this);
        ask.showAndWait().map(String::trim).filter(n -> !n.isEmpty()).ifPresent(n -> {
            String old = MessageStore.title(id, me);
            if (n.equals(old)) return;
            MessageStore.renameGroup(id, n, me);
            StaffData.logActivity(me, "Renamed the group chat \u201c" + old + "\u201d to \u201c" + n + "\u201d");
            DataStore.save();
            refreshData();
        });
    }

    private void addToOpenGroup() {
        if (open == null || !MessageStore.canDelete(me, open)) return;
        String id = open;
        List<String> in = MessageStore.participants(id);
        List<String> candidates = new java.util.ArrayList<>();
        for (StaffData.Staff s : StaffData.TEAM) if (!in.contains(s.name())) candidates.add(s.name());
        if (candidates.isEmpty()) {
            Ui.message(this, "Everyone is already in this group.");
            return;
        }
        List<String> picked = choosePeople("Add people", "Pick who to add to \u201c" + MessageStore.title(id, me) + "\u201d.",
                candidates, "Add");
        if (picked.isEmpty()) return;
        MessageStore.addMembers(id, picked, me);
        StaffData.logActivity(me, "Added " + String.join(", ", picked) + " to the group chat \u201c" + MessageStore.title(id, me) + "\u201d");
        DataStore.save();
        refreshData();
    }

    private void removeFromOpenGroup() {
        if (open == null || !MessageStore.canDelete(me, open)) return;
        String id = open;
        MessageStore.CustomGroup g = MessageStore.CUSTOM_GROUPS.get(id);
        if (g == null) return;
        List<String> candidates = new java.util.ArrayList<>();
        for (String m : g.members) if (!m.equalsIgnoreCase(g.createdBy)) candidates.add(m);
        if (candidates.isEmpty()) {
            Ui.message(this, "There's nobody to remove (the person who made the group always stays).");
            return;
        }
        List<String> picked = choosePeople("Remove people", "Pick who to remove from \u201c" + g.name
                + "\u201d. " + g.createdBy.split(" ")[0] + " made the group, so they stay.", candidates, "Remove");
        if (picked.isEmpty()) return;
        MessageStore.removeMembers(id, picked, me);
        StaffData.logActivity(me, "Removed " + String.join(", ", picked) + " from the group chat \u201c" + g.name + "\u201d");
        DataStore.save();
        refreshData();
    }

    /** A list of people with ticks; returns the ones picked (empty if cancelled). */
    private List<String> choosePeople(String title, String subtitle, List<String> candidates, String action) {
        java.util.LinkedHashSet<String> chosen = new java.util.LinkedHashSet<>();
        Label heading = new Label(title);
        heading.getStyleClass().add("pick-title");
        Label sub = new Label(subtitle);
        sub.getStyleClass().add("pick-sub");
        sub.setWrapText(true);
        VBox list = new VBox(2);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(260);
        scroll.getStyleClass().add("pick-scroll");
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("pick-dialog");
        ButtonType go = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), go);
        Button goButton = (Button) dialog.getDialogPane().lookupButton(go);
        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            list.getChildren().clear();
            for (String person : candidates) {
                StaffData.Staff s = StaffData.find(person);
                boolean on = chosen.contains(person);
                Label n = new Label(person);
                n.getStyleClass().add("pick-name");
                Label j = new Label(s == null ? "" : s.job() + "  \u00b7  " + s.status(LocalTime.now()));
                j.getStyleClass().add("pick-job");
                VBox words = new VBox(1, n, j);
                HBox.setHgrow(words, Priority.ALWAYS);
                Label tick = new Label(on ? "\u2713" : "");
                tick.getStyleClass().addAll("pick-tick", on ? "on" : "off");
                tick.setMinSize(24, 24);
                tick.setMaxSize(24, 24);
                tick.setAlignment(Pos.CENTER);
                HBox row = new HBox(12, avatar(null, person, 38), words, tick);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("pick-row");
                if (on) row.getStyleClass().add("on");
                row.setOnMouseClicked(e -> {
                    if (!chosen.remove(person)) chosen.add(person);
                    refresh[0].run();
                });
                list.getChildren().add(row);
            }
            goButton.setText(chosen.isEmpty() ? action : action + " (" + chosen.size() + ")");
            goButton.setDisable(chosen.isEmpty());
        };
        refresh[0].run();
        VBox content = new VBox(12, new VBox(2, heading, sub), scroll);
        content.setPrefWidth(440);
        dialog.getDialogPane().setContent(content);
        if (dialog.showAndWait().filter(b -> b == go).isEmpty()) return List.of();
        return new java.util.ArrayList<>(chosen);
    }

    private void resetOpenChat() {
        if (open == null || !MessageStore.isGuest(open) || !MessageStore.answersGuests(me)) return;
        String name = MessageStore.title(open, me);
        boolean admin = MessageStore.isAdmin(me);
        if (!Ui.confirm(this, "End & reset chat", "End the chat with " + name + " and start fresh? The customer goes back to the "
                + "automatic helper and can ask for a receptionist again. The old messages are kept as history"
                + (admin ? " (\u21BA in Customers)." : " for the administrator."))) return;
        MessageStore.resetGuestChat(open, me);
        StaffData.logActivity(me, "Ended and reset the customer chat with " + name);
        DataStore.save();
        open = null;
        refreshData();
        main.refreshMessageBadge();
    }

    private void deleteOpenGroup() {
        if (open == null || !MessageStore.canDelete(me, open)) return;
        String name = MessageStore.title(open, me);
        boolean admin = MessageStore.isAdmin(me);
        if (!Ui.confirm(this, "Delete group", "Delete \u201c" + name + "\u201d for everyone in it? "
                + "Its messages are kept as history" + (admin ? " under Groups \u203a Deleted groups." : " for the administrator."))) return;
        String history = MessageStore.deleteGroup(open, me);
        StaffData.logActivity(me, "Deleted the group chat \u201c" + name + "\u201d");
        DataStore.save();
        open = null;
        showHistory = false;
        refreshData();
        if (admin) Ui.message(this, "Deleted. Its messages are kept in History (the small \u21BA button next to New group).");
        main.refreshMessageBadge();
    }

    private void newMessage() {
        pickPeople(false);
    }

    private void newGroup() {
        pickPeople(true);
    }

    /**
     * Pick people to message. One person opens a one-to-one chat; two or more make a group chat
     * (with a name). From "+ New group" a name is always asked for.
     */
    private void pickPeople(boolean groupFirst) {
        java.util.LinkedHashSet<String> chosen = new java.util.LinkedHashSet<>();

        Label heading = new Label(groupFirst ? "New group" : "New message");
        heading.getStyleClass().add("pick-title");
        Label hint = new Label("Pick one person for a private chat, or several for a group.");
        hint.getStyleClass().add("pick-sub");

        // "To:" row with removable chips
        FlowPane toChips = new FlowPane(6, 6);
        Label toLabel = new Label("To:");
        toLabel.getStyleClass().add("pick-to");
        HBox toRow = new HBox(8, toLabel, toChips);
        toRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(toChips, Priority.ALWAYS);
        toRow.getStyleClass().add("pick-to-row");

        TextField find = new TextField();
        find.setPromptText("Search by name or job");
        find.setId("pick-search");
        find.getStyleClass().add("pick-search");

        TextField groupName = new TextField();
        groupName.setPromptText("Group name, e.g. Night shift");
        groupName.setId("group-name");
        groupName.getStyleClass().add("pick-search");
        Label nameCaption = new Label("Group name");
        nameCaption.getStyleClass().add("pick-caption");
        VBox nameBox = new VBox(4, nameCaption, groupName);

        VBox list = new VBox(2);
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(280);
        scroll.getStyleClass().add("pick-scroll");

        Label error = new Label();
        error.getStyleClass().add("pick-error");
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(groupFirst ? "New group" : "New message");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("pick-dialog");
        ButtonType go = new ButtonType("Message", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), go);
        Button goButton = (Button) dialog.getDialogPane().lookupButton(go);

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            // chips
            toChips.getChildren().clear();
            for (String n : chosen) {
                Button chip = new Button(n.split(" ")[0] + "  \u2715");
                chip.getStyleClass().add("pick-chip");
                chip.setTooltip(new Tooltip("Remove " + n));
                chip.setOnAction(e -> { chosen.remove(n); refresh[0].run(); });
                toChips.getChildren().add(chip);
            }
            if (chosen.isEmpty()) {
                Label none = new Label("nobody yet");
                none.getStyleClass().add("pick-sub");
                toChips.getChildren().add(none);
            }
            // people list
            String q = find.getText() == null ? "" : find.getText().trim().toLowerCase(Locale.ROOT);
            list.getChildren().clear();
            for (StaffData.Staff s : StaffData.TEAM) {
                if (s.name().equals(me)) continue;
                if (!q.isEmpty() && !(s.name() + " " + s.job()).toLowerCase(Locale.ROOT).contains(q)) continue;
                boolean on = chosen.contains(s.name());
                Label n = new Label(s.name());
                n.getStyleClass().add("pick-name");
                Label j = new Label(s.job() + "  \u00b7  " + s.status(LocalTime.now()));
                j.getStyleClass().add("pick-job");
                VBox words = new VBox(1, n, j);
                HBox.setHgrow(words, Priority.ALWAYS);
                Label tick = new Label(on ? "\u2713" : "");
                tick.getStyleClass().addAll("pick-tick", on ? "on" : "off");
                tick.setMinSize(24, 24);
                tick.setMaxSize(24, 24);
                tick.setAlignment(Pos.CENTER);
                HBox row = new HBox(12, avatar(null, s.name(), 38), words, tick);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("pick-row");
                if (on) row.getStyleClass().add("on");
                row.setId("pick-" + s.name().toLowerCase().replace(' ', '-'));
                row.setOnMouseClicked(e -> {
                    if (!chosen.remove(s.name())) chosen.add(s.name());
                    error.setText("");
                    refresh[0].run();
                });
                list.getChildren().add(row);
            }
            if (list.getChildren().isEmpty()) {
                Label none = new Label("Nobody matches \u201c" + find.getText().trim() + "\u201d.");
                none.getStyleClass().add("pick-sub");
                list.getChildren().add(none);
            }
            // group name only for groups; button text follows the choice
            boolean group = groupFirst || chosen.size() > 1;
            nameBox.setVisible(group);
            nameBox.setManaged(group);
            heading.setText(group ? "New group" : "New message");
            goButton.setText(chosen.isEmpty() ? (groupFirst ? "Create group" : "Message")
                    : group ? "Create group (" + (chosen.size() + 1) + ")" : "Message " + chosen.iterator().next().split(" ")[0]);
        };
        find.textProperty().addListener((o, a, b) -> refresh[0].run());
        refresh[0].run();

        VBox content = new VBox(12, new VBox(2, heading, hint), toRow, nameBox, find, scroll, error);
        content.setPrefWidth(460);
        dialog.getDialogPane().setContent(content);
        goButton.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            boolean group = groupFirst || chosen.size() > 1;
            if (chosen.isEmpty()) { error.setText("Pick at least one person."); ev.consume(); return; }
            if (group && groupName.getText().isBlank()) {
                error.setText("Give the group a name.");
                groupName.requestFocus();
                ev.consume();
            }
        });
        Platform.runLater(find::requestFocus);
        if (dialog.showAndWait().filter(b -> b == go).isEmpty()) return;

        boolean group = groupFirst || chosen.size() > 1;
        if (!group) {
            tab = "Team";
            if (tabButtons.containsKey("Team")) tabButtons.get("Team").setSelected(true);
            openChat(MessageStore.dm(me, chosen.iterator().next()));
            return;
        }
        String id = MessageStore.createGroup(groupName.getText().trim(), new java.util.ArrayList<>(chosen), me);
        DataStore.save();
        tab = "Groups";
        if (tabButtons.containsKey("Groups")) tabButtons.get("Groups").setSelected(true);
        openChat(id);
        updateTabCounts();
    }

    // ---------- helpers ----------

    private static Node avatar(String id, String name, double size) {
        StackPane face;
        if (MessageStore.isGroup(id)) {
            SVGPath icon = new SVGPath();
            icon.setContent(GROUP);
            icon.getStyleClass().add("dash-icon");
            icon.setScaleX(size / 34);
            icon.setScaleY(size / 34);
            face = new StackPane(new Group(icon));
            face.getStyleClass().addAll("staff-avatar", "avatar-0");
        } else {
            String clean = name.startsWith("@") && name.length() > 1 ? name.substring(1) : name;
            String[] parts = clean.split(" ");
            String initials = (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
            Label l = new Label(initials);
            l.getStyleClass().add("avatar-text");
            face = new StackPane(l);
            face.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(name.hashCode() % 5));
            StaffData.Staff s = StaffData.find(name);
            if (s != null && size >= 40) {
                Region dot = new Region();
                dot.getStyleClass().addAll("presence-dot", s.active(LocalTime.now()) ? "on" : "off");
                dot.setMinSize(12, 12);
                dot.setMaxSize(12, 12);
                StackPane.setAlignment(dot, Pos.BOTTOM_RIGHT);
                face.getChildren().add(dot);
            }
        }
        face.setStyle("-fx-background-radius: " + size / 2 + ";");
        face.setMinSize(size, size);
        face.setMaxSize(size, size);
        return face;
    }

    private static Region spacer(double w) {
        Region r = new Region();
        r.setMinWidth(w);
        r.setMaxWidth(w);
        return r;
    }

    private static List<String> firstNames(List<String> names) {
        return names.stream().map(n -> n.split(" ")[0]).toList();
    }
}
