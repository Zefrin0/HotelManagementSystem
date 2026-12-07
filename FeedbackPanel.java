import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Feedback page. What it shows depends on who is signed in:
 *  - Customer: send feedback about the hotel or a stay, and see their own feedback with the hotel's replies.
 *  - Staff: send anonymous feedback (their name is never saved).
 *  - Receptionist: customer feedback (customers shown as anonymous), reply to it, and send anonymous staff feedback.
 *  - Manager: customer feedback and staff feedback, both anonymous.
 *  - Administrator: customer feedback with the customer's name, and staff feedback (anonymous).
 */
public class FeedbackPanel extends VBox {
    private final Main main;
    private final Role role;
    private final VBox body = new VBox(14);
    private final HBox stats = new HBox(12);
    private final TextField search = new TextField();
    private String view;          // "Customers", "Staff" or "Send"
    private String filter = "All";
    private final java.util.Map<String, ToggleButton> viewButtons = new java.util.LinkedHashMap<>();

    public FeedbackPanel(Main main) {
        this.main = main;
        this.role = main.getRole();
        getStyleClass().addAll("apple-page", "feedback-page");
        setSpacing(18);

        Label title = new Label("Feedback");
        title.getStyleClass().add("page-title");
        Label sub = new Label(switch (role) {
            case CUSTOMER -> "Tell us how we did. Every message is read by our team.";
            case EMPLOYEE -> "Share ideas or concerns with management. Your name is never saved, so it stays anonymous.";
            case RECEPTIONIST -> "What guests say about their stay (shown without names). You can also send anonymous staff feedback.";
            case MANAGER -> "Guest feedback and staff feedback. Both are anonymous.";
            case ADMIN -> "Guest feedback with the guest's name, and anonymous staff feedback.";
        });
        sub.getStyleClass().add("summary-muted");
        sub.setWrapText(true);
        getChildren().add(new VBox(4, title, sub));

        List<String> views = switch (role) {
            case CUSTOMER, EMPLOYEE -> List.of();
            case RECEPTIONIST -> List.of("Customers", "Send");
            default -> List.of("Customers", "Staff");
        };
        view = role == Role.CUSTOMER || role == Role.EMPLOYEE ? "Send" : "Customers";
        if (!views.isEmpty()) {
            HBox bar = new HBox(6);
            bar.getStyleClass().add("team-selector");
            bar.setMaxWidth(Region.USE_PREF_SIZE);
            ToggleGroup tg = new ToggleGroup();
            for (String v : views) {
                ToggleButton b = new ToggleButton(switch (v) {
                    case "Customers" -> "Customer feedback";
                    case "Staff" -> "Staff feedback";
                    default -> "Send anonymous feedback";
                });
                b.setToggleGroup(tg);
                b.getStyleClass().add("team-view");
                b.setId("feedback-view-" + v.toLowerCase(Locale.ROOT));
                b.setMinWidth(Region.USE_PREF_SIZE);
                b.setOnAction(e -> { b.setSelected(true); view = v; filter = "All"; refreshData(); });
                viewButtons.put(v, b);
                bar.getChildren().add(b);
            }
            viewButtons.get(view).setSelected(true);
            search.setPromptText("Search feedback");
            search.getStyleClass().add("team-search");
            search.setPrefWidth(220);
            search.textProperty().addListener((o, a, b) -> refreshData());
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            HBox top = new HBox(12, bar, gap, search);
            top.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(top, stats);
        }
        getChildren().add(body);
        refreshData();
    }

    /** When set (Messages › Feedback), called after a reply or status change instead of rebuilding this page. */
    Runnable onChange;

    private void changed() {
        if (onChange != null) onChange.run();
        else refreshData();
    }

    /** One feedback card with reply and status buttons, for the Messages › Feedback view. */
    Node cardFor(FeedbackStore.Feedback f) {
        return card(f, true, f.fromStaff);
    }

    /** Name shown for who sent it: the admin sees a guest's name; everyone else sees "Anonymous". */
    static String senderFor(FeedbackStore.Feedback f, Role viewer) {
        if (f.fromStaff) return "Anonymous staff member";
        return viewer == Role.ADMIN ? f.customerName : "Anonymous customer";
    }

    private String me() {
        StaffData.Staff s = StaffData.forAccount(main.getSignedInUser());
        return s != null ? s.name() : role == Role.ADMIN ? "Administrator" : "Front desk";
    }

    public void refreshData() {
        body.getChildren().clear();
        boolean viewer = role == Role.RECEPTIONIST || role == Role.MANAGER || role == Role.ADMIN;
        search.setVisible(viewer && !view.equals("Send"));
        stats.setVisible(viewer && !view.equals("Send"));
        stats.setManaged(stats.isVisible());
        switch (view) {
            case "Send" -> {
                if (role == Role.CUSTOMER) {
                    body.getChildren().add(form(false));
                    body.getChildren().add(myFeedback());
                } else {
                    body.getChildren().add(form(true));
                }
            }
            case "Staff" -> showList(FeedbackStore.staff(), true);   // staff and receptionists together
            default -> showList(FeedbackStore.customers(), false);
        }
    }

    // =================================================================
    // Sending
    // =================================================================

    private Node form(boolean staff) {
        int[] rating = {0};
        HBox stars = new HBox(4);
        Label ratingText = new Label(staff ? "How do you feel about work lately?" : "How was your experience?");
        ratingText.getStyleClass().add("summary-muted");
        String[] words = staff ? new String[]{"Very unhappy", "Unhappy", "Okay", "Happy", "Very happy"}
                : new String[]{"Poor", "Fair", "Good", "Very good", "Excellent"};
        List<Button> starButtons = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            int value = i;
            Button star = new Button("★");
            star.getStyleClass().add("fb-star");
            star.setId("feedback-star-" + i);
            star.setOnAction(e -> {
                rating[0] = value;
                for (int k = 0; k < starButtons.size(); k++) {
                    starButtons.get(k).getStyleClass().remove("on");
                    if (k < value) starButtons.get(k).getStyleClass().add("on");
                }
                ratingText.setText(value + " of 5  ·  " + words[value - 1]);
            });
            starButtons.add(star);
            stars.getChildren().add(star);
        }
        HBox ratingRow = new HBox(12, stars, ratingText);
        ratingRow.setAlignment(Pos.CENTER_LEFT);

        ComboBox<String> topic = new ComboBox<>();
        topic.getItems().addAll(staff ? FeedbackStore.STAFF_TOPICS : FeedbackStore.CUSTOMER_TOPICS);
        topic.setValue(topic.getItems().get(0));
        topic.setId("feedback-topic");
        topic.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> about = new ComboBox<>();
        about.getItems().add("The hotel in general");
        if (!staff) {
            for (HotelData.Reservation r : HotelData.bookingsForAccount(main.getSignedInUser())) {
                about.getItems().add("Booking #" + r.id + "  ·  Room " + r.roomNumber + "  ·  " + Receipt.day(r.checkIn));
            }
        }
        about.setValue(about.getItems().get(0));
        about.setId("feedback-about");
        about.setMaxWidth(Double.MAX_VALUE);

        TextArea text = new TextArea();
        text.setPromptText(staff ? "What would you like management to know? Please don't write your name."
                : "Tell us what you liked or what we can do better.");
        text.setWrapText(true);
        text.setPrefRowCount(5);
        text.setId("feedback-text");
        Label error = new Label();
        error.getStyleClass().add("fb-error");
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        Button send = new Button(staff ? "Send anonymously" : "Send feedback");
        send.getStyleClass().add("mg-btn-primary");
        send.setId("feedback-send");
        send.setOnAction(e -> {
            String t = text.getText() == null ? "" : text.getText().trim();
            if (rating[0] == 0) { error.setText("Please pick a rating (1 to 5 stars)."); return; }
            if (t.length() < 5) { error.setText("Please write a few words."); return; }
            if (staff) {
                FeedbackStore.fromStaff("Staff", rating[0], topic.getValue(), t);   // receptionists count as staff too
            } else {
                String about0 = about.getValue().equals("The hotel in general") ? "" : about.getValue();
                FeedbackStore.fromCustomer(main.getSignedInUser(), customerName(), rating[0], topic.getValue(), t, about0);
            }
            DataStore.save();
            Ui.message(this, staff
                    ? "Thank you. Your feedback was sent anonymously. Nobody, not even the manager or administrator, can see who wrote it."
                    : "Thank you for your feedback! Our team will read it soon, and any reply shows below.");
            refreshData();
        });

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c1, c2);
        grid.add(labelled("Topic", topic), 0, 0);
        if (!staff) grid.add(labelled("About", about), 1, 0);

        Label heading = new Label(staff ? "Send anonymous feedback" : "Give feedback");
        heading.getStyleClass().add("step-title");
        VBox card = new VBox(14, heading, labelled("Rating", ratingRow), grid, labelled("Message", text), error, send);
        if (staff) {
            Label lock = new Label("Anonymous: your name, username and the time you sent it are not saved. Managers and the "
                    + "administrator only see the rating, topic, message, date and that it came from a staff member.");
            lock.getStyleClass().add("fb-anon-note");
            lock.setWrapText(true);
            card.getChildren().add(1, lock);
        }
        card.getStyleClass().addAll("apple-card", "fb-form");
        card.setMaxWidth(760);
        return card;
    }

    /** The customer's name for the administrator: their latest booking's guest name, else the username. */
    private String customerName() {
        String user = main.getSignedInUser();
        List<HotelData.Reservation> mine = HotelData.bookingsForAccount(user);
        if (!mine.isEmpty() && mine.get(0).guest != null && !mine.get(0).guest.isBlank()) return mine.get(0).guest;
        return user.equalsIgnoreCase("customer") ? "Demo customer" : user;
    }

    private Node myFeedback() {
        VBox box = new VBox(10);
        Label t = new Label("Your feedback");
        t.getStyleClass().add("step-title");
        box.getChildren().add(t);
        List<FeedbackStore.Feedback> mine = FeedbackStore.byCustomer(main.getSignedInUser());
        for (FeedbackStore.Feedback f : mine) box.getChildren().add(card(f, false, false));
        if (mine.isEmpty()) {
            Label none = new Label("You haven't sent any feedback yet.");
            none.getStyleClass().add("summary-muted");
            box.getChildren().add(none);
        }
        box.setMaxWidth(760);
        return box;
    }

    // =================================================================
    // Reading (receptionist, manager, administrator)
    // =================================================================

    private void showList(List<FeedbackStore.Feedback> all, boolean staff) {
        // Summary
        double sum = 0;
        int newCount = 0;
        int[] perStar = new int[6];
        for (FeedbackStore.Feedback f : all) {
            sum += f.rating;
            perStar[f.rating]++;
            if (f.status.equals("New")) newCount++;
        }
        stats.getChildren().setAll(
                stat(all.isEmpty() ? "—" : String.format("%.1f ★", sum / all.size()), "Average rating", "fb-stat-accent"),
                stat(String.valueOf(all.size()), staff ? "From staff" : "From guests", "fb-stat"),
                stat(String.valueOf(newCount), "New", newCount > 0 ? "fb-stat-new" : "fb-stat"),
                stat(String.valueOf(perStar[4] + perStar[5]), "Happy (4–5 ★)", "fb-stat"),
                stat(String.valueOf(perStar[1] + perStar[2]), "Unhappy (1–2 ★)", "fb-stat"));

        // Filter chips
        HBox chips = new HBox(6);
        ToggleGroup tg = new ToggleGroup();
        for (String f : new String[]{"All", "New", "Seen", "Resolved"}) {
            ToggleButton b = new ToggleButton(f);
            b.setToggleGroup(tg);
            b.getStyleClass().add("mg-chip");
            b.setSelected(f.equals(filter));
            b.setOnAction(e -> { filter = f; refreshData(); });
            chips.getChildren().add(b);
        }
        Label privacy = new Label(staff
                ? "Staff feedback (staff and receptionists) is anonymous. Who sent it is never saved."
                : role == Role.ADMIN ? "As administrator you can see who sent each one."
                : "Guests are shown as anonymous. Only the administrator can see names.");
        privacy.getStyleClass().add("fb-anon-note");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox tools = new HBox(12, chips, gap, privacy);
        tools.setAlignment(Pos.CENTER_LEFT);
        body.getChildren().add(tools);

        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (FeedbackStore.Feedback f : all) {
            if (!filter.equals("All") && !f.status.equals(filter)) continue;
            String hay = (f.topic + " " + f.text + " " + f.about + (role == Role.ADMIN ? " " + f.customerName + " " + f.username : ""))
                    .toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            body.getChildren().add(card(f, true, staff));
            shown++;
        }
        if (shown == 0) {
            Label none = new Label(all.isEmpty() ? "No feedback yet." : "Nothing matches.");
            none.getStyleClass().add("summary-muted");
            none.setPadding(new Insets(8, 0, 0, 4));
            body.getChildren().add(none);
        }
    }

    private Node card(FeedbackStore.Feedback f, boolean manage, boolean staff) {
        Label stars = starsLabel(f.rating);
        Label topic = tag(f.topic, "fb-topic");
        Label status = tag(f.status, "fb-status-" + f.status.toLowerCase(Locale.ROOT));
        Label date = new Label(f.at);
        date.getStyleClass().add("summary-muted");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);

        // Who sent it: only the administrator sees a customer's name; staff feedback has no name at all.
        Node who;
        if (!manage) {
            who = new Label("");
        } else if (staff) {
            who = whoLabel(senderFor(f, role), "?", "staff");
        } else if (role == Role.ADMIN) {
            who = whoLabel(f.customerName + "  ·  @" + f.username, initials(f.customerName), "cust-named");
        } else {
            who = whoLabel("Anonymous customer", "?", "cust");
        }
        HBox top = new HBox(10, stars, topic, status, gap, who);
        top.setAlignment(Pos.CENTER_LEFT);

        Label text = new Label(f.text);
        text.setWrapText(true);
        text.getStyleClass().add("fb-text");
        VBox card = new VBox(6, top, text);
        if (!f.about.isEmpty()) {
            Label about = new Label("About: " + f.about);
            about.getStyleClass().add("summary-muted");
            card.getChildren().add(about);
        }
        Label when = new Label("Sent " + f.at);
        when.getStyleClass().add("summary-muted");
        if (manage) card.getChildren().add(when);
        top.getChildren().remove(date);

        for (FeedbackStore.Reply r : f.replies) {
            Label head = new Label((role == Role.CUSTOMER ? "Reply from the hotel" : "Reply by " + r.by) + "  ·  " + r.at);
            head.getStyleClass().add("fb-reply-head");
            Label body0 = new Label(r.text);
            body0.setWrapText(true);
            body0.getStyleClass().add("fb-reply-text");
            VBox reply = new VBox(2, head, body0);
            reply.getStyleClass().add("fb-reply");
            card.getChildren().add(reply);
        }
        if (!manage && f.replies.isEmpty()) {
            Label wait = new Label(f.status.equals("New") ? "Sent. Our team will read it soon." : "Read by our team.");
            wait.getStyleClass().add("summary-muted");
            card.getChildren().add(wait);
        }

        if (manage) {
            HBox actions = new HBox(8);
            actions.setAlignment(Pos.CENTER_LEFT);
            if (!staff) {
                TextField reply = new TextField();
                reply.setPromptText("Write a reply to the guest…");
                reply.getStyleClass().add("fb-reply-input");
                HBox.setHgrow(reply, Priority.ALWAYS);
                Button send = new Button("Reply");
                send.getStyleClass().add("mg-btn-primary");
                send.setMinWidth(Region.USE_PREF_SIZE);
                Runnable doReply = () -> {
                    String t = reply.getText() == null ? "" : reply.getText().trim();
                    if (t.isEmpty()) return;
                    f.replies.add(new FeedbackStore.Reply(me(), t));
                    if (f.status.equals("New")) f.status = "Seen";
                    DataStore.save();
                    changed();
                };
                send.setOnAction(e -> doReply.run());
                reply.setOnAction(e -> doReply.run());
                actions.getChildren().addAll(reply, send);
            } else {
                Region g = new Region();
                HBox.setHgrow(g, Priority.ALWAYS);
                actions.getChildren().add(g);
            }
            if (f.status.equals("New")) actions.getChildren().add(action("Mark seen", "mg-btn", () -> f.status = "Seen"));
            if (!f.status.equals("Resolved")) actions.getChildren().add(action("Resolve", "mg-btn-done", () -> f.status = "Resolved"));
            else actions.getChildren().add(action("Reopen", "mg-btn", () -> f.status = "Seen"));
            card.getChildren().add(actions);
        }
        card.getStyleClass().addAll("fb-card", "fb-rate-" + f.rating, f.fromStaff ? "fb-card-staff" : "fb-card-cust");
        if (manage && f.status.equals("New")) card.getStyleClass().add("fb-card-new");
        return card;
    }

    private Button action(String text, String style, Runnable change) {
        Button b = new Button(text);
        b.getStyleClass().add(style);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> { change.run(); DataStore.save(); changed(); });
        return b;
    }

    // =================================================================
    // Pieces
    // =================================================================

    /** Coloured stars: 5 gold, 4 green, 3 blue, 2 orange, 1 red (empty stars grey). */
    static Label starsLabel(int rating) {
        int r = Math.max(1, Math.min(5, rating));
        Label filled = new Label("\u2605".repeat(r));
        filled.getStyleClass().addAll("fb-stars", "fb-s" + r);
        Label empty = new Label("\u2605".repeat(5 - r));
        empty.getStyleClass().addAll("fb-stars", "fb-s0");
        filled.setGraphic(empty);
        filled.setContentDisplay(ContentDisplay.RIGHT);
        filled.setGraphicTextGap(0);
        filled.setMinWidth(Region.USE_PREF_SIZE);
        return filled;
    }

    private static String initials(String name) {
        String[] p = (name == null || name.isBlank() ? "?" : name.trim()).split("\\s+");
        return (p[0].substring(0, 1) + (p.length > 1 ? p[p.length - 1].substring(0, 1) : "")).toUpperCase();
    }

    /** kind: "cust" (anonymous customer), "cust-named" (admin view) or "staff". */
    private static Node whoLabel(String text, String initials, String kind) {
        boolean anonymous = !kind.equals("cust-named");
        Label avatar = new Label(initials);
        avatar.getStyleClass().addAll("fb-avatar", kind.startsWith("cust") ? "fb-avatar-cust" : "fb-avatar-staff");
        avatar.setMinSize(22, 22);
        avatar.setMaxSize(22, 22);
        avatar.setAlignment(Pos.CENTER);
        Label l = new Label(text);
        l.getStyleClass().addAll(anonymous ? "fb-who-anon" : "fb-who", kind.startsWith("cust") ? "fb-who-cust" : "fb-who-staff");
        HBox box = new HBox(8, avatar, l);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Label tag(String text, String style) {
        Label l = new Label(text);
        l.getStyleClass().addAll("mg-tag", style);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static Node stat(String value, String label, String style) {
        Label v = new Label(value);
        v.getStyleClass().add("fb-stat-value");
        Label l = new Label(label);
        l.getStyleClass().add("fb-stat-label");
        VBox box = new VBox(2, v, l);
        box.getStyleClass().addAll("fb-stat-box", style);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static VBox labelled(String label, Node field) {
        Label l = new Label(label);
        l.getStyleClass().add("fb-label");
        return new VBox(6, l, field);
    }
}
