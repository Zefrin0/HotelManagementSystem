import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin "Team" page. One selector at the top:
 *  - Overview: one tile per department (Housekeeping, Front Desk, Kitchen, Maintenance, Management)
 *    with who is on duty; tap a tile to see its people.
 *  - Members: everyone, grouped by department, each department in its own area.
 */
public class TeamPanel extends VBox {
    private static final String ICON_GROUP =
            "M9,11 a3.5,3.5 0 1,1 0.01,0 Z M17,11 a2.8,2.8 0 1,1 0.01,0 Z M2,20 c0,-3.5 3.2,-6 7,-6 s7,2.5 7,6 Z M15.5,20 c0,-2 -0.8,-3.8 -2.1,-5.1 0.9,-0.4 2,-0.6 3.1,-0.6 3.1,0 5.5,2 5.5,5.7 Z";

    private final Main main;
    private final StackPane body = new StackPane();
    private final Map<String, ToggleButton> views = new LinkedHashMap<>();
    private final TextField search = new TextField();
    private String view = "Overview";
    private String department;   // Members: show only this department (null = all)

    public TeamPanel(Main main) {
        this.main = main;
        getStyleClass().addAll("apple-page", "team-page");
        setSpacing(18);

        Label title = new Label("Team");
        title.getStyleClass().add("page-title");
        Label sub = new Label("Everyone at the hotel, by department. Pick a view below.");
        sub.getStyleClass().add("summary-muted");

        // ---- The one selector bar
        HBox bar = new HBox(6);
        bar.getStyleClass().add("team-selector");
        bar.setMaxWidth(Region.USE_PREF_SIZE);
        bar.setAlignment(Pos.CENTER_LEFT);
        ToggleGroup group = new ToggleGroup();
        for (String v : new String[]{"Overview", "Members"}) {
            ToggleButton b = new ToggleButton(v);
            b.setToggleGroup(group);
            b.getStyleClass().add("team-view");
            b.setId("team-view-" + v.toLowerCase());
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                department = null;
                show(v);
            });
            views.put(v, b);
            bar.getChildren().add(b);
        }
        search.setPromptText("Search name or job");
        search.setId("team-search");
        search.getStyleClass().add("team-search");
        search.setPrefWidth(240);
        search.textProperty().addListener((o, a, b) -> { if (view.equals("Members")) refreshData(); });
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox top = new HBox(12, bar, gap, search);
        top.setAlignment(Pos.CENTER_LEFT);

        body.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(new VBox(4, title, sub), top, body);
        show("Overview");
    }

    private void show(String v) {
        view = v;
        views.forEach((k, b) -> b.setSelected(k.equals(v)));
        search.setVisible(v.equals("Members"));
        search.setManaged(v.equals("Members"));
        refreshData();
        Node shown = body.getChildren().isEmpty() ? null : body.getChildren().get(0);
        if (shown != null) {
            shown.setOpacity(0);
            shown.setTranslateY(10);
            FadeTransition f = new FadeTransition(Duration.millis(220), shown);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(260), shown);
            t.setToY(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
            new ParallelTransition(f, t).play();
        }
    }

    public void refreshData() {
        body.getChildren().setAll(view.equals("Members") ? members() : overview());
    }

    // =================================================================
    // Departments
    // =================================================================

    /** Department id -> people, in a fixed order (Housekeeping, Front Desk, then the others). */
    private static Map<String, List<StaffData.Staff>> byDepartment() {
        Map<String, List<StaffData.Staff>> map = new LinkedHashMap<>();
        for (String id : MessageStore.GROUPS.keySet()) map.put(id, new ArrayList<>());
        for (StaffData.Staff s : StaffData.TEAM) {
            String id = MessageStore.groupOf(s);
            map.computeIfAbsent(id, k -> new ArrayList<>()).add(s);
        }
        return map;
    }

    private static String departmentName(String id) {
        if ("gc:frontdesk".equals(id)) return "Front Desk (Reception)";
        return MessageStore.GROUPS.getOrDefault(id, "Other staff");
    }

    private static String tone(String status) {
        return status.equals("On duty") ? "on" : status.equals("On leave") ? "leave" : "off";
    }

    // ---------- Overview: one tile per department ----------

    private Node overview() {
        FlowPane tiles = new FlowPane(16, 16);
        tiles.setId("team-overview");
        LocalTime now = LocalTime.now();
        int i = 0;
        for (Map.Entry<String, List<StaffData.Staff>> e : byDepartment().entrySet()) {
            List<StaffData.Staff> people = e.getValue();
            int onDuty = 0, onLeave = 0;
            for (StaffData.Staff s : people) {
                String st = s.status(now);
                if (st.equals("On duty")) onDuty++;
                else if (st.equals("On leave")) onLeave++;
            }
            SVGPath icon = new SVGPath();
            icon.setContent(ICON_GROUP);
            icon.getStyleClass().add("team-dept-icon");
            StackPane badge = new StackPane(new Group(icon));
            badge.getStyleClass().addAll("team-dept-badge", "dept-" + (i % 5));
            badge.setMinSize(46, 46);
            badge.setMaxSize(46, 46);
            Label name = new Label(departmentName(e.getKey()));
            name.getStyleClass().add("team-dept-name");
            Label count = new Label(people.size() + (people.size() == 1 ? " person" : " people"));
            count.getStyleClass().add("summary-muted");
            VBox head = new VBox(2, name, count);
            HBox top = new HBox(12, badge, head);
            top.setAlignment(Pos.CENTER_LEFT);

            Label duty = new Label(onDuty + " on duty");
            duty.getStyleClass().addAll("staff-status", "on");
            Label off = new Label((people.size() - onDuty - onLeave) + " off");
            off.getStyleClass().addAll("staff-status", "off");
            Label leave = new Label(onLeave + " on leave");
            leave.getStyleClass().addAll("staff-status", "leave");
            HBox pills = new HBox(6, duty, off, leave);

            // Faces of the people in it
            HBox faces = new HBox(-8);
            for (int k = 0; k < Math.min(6, people.size()); k++) faces.getChildren().add(face(people.get(k).name(), 30));
            if (people.size() > 6) {
                Label more = new Label("+" + (people.size() - 6));
                more.getStyleClass().add("summary-muted");
                more.setPadding(new Insets(0, 0, 0, 14));
                faces.getChildren().add(more);
            }
            faces.setAlignment(Pos.CENTER_LEFT);

            Button open = new Button("See people  ›");
            open.getStyleClass().add("pill-link");
            String dept = e.getKey();
            open.setOnAction(ev -> openDepartment(dept));

            VBox tile = new VBox(14, top, pills, faces, open);
            tile.getStyleClass().addAll("apple-card", "team-dept-tile");
            tile.setPrefWidth(300);
            tile.setId("team-dept-" + dept.substring(3));
            tile.setOnMouseClicked(ev -> openDepartment(dept));
            tiles.getChildren().add(tile);
            i++;
        }
        return tiles;
    }

    private void openDepartment(String dept) {
        department = dept;
        view = "Members";
        views.forEach((k, b) -> b.setSelected(k.equals("Members")));
        search.setVisible(true);
        search.setManaged(true);
        show("Members");
    }

    // ---------- Members: each department in its own area ----------

    private Node members() {
        VBox areas = new VBox(18);
        areas.setId("team-members");
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        if (department != null) {
            Button all = new Button("‹  All departments");
            all.getStyleClass().add("pill-outline");
            all.setOnAction(e -> { department = null; show("Members"); });
            Label only = new Label("Showing " + departmentName(department));
            only.getStyleClass().add("summary-muted");
            HBox back = new HBox(12, all, only);
            back.setAlignment(Pos.CENTER_LEFT);
            areas.getChildren().add(back);
        }
        LocalTime now = LocalTime.now();
        int shown = 0;
        for (Map.Entry<String, List<StaffData.Staff>> e : byDepartment().entrySet()) {
            if (department != null && !department.equals(e.getKey())) continue;
            List<StaffData.Staff> people = new ArrayList<>();
            for (StaffData.Staff s : e.getValue()) {
                if (q.isEmpty() || (s.name() + " " + s.job()).toLowerCase(Locale.ROOT).contains(q)) people.add(s);
            }
            if (people.isEmpty()) continue;
            people.sort(java.util.Comparator.comparingInt((StaffData.Staff s) -> s.active(now) ? 0 : s.onLeave() ? 2 : 1)
                    .thenComparing(StaffData.Staff::name));
            int onDuty = 0;
            for (StaffData.Staff s : people) if (s.active(now)) onDuty++;

            Label name = new Label(departmentName(e.getKey()));
            name.getStyleClass().add("step-title");
            Label count = new Label(people.size() + (people.size() == 1 ? " person" : " people") + "  ·  " + onDuty + " on duty now");
            count.getStyleClass().add("summary-muted");
            Region g = new Region();
            HBox.setHgrow(g, Priority.ALWAYS);
            Button chat = new Button("Group chat  ›");
            chat.getStyleClass().add("pill-link");
            String dept = e.getKey();
            chat.setOnAction(ev -> main.openConversation(dept));
            HBox head = new HBox(10, new VBox(2, name, count), g, chat);
            head.setAlignment(Pos.CENTER_LEFT);

            VBox rows = new VBox(2);
            for (StaffData.Staff s : people) rows.getChildren().add(memberRow(s, now));
            VBox area = new VBox(12, head, rows);
            area.getStyleClass().addAll("apple-card", "team-area");
            area.setId("team-area-" + dept.substring(3));
            areas.getChildren().add(area);
            shown++;
        }
        if (shown == 0) {
            Label none = new Label("Nobody matches “" + search.getText().trim() + "”.");
            none.getStyleClass().add("summary-muted");
            areas.getChildren().add(none);
        }
        return areas;
    }

    /** Same row as on the Dashboard (status menu, Set day off), plus a Message button. */
    private Node memberRow(StaffData.Staff s, LocalTime now) {
        Dashboard dash = main.dashboard();
        Button message = new Button("Message");
        message.getStyleClass().add("pill-outline");
        message.setMinWidth(Region.USE_PREF_SIZE);
        message.setOnAction(e -> main.openConversation(MessageStore.dm(adminName(), s.name())));
        if (dash != null && dash.staffRowFor(s) instanceof HBox row) {
            row.getChildren().add(message);
            row.setId("team-member-" + s.name().toLowerCase().replace(' ', '-'));
            return row;
        }
        Label name = new Label(s.name());
        name.getStyleClass().add("staff-name");
        Label job = new Label(s.job());
        job.getStyleClass().add("staff-job");
        VBox who = new VBox(1, name, job);
        HBox.setHgrow(who, Priority.ALWAYS);
        String status = s.status(now);
        Label pill = new Label(status);
        pill.getStyleClass().addAll("staff-status", tone(status));
        HBox row = new HBox(14, face(s.name(), 40), who, pill, message);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("staff-row");
        return row;
    }

    private String adminName() {
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        return me != null ? me.name() : "Andrea Villanueva";
    }

    private static Node face(String name, double size) {
        String[] parts = name.split(" ");
        Label l = new Label((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        l.getStyleClass().add("avatar-text");
        StackPane f = new StackPane(l);
        f.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(name.hashCode() % 5));
        f.setStyle("-fx-background-radius: " + size / 2 + "; -fx-border-color: white; -fx-border-radius: " + size / 2 + "; -fx-border-width: 2;");
        f.setMinSize(size, size);
        f.setMaxSize(size, size);
        return f;
    }
}
