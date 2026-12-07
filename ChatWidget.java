import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Messenger-style chat for customers: a round button in the bottom-right corner that opens a
 * chat window with message bubbles, a typing indicator, quick replies and a text box.
 *
 * The replies come from a simple built-in assistant (see {@link #answer(String)}). It only
 * answers from what the app knows: check-in times, room prices, and how to book, change or
 * cancel. Anything else is passed on to "the front desk".
 */
public class ChatWidget extends StackPane {
    private static final String CHAT_ICON =
            "M12,3 C6.5,3 2,6.9 2,11.6 c0,2.6 1.4,5 3.6,6.5 L5,22 l4.1,-2.2 c0.9,0.2 1.9,0.4 2.9,0.4 5.5,0 10,-3.9 10,-8.6 S17.5,3 12,3 Z";
    private static final String CLOSE_ICON =
            "M5.3,4 L12,10.7 18.7,4 20,5.3 13.3,12 20,18.7 18.7,20 12,13.3 5.3,20 4,18.7 10.7,12 4,5.3 Z";
    private static final String SEND_ICON = "M2,21 L23,12 2,3 2,10 17,12 2,14 Z";

    private final VBox panel = new VBox();
    private final VBox messages = new VBox(8);
    private final ScrollPane scroll = new ScrollPane(messages);
    private final TextField input = new TextField();
    private final Button launcher = new Button();
    private final Label badge = new Label("1");
    private final StackPane launcherBox;
    private boolean open;
    private Node typing;

    // Talking to a real receptionist (customers): the chat is kept in MessageStore as "guest:<username>".
    private static final String ASK_RECEPTIONIST = "Talk to a receptionist";
    private String guestUser;          // signed-in customer, or null
    private boolean live;              // true once the customer asked for a receptionist
    private int liveShown;             // how many stored messages are already on screen
    private Label nameLabel;
    private Label statusLabel;
    private Label avatarLabel;
    private FlowPane quickRow;
    private String defaultTitle, defaultStatus, defaultInitials;
    private Timeline poll;

    /** What answers the messages (customers: {@link #answer}; staff: StaffAssistant). */
    private final java.util.function.Function<String, String> brain;

    /** The customer chat with the front desk. */
    public ChatWidget() {
        this(ChatWidget::answer, "FD", "Front Desk", "Active now \u00b7 usually replies instantly",
                "Chat with the front desk",
                "Hi! Welcome to Senior Developers Hotel. How can we help you today?",
                new String[]{"Check-in time?", "Room prices", "How do I book?", "Cancel a booking", "My receipt", "Give feedback"});
    }

    /** A chat with any assistant: initials, name, status line, tooltip, greeting and quick replies. */
    public ChatWidget(java.util.function.Function<String, String> brain, String initials, String title, String statusText,
                      String tooltip, String greeting, String[] quickReplies) {
        this.brain = brain;
        getStyleClass().add("chat-widget");
        setPickOnBounds(false);              // clicks outside the chat pass through to the page
        setAlignment(Pos.BOTTOM_RIGHT);
        setPadding(new Insets(0, 16, 16, 0));   // far right, next to the window's edge

        // ---------- Header ----------
        defaultTitle = title;
        defaultStatus = statusText;
        defaultInitials = initials;
        Label avatarText = new Label(initials);
        avatarLabel = avatarText;
        avatarText.getStyleClass().add("chat-avatar-text");
        StackPane avatar = new StackPane(avatarText);
        avatar.getStyleClass().add("chat-avatar");
        avatar.setMinSize(38, 38);
        avatar.setMaxSize(38, 38);
        Circle online = new Circle(5);
        online.getStyleClass().add("chat-online");
        StackPane.setAlignment(online, Pos.BOTTOM_RIGHT);
        avatar.getChildren().add(online);

        Label name = new Label(title);
        name.getStyleClass().add("chat-name");
        Label status = new Label(statusText);
        status.getStyleClass().add("chat-status");
        nameLabel = name;
        statusLabel = status;
        VBox who = new VBox(1, name, status);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button close = iconButton(CLOSE_ICON, "chat-close", 0.7);
        close.setId("chat-close");
        close.setOnAction(e -> close());
        HBox header = new HBox(10, avatar, who, space, close);
        header.getStyleClass().add("chat-header");
        header.setAlignment(Pos.CENTER_LEFT);

        // ---------- Messages ----------
        messages.getStyleClass().add("chat-messages");
        messages.setPadding(new Insets(14, 14, 8, 14));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-scroll");
        SmoothScroll.apply(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        messages.heightProperty().addListener((obs, o, h) -> scroll.setVvalue(1));

        // ---------- Quick replies ----------
        FlowPane quick = new FlowPane(6, 6);
        quick.getStyleClass().add("chat-quick");
        quickRow = quick;
        for (String q : quickReplies) {
            Button chip = new Button(q);
            chip.getStyleClass().add("chat-chip");
            chip.setOnAction(e -> send(q));
            quick.getChildren().add(chip);
        }

        // ---------- Input ----------
        input.setPromptText("Aa");
        input.setId("chat-input");
        input.getStyleClass().add("chat-input");
        HBox.setHgrow(input, Priority.ALWAYS);
        Button sendButton = iconButton(SEND_ICON, "chat-send", 0.75);
        sendButton.setId("chat-send");
        sendButton.disableProperty().bind(input.textProperty().isEmpty());
        sendButton.setOnAction(e -> send(input.getText()));
        input.setOnAction(e -> send(input.getText()));
        HBox inputRow = new HBox(8, input, sendButton);
        inputRow.getStyleClass().add("chat-input-row");
        inputRow.setAlignment(Pos.CENTER);

        panel.getChildren().addAll(header, scroll, quick, inputRow);
        panel.getStyleClass().add("chat-panel");
        panel.setPrefSize(360, 520);
        panel.setMaxSize(360, 520);
        panel.setVisible(false);
        panel.setManaged(false);
        StackPane.setMargin(panel, new Insets(0, 0, 76, 0));

        // ---------- Launcher (round button in the corner) ----------
        SVGPath bubble = new SVGPath();
        bubble.setContent(CHAT_ICON);
        bubble.getStyleClass().add("chat-launcher-icon");
        bubble.setScaleX(1.1);
        bubble.setScaleY(1.1);
        launcher.setGraphic(new Group(bubble));
        launcher.setId("chat-launcher");
        launcher.getStyleClass().add("chat-launcher");
        launcher.setMinSize(58, 58);
        launcher.setMaxSize(58, 58);
        launcher.setTooltip(new Tooltip(tooltip));
        launcher.setOnAction(e -> toggle());
        badge.getStyleClass().add("chat-badge");
        badge.setMouseTransparent(true);
        StackPane.setAlignment(badge, Pos.TOP_RIGHT);
        launcherBox = new StackPane(launcher, badge);
        launcherBox.setMaxSize(62, 62);
        launcherBox.setPickOnBounds(false);
        StackPane.setAlignment(launcherBox, Pos.BOTTOM_RIGHT);
        hoverGrow(launcher);

        getChildren().addAll(panel, launcherBox);

        // Greeting waiting for the customer (the red badge shows it is unread).
        addBubble(greeting, false, false);

        // A gentle bounce on the launcher a moment after the page opens.
        PauseTransition wait = new PauseTransition(Duration.seconds(1.4));
        wait.setOnFinished(e -> bounce(launcherBox));
        sceneProperty().addListener((obs, o, sc) -> { if (sc != null) wait.playFromStart(); });
    }

    // =================================================================
    // Open / close
    // =================================================================

    /** Show or hide the round button in the corner (the Messages page has its own button instead). */
    public void setLauncherShown(boolean shown) {
        launcherBox.setVisible(shown);
        launcherBox.setManaged(shown);
        StackPane.setMargin(panel, new Insets(0, 0, shown ? 76 : 8, 0));
    }

    public void toggle() {
        if (open) close(); else open();
    }

    public void open() {
        if (open) return;
        open = true;
        badge.setVisible(false);
        panel.setManaged(true);
        panel.setVisible(true);
        panel.setOpacity(0);
        panel.setTranslateY(24);
        panel.setScaleX(0.92);
        panel.setScaleY(0.92);
        Interpolator ease = Interpolator.SPLINE(0.2, 0.9, 0.2, 1);
        Timeline show = new Timeline(new KeyFrame(Duration.millis(320),
                new KeyValue(panel.opacityProperty(), 1, ease),
                new KeyValue(panel.translateYProperty(), 0, ease),
                new KeyValue(panel.scaleXProperty(), 1, ease),
                new KeyValue(panel.scaleYProperty(), 1, ease)));
        show.play();
        swapLauncherIcon(CLOSE_ICON, 0.85);
        Platform.runLater(input::requestFocus);
        if (live) {
            refreshLive();
            if (poll != null) poll.play();
        }
    }

    public void close() {
        if (!open) return;
        open = false;
        if (poll != null) poll.stop();
        Interpolator ease = Interpolator.EASE_IN;
        Timeline hide = new Timeline(new KeyFrame(Duration.millis(200),
                new KeyValue(panel.opacityProperty(), 0, ease),
                new KeyValue(panel.translateYProperty(), 18, ease),
                new KeyValue(panel.scaleXProperty(), 0.95, ease),
                new KeyValue(panel.scaleYProperty(), 0.95, ease)));
        hide.setOnFinished(e -> {
            panel.setVisible(false);
            panel.setManaged(false);
        });
        hide.play();
        swapLauncherIcon(CHAT_ICON, 1.1);
    }

    private void swapLauncherIcon(String svg, double scale) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.getStyleClass().add("chat-launcher-icon");
        icon.setScaleX(scale);
        icon.setScaleY(scale);
        Group g = new Group(icon);
        launcher.setGraphic(g);
        RotateTransition spin = new RotateTransition(Duration.millis(280), g);
        spin.setFromAngle(-90);
        spin.setToAngle(0);
        spin.play();
    }

    // =================================================================
    // Messages
    // =================================================================

    private void send(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return;
        input.clear();
        if (guestUser != null && (live || text.equals(ASK_RECEPTIONIST))) {
            sendToFrontDesk(text);
            return;
        }
        addBubble(text, true, true);
        showTyping();
        PauseTransition think = new PauseTransition(Duration.millis(700 + Math.min(900, text.length() * 15)));
        think.setOnFinished(e -> {
            hideTyping();
            addBubble(brain.apply(text), false, true);
        });
        think.play();
    }

    private void addBubble(String text, boolean mine, boolean animate) {
        addBubble(text, mine, animate, null, null);
    }

    private void addBubble(String text, boolean mine, boolean animate, String sender, String clock) {
        Region bubble;
        if (!mine && text.contains("{{")) {
            bubble = rich(text);   // coloured answer (e.g. feedback: customers, staff, stars)
        } else {
            Label plain = new Label(text);
            plain.setWrapText(true);
            plain.setMaxWidth(250);
            plain.setMinHeight(Region.USE_PREF_SIZE);
            bubble = plain;
        }
        bubble.getStyleClass().addAll("chat-bubble", mine ? "mine" : "theirs");
        Label time = new Label(clock != null ? clock : LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)));
        time.getStyleClass().add("chat-time");
        VBox col = new VBox(3, bubble, time);
        if (sender != null) {
            Label from = new Label(sender);
            from.getStyleClass().add("chat-from");
            col.getChildren().add(0, from);
        }
        col.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox row = new HBox(col);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        messages.getChildren().add(row);
        if (animate) {
            row.setOpacity(0);
            row.setTranslateY(10);
            col.setScaleX(0.9);
            col.setScaleY(0.9);
            Interpolator ease = Interpolator.SPLINE(0.2, 0.9, 0.2, 1);
            new Timeline(new KeyFrame(Duration.millis(260),
                    new KeyValue(row.opacityProperty(), 1, ease),
                    new KeyValue(row.translateYProperty(), 0, ease),
                    new KeyValue(col.scaleXProperty(), 1, ease),
                    new KeyValue(col.scaleYProperty(), 1, ease))).play();
        }
        if (!mine && !open && animate) {
            badge.setVisible(true);
            bounce(launcherBox);
        }
    }

    // =================================================================
    // Talking to a receptionist (customers)
    // =================================================================

    /** Turn on "Talk to a receptionist" for this customer, and bring back an earlier chat with the front desk. */
    public void enableFrontDesk(String username) {
        if (username == null || username.isBlank()) return;
        guestUser = username;
        Button ask = new Button(ASK_RECEPTIONIST);
        ask.getStyleClass().addAll("chat-chip", "chat-chip-human");
        ask.setId("chat-ask-receptionist");
        ask.setOnAction(e -> send(ASK_RECEPTIONIST));
        quickRow.getChildren().add(0, ask);
        poll = new Timeline(new KeyFrame(Duration.seconds(3), e -> refreshLive()));
        poll.setCycleCount(Animation.INDEFINITE);
        String id = MessageStore.guestChat(username);
        if (!MessageStore.messages(id).isEmpty()) {
            goLive();
            refreshLive();
            int unread = MessageStore.unread(MessageStore.guestSender(username), id);
            if (unread > 0) {
                badge.setText(String.valueOf(unread));
                badge.setVisible(true);
            }
        }
    }

    private void goLive() {
        live = true;
        quickRow.setVisible(false);
        quickRow.setManaged(false);
        input.setPromptText("Message the front desk");
        updateHeader();
    }

    private void sendToFrontDesk(String text) {
        String id = MessageStore.guestChat(guestUser);
        boolean first = !live;
        if (first) {
            goLive();
            systemNote("You asked for a receptionist. A front desk team member will reply here \u2014 "
                    + "you can close this chat and come back later.");
            if (text.equals(ASK_RECEPTIONIST)) text = "Hi, I'd like to talk to a receptionist, please.";
        }
        MessageStore.add(id, MessageStore.guestSender(guestUser), text, java.time.LocalDateTime.now());
        MessageStore.markRead(MessageStore.guestSender(guestUser), id);
        DataStore.save();
        refreshLive();
    }

    /** Show stored messages that aren't on screen yet, and update the header. */
    private void refreshLive() {
        if (!live || guestUser == null) return;
        String id = MessageStore.guestChat(guestUser);
        String me = MessageStore.guestSender(guestUser);
        java.util.List<MessageStore.Message> list = MessageStore.messages(id);
        if (list.size() < liveShown) {   // the front desk ended and reset the chat
            live = false;
            liveShown = 0;
            quickRow.setVisible(true);
            quickRow.setManaged(true);
            input.setPromptText("Aa");
            systemNote("The front desk ended this chat. Ask anything, or tap \u201cTalk to a receptionist\u201d to start a new one.");
            updateHeader();
            return;
        }
        for (int i = liveShown; i < list.size(); i++) {
            MessageStore.Message m = list.get(i);
            boolean mine = m.from.equals(me);
            addBubble(m.text, mine, i >= liveShown && liveShown > 0, mine ? null : m.from, m.clock());
        }
        liveShown = list.size();
        if (open) MessageStore.markRead(me, id);
        updateHeader();
    }

    /** Header: "Front Desk" while waiting; the receptionist's name once one replies. */
    private void updateHeader() {
        if (guestUser == null) return;
        String agent = MessageStore.agentOf(MessageStore.guestChat(guestUser));
        if (agent == null) {
            nameLabel.setText(defaultTitle);
            statusLabel.setText(live ? "Waiting for a receptionist\u2026" : defaultStatus);
            avatarLabel.setText(defaultInitials);
        } else {
            nameLabel.setText(agent);
            StaffData.Staff s = StaffData.find(agent);
            statusLabel.setText((s != null ? s.job() : "Receptionist") + "  \u00b7  Front desk");
            String[] parts = agent.split(" ");
            avatarLabel.setText((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        }
    }

    private void systemNote(String text) {
        Label note = new Label(text);
        note.setWrapText(true);
        note.setMaxWidth(290);
        note.setMinHeight(Region.USE_PREF_SIZE);
        note.getStyleClass().add("chat-system-note");
        HBox row = new HBox(note);
        row.setAlignment(Pos.CENTER);
        messages.getChildren().add(row);
    }

    /** Three dots that bounce while the "front desk" is typing. */
    private void showTyping() {
        HBox dots = new HBox(4);
        dots.getStyleClass().addAll("chat-bubble", "theirs", "chat-typing");
        dots.setAlignment(Pos.CENTER);
        ParallelTransition all = new ParallelTransition();
        for (int i = 0; i < 3; i++) {
            Circle c = new Circle(3.5);
            c.getStyleClass().add("chat-dot");
            dots.getChildren().add(c);
            TranslateTransition hop = new TranslateTransition(Duration.millis(300), c);
            hop.setByY(-4);
            hop.setAutoReverse(true);
            hop.setCycleCount(2);
            hop.setDelay(Duration.millis(i * 120));
            all.getChildren().add(hop);
        }
        SequentialTransition loop = new SequentialTransition(all, new PauseTransition(Duration.millis(250)));
        loop.setCycleCount(Animation.INDEFINITE);
        loop.play();
        HBox row = new HBox(dots);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setUserData(loop);
        typing = row;
        messages.getChildren().add(row);
    }

    private void hideTyping() {
        if (typing == null) return;
        if (typing.getUserData() instanceof Animation a) a.stop();
        messages.getChildren().remove(typing);
        typing = null;
    }

    private static final java.util.regex.Pattern MARK = java.util.regex.Pattern.compile("\\{\\{(\\w+):(.*?)\\}\\}");
    /** These marks become small coloured pills; the rest become coloured text. */
    private static final java.util.Set<String> PILLS = java.util.Set.of("cust", "staff", "new", "seen", "resolved");

    /**
     * A bot answer with colours. Each line can hold marks like {{cust:Anonymous customer}}, {{staff:Staff}},
     * {{s5:★★★★★}} (star colour by rating), {{head:Title}}, {{muted:small grey text}}, {{new:1 new}}.
     */
    static VBox rich(String text) {
        VBox box = new VBox(3);
        box.getStyleClass().add("rich-bubble");
        box.setMaxWidth(272);
        box.setPrefWidth(272);
        box.setMinHeight(Region.USE_PREF_SIZE);
        VBox target = box;   // lines go into the current coloured block, if any
        for (String line : text.split("\n", -1)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("{{begin:") && trimmed.endsWith("}}")) {
                VBox block = new VBox(3);
                block.getStyleClass().addAll("rt-block", "rt-block-" + trimmed.substring(8, trimmed.length() - 2));
                box.getChildren().add(block);
                target = block;
                continue;
            }
            if (trimmed.equals("{{end}}")) {
                target = box;
                continue;
            }
            if (line.isBlank()) {
                Region gap = new Region();
                gap.setMinHeight(4);
                target.getChildren().add(gap);
                continue;
            }
            javafx.scene.text.TextFlow flow = new javafx.scene.text.TextFlow();
            flow.setLineSpacing(1);
            java.util.regex.Matcher m = MARK.matcher(line);
            int at = 0;
            while (m.find()) {
                if (m.start() > at) flow.getChildren().add(plainText(line.substring(at, m.start())));
                String style = m.group(1), value = m.group(2);
                if (PILLS.contains(style)) {
                    Label pill = new Label(value);
                    pill.getStyleClass().addAll("rt-pill", "rt-" + style);
                    flow.getChildren().add(pill);
                } else {
                    javafx.scene.text.Text t = new javafx.scene.text.Text(value);
                    t.getStyleClass().addAll("rt-text", "rt-" + style);
                    flow.getChildren().add(t);
                }
                at = m.end();
            }
            if (at < line.length()) flow.getChildren().add(plainText(line.substring(at)));
            target.getChildren().add(flow);
        }
        return box;
    }

    private static javafx.scene.text.Text plainText(String s) {
        javafx.scene.text.Text t = new javafx.scene.text.Text(s);
        t.getStyleClass().addAll("rt-text", "rt-plain");
        return t;
    }

    /** Simple built-in answers. Edit or extend these to suit your hotel. */
    static String answer(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (q.matches(".*\\b(hi|hello|hey|good (morning|afternoon|evening))\\b.*")) {
            return "Hello! Ask me about check-in times, room prices, booking, or changing a reservation.";
        }
        if (q.contains("feedback") || q.contains("review") || q.contains("complain") || q.contains("suggest")
                || q.contains("rate my") || q.contains("rate the") || q.contains("rate your")) {
            return "We'd love to hear from you! Open the \u201cFeedback\u201d tab at the top, pick 1 to 5 stars and a topic "
                    + "(room, cleanliness, service, food, booking), and write your message. You can link it to one of your stays. "
                    + "Replies from the hotel show under \u201cYour feedback\u201d on the same page.";
        }
        if (q.contains("check-in") || q.contains("check in") || q.contains("checkin")
                || q.contains("check-out") || q.contains("check out") || q.contains("checkout") || q.contains("time")) {
            return "Check-in is from 2:00 PM and check-out is until 12:00 PM. The front desk is open 24 hours if you arrive late.";
        }
        if (q.contains("price") || q.contains("rate") || q.contains("cost") || q.contains("how much") || q.contains("room")) {
            StringBuilder sb = new StringBuilder("Here are our nightly rates:");
            java.util.Map<String, Double> from = new java.util.LinkedHashMap<>();
            for (HotelData.Room r : HotelData.rooms) from.merge(r.type, r.rate, Math::min);
            from.forEach((t, rate) -> sb.append("\n• ").append(t).append(": from ").append(Ui.money(rate)));
            return sb.toString();
        }
        if (q.contains("book") || q.contains("reserve") || q.contains("reservation")) {
            if (q.contains("cancel") || q.contains("change") || q.contains("manage")) {
                return "Open “History”, select your booking, and you can change dates, add nights or cancel before check-in. Your receipt is there too.";
            }
            return "Tap “Book a Room”, pick your dates and room, then fill in your details. You’ll get a reservation ID to keep.";
        }
        if (q.contains("cancel") || q.contains("change") || q.contains("extend") || q.contains("extra night")) {
            return "Open “History”, select your booking, and you can change dates, add nights or cancel before check-in. Your receipt is there too.";
        }
        if (q.contains("receipt")) {
            return "Your receipt appears right after you book. You can also open it any time from \u201cHistory\u201d \u2014 save it or print it from there.";
        }
        if (q.contains("pay") || q.contains("cash") || q.contains("card")) {
            return "Once the front desk approves your booking, open its receipt in \u201cHistory\u201d to pay by card, QR code or bank transfer. You can also pay at the front desk when you check in.";
        }
        if (q.contains("thank")) {
            return "You’re welcome! Enjoy your stay. 😊";
        }
        return "Thanks for your message! A front desk team member will get back to you. "
                + "For anything urgent, please visit or call the front desk — we’re open 24 hours.";
    }

    // =================================================================
    // Small helpers
    // =================================================================

    private static Button iconButton(String svg, String styleClass, double scale) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.getStyleClass().add(styleClass + "-icon");
        icon.setScaleX(scale);
        icon.setScaleY(scale);
        Button b = new Button();
        b.setGraphic(new Group(icon));
        b.getStyleClass().add(styleClass);
        b.setMinSize(34, 34);
        b.setMaxSize(34, 34);
        return b;
    }

    private static void bounce(Node n) {
        TranslateTransition up = new TranslateTransition(Duration.millis(180), n);
        up.setFromY(0);
        up.setToY(-10);
        up.setAutoReverse(true);
        up.setCycleCount(4);
        up.setInterpolator(Interpolator.EASE_OUT);
        up.play();
    }

    private static void hoverGrow(Node n) {
        ScaleTransition grow = new ScaleTransition(Duration.millis(160), n);
        n.setOnMouseEntered(e -> { grow.stop(); grow.setToX(1.08); grow.setToY(1.08); grow.playFromStart(); });
        n.setOnMouseExited(e -> { grow.stop(); grow.setToX(1); grow.setToY(1); grow.playFromStart(); });
    }
}
