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
    private final StackPane chatAvatar = new StackPane();
    private final TextField input = new TextField();
    private final TextField search = new TextField();
    private String open;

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
        search.textProperty().addListener((obs, o, n) -> refreshList());
        ScrollPane listScroll = new ScrollPane(chatList);
        listScroll.setFitToWidth(true);
        listScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        listScroll.getStyleClass().add("chat-scroll");
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        VBox left = new VBox(12, top, search, listScroll);
        left.getStyleClass().addAll("apple-card", "chat-list-card");
        left.setPrefWidth(320);
        left.setMinWidth(280);
        left.setMaxWidth(340);

        // ---------- Right: open chat ----------
        chatAvatar.getStyleClass().add("chat-head-avatar");
        chatAvatar.setMinSize(42, 42);
        chatAvatar.setMaxSize(42, 42);
        chatTitle.getStyleClass().add("summary-room");
        chatSub.getStyleClass().add("summary-muted");
        HBox head = new HBox(12, chatAvatar, new VBox(1, chatTitle, chatSub));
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

        HBox body = new HBox(16, left, right);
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
        List<String> ids = MessageStore.conversationsFor(me);
        if (open == null || !ids.contains(open)) open = ids.isEmpty() ? null : ids.get(0);
        refreshList();
        showChat();
    }

    private void refreshList() {
        chatList.getChildren().clear();
        String filter = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        for (String id : MessageStore.conversationsFor(me)) {
            String name = MessageStore.title(id, me);
            if (!filter.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(filter)) continue;
            chatList.getChildren().add(chatRow(id, name));
        }
        // Searching for someone you haven't chatted with yet: offer to start a chat.
        if (!filter.isEmpty()) {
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
        if (chatList.getChildren().isEmpty()) {
            Label none = new Label("No chats yet. Tap + to message someone.");
            none.getStyleClass().add("summary-muted");
            none.setWrapText(true);
            chatList.getChildren().add(none);
        }
    }

    private Node chatRow(String id, String name) {
        Node avatar = avatar(id, name, 44);
        Label who = new Label(name);
        who.getStyleClass().add("chat-row-name");
        if (MessageStore.isGroup(id)) {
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
                : (last.from.equals(me) ? "You: " : MessageStore.isGroup(id) ? last.from.split(" ")[0] + ": " : "") + last.text;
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
        messages.getChildren().clear();
        if (open == null) {
            chatTitle.setText("Messages");
            chatSub.setText("Pick a chat on the left, or tap + to start one.");
            chatAvatar.getChildren().clear();
            input.setDisable(true);
            return;
        }
        input.setDisable(false);
        String name = MessageStore.title(open, me);
        chatTitle.setText(name);
        chatAvatar.getChildren().setAll(avatar(open, name, 42));
        if (MessageStore.isGroup(open)) {
            List<String> members = MessageStore.participants(open);
            boolean watching = !members.contains(me);   // the admin checking another department
            chatSub.setText((watching ? "Admin view \u00b7 " : "Group chat \u00b7 ") + members.size() + " members: "
                    + String.join(", ", firstNames(members)));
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
        if (!mine && showName && MessageStore.isGroup(open)) {
            Label from = new Label(m.from.split(" ")[0]);
            from.getStyleClass().add("chat-from");
            col.getChildren().add(from);
        }
        col.getChildren().addAll(text, time);
        col.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox row = new HBox(8);
        if (!mine && MessageStore.isGroup(open)) {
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
    private void newMessage() {
        ChoiceDialog<String> pick = new ChoiceDialog<>();
        for (StaffData.Staff s : StaffData.TEAM) {
            if (!s.name().equals(me)) pick.getItems().add(s.name() + " — " + s.job());
        }
        if (pick.getItems().isEmpty()) return;
        pick.setSelectedItem(pick.getItems().get(0));
        pick.setTitle("New message");
        pick.setHeaderText(null);
        pick.setContentText("Message:");
        Ui.prepareDialog(pick, this);
        pick.showAndWait().ifPresent(choice -> openChat(MessageStore.dm(me, choice.split(" — ")[0])));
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
            String[] parts = name.split(" ");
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
