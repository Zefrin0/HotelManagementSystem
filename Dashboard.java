import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Staff dashboard: a moving-lobby banner with a greeting, then tiles for rooms, requests waiting
 * for approval, today's arrivals and departures, (administrators only) revenue, mini graphs of
 * the last 6 months, and the team with who is on duty right now.
 */
public class Dashboard extends VBox {
    private final Main main;
    private final Label totalRooms = metric("total-rooms");
    private final Label availableRooms = metric("available-rooms");
    private final Label occupiedRooms = metric("occupied-rooms");
    private final Label reservedRooms = metric("reserved-rooms");
    private final Label pending = metric("pending-requests");
    private final Label arrivals = metric("arrivals-today");
    private final Label departures = metric("departures-today");
    private final Label revenue = metric("revenue");
    private final Label yearRevenue = metric("year-revenue");
    private final Label greeting = new Label();
    // Mini graphs
    private final Sparkline bookingsSpark = new Sparkline();
    private final Sparkline revenueSpark = new Sparkline();
    private final Label bookingsNow = new Label();
    private final Label bookingsDelta = new Label();
    private final Label revenueNow = new Label();
    private final Label revenueDelta = new Label();
    private final HBox sparkMonths = new HBox();
    private final HBox sparkMonths2 = new HBox();
    // Team
    private final VBox teamList = new VBox(2);
    private final Label teamSummary = new Label();
    private String teamFilter = "All";

    private static final String I_ROOMS = "M2,6 h2 v7 h7 V9 h8 a3,3 0 0,1 3,3 v7 h-2 v-2 H4 v2 H2 Z M5,10.5 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z";
    private static final String I_CHECK = "M9,16.2 L4.8,12 3.4,13.4 9,19 21,7 19.6,5.6 Z";
    private static final String I_DOOR = "M5,3 h11 v18 H5 Z M7,5 v14 h7 V5 Z M11,11 h2 v2 h-2 Z";
    private static final String I_CAL = "M4,5 h16 a1,1 0 0,1 1,1 v14 a1,1 0 0,1 -1,1 H4 a1,1 0 0,1 -1,-1 V6 a1,1 0 0,1 1,-1 Z "
            + "M5,10 v9 h14 v-9 Z M7,2 h2 v5 h-2 Z M15,2 h2 v5 h-2 Z";
    private static final String I_BELL = "M12,2 a1.5,1.5 0 0,1 1.5,1.5 v0.7 A6,6 0 0,1 18,10 v5 l2,2 v1 H4 v-1 l2,-2 v-5 a6,6 0 0,1 4.5,-5.8 v-0.7 A1.5,1.5 0 0,1 12,2 Z "
            + "M10,20 h4 a2,2 0 0,1 -4,0 Z";
    private static final String I_IN = "M10,17 l1.4,1.4 L17.8,12 11.4,5.6 10,7 l4,4 H3 v2 h11 Z M19,3 h-7 v2 h7 v14 h-7 v2 h7 a2,2 0 0,0 2,-2 V5 a2,2 0 0,0 -2,-2 Z";
    private static final String I_OUT = "M14,17 l-1.4,1.4 L6.2,12 12.6,5.6 14,7 l-4,4 h11 v2 H10 Z M5,3 h7 v2 H5 v14 h7 v2 H5 a2,2 0 0,1 -2,-2 V5 a2,2 0 0,1 2,-2 Z";
    private static final String I_MONEY = "M2,6 h20 v12 H2 Z M4,8 v8 h16 V8 Z M12,9 a3,3 0 1,1 -0.01,0 Z";

    public Dashboard(Main main) {
        this.main = main;
        getStyleClass().addAll("apple-page", "dashboard");
        setSpacing(22);
        boolean admin = main.getRole() == Role.ADMIN;

        // ---------- Banner ----------
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/login-bg-1.jpg");
        Region shade = new Region();
        shade.getStyleClass().add("history-hero-shade");
        shade.setMouseTransparent(true);
        Label date = new Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)).toUpperCase());
        date.getStyleClass().add("lobby-eyebrow");
        greeting.getStyleClass().add("history-hero-title");
        Label sub = new Label(admin
                ? "Here's how the hotel is doing today: rooms, guests and revenue at a glance."
                : "Here's today at the front desk: arrivals, departures and booking requests to approve.");
        sub.getStyleClass().add("history-hero-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(520);
        VBox text = new VBox(6, date, greeting, sub);

        HBox quick = new HBox(10);
        if (admin) {
            quick.getChildren().addAll(
                    action("Manage rooms", () -> main.showPage("Rooms")),
                    action("View reports", () -> main.showPage("Reports")));
        } else {
            quick.getChildren().addAll(
                    action("Approve requests", () -> main.showPage("Reservations")),
                    action("Check guests in / out", () -> main.showPage("Reception")));
        }
        VBox overlay = new VBox(16, text, quick);
        overlay.setPadding(new Insets(28, 30, 26, 30));
        overlay.setAlignment(Pos.BOTTOM_LEFT);
        StackPane hero = new StackPane(lobby, shade, overlay);
        hero.getStyleClass().add("history-hero");
        hero.setMinHeight(260);
        hero.setPrefHeight(260);
        hero.setMaxHeight(260);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(44);
        clip.setArcHeight(44);
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        hero.setClip(clip);

        // ---------- Tiles ----------
        Label roomsTitle = sectionTitle("Rooms");
        FlowPane roomTiles = new FlowPane(12, 12,
                tile(I_ROOMS, "Total rooms", totalRooms, "tone-neutral"),
                tile(I_CHECK, "Available", availableRooms, "tone-green"),
                tile(I_CAL, "Reserved", reservedRooms, "tone-amber"),
                tile(I_DOOR, "Occupied", occupiedRooms, "tone-blue"));
        Label todayTitle = sectionTitle("Today");
        FlowPane todayTiles = new FlowPane(12, 12,
                tile(I_BELL, "Requests to approve", pending, "tone-amber"),
                tile(I_IN, "Arrivals today", arrivals, "tone-green"),
                tile(I_OUT, "Departures today", departures, "tone-blue"));
        if (admin) {
            todayTiles.getChildren().addAll(
                    tile(I_MONEY, "Revenue in " + LocalDate.now().getYear(), yearRevenue, "tone-accent"),
                    tile(I_MONEY, "All recorded", revenue, "tone-neutral"));
        }

        // ---------- Mini graphs ----------
        Label trendTitle = sectionTitle("Last 6 months");
        HBox trends = new HBox(16, sparkCard("Bookings", bookingsNow, bookingsDelta, bookingsSpark, sparkMonths),
                sparkCard(admin ? "Booking revenue" : "Booking value", revenueNow, revenueDelta, revenueSpark, sparkMonths2));
        for (Node n : trends.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);

        // ---------- Team ----------
        Label teamTitle = sectionTitle("Team");
        Node team = teamCard();

        getChildren().addAll(hero, roomsTitle, roomTiles, todayTitle, todayTiles, trendTitle, trends, teamTitle, team);
        refreshData();

        // Tiles pop in one after another.
        int i = 0;
        for (Pane pane : new Pane[]{roomTiles, todayTiles, trends}) {
            for (Node n : pane.getChildren()) {
                n.setOpacity(0);
                n.setTranslateY(16);
                FadeTransition f = new FadeTransition(Duration.millis(380), n);
                f.setToValue(1);
                TranslateTransition t = new TranslateTransition(Duration.millis(460), n);
                t.setToY(0);
                t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
                ParallelTransition both = new ParallelTransition(f, t);
                both.setDelay(Duration.millis(140 + 60L * i++));
                both.play();
            }
        }
    }

    // =================================================================
    // Mini graphs
    // =================================================================

    private static VBox sparkCard(String title, Label now, Label delta, Sparkline spark, HBox months) {
        Label t = new Label(title);
        t.getStyleClass().add("metric-heading");
        now.getStyleClass().add("spark-now");
        delta.getStyleClass().add("spark-delta");
        HBox values = new HBox(10, now, delta);
        values.setAlignment(Pos.BASELINE_LEFT);
        spark.setPrefHeight(70);
        spark.setMinHeight(70);
        months.getStyleClass().add("spark-months");
        VBox card = new VBox(8, t, values, spark, months);
        card.getStyleClass().addAll("dash-tile", "spark-card");
        card.setMinWidth(280);
        return card;
    }

    /** Booking count and value for each of the last 6 months (oldest first), by check-in month. */
    private static double[][] lastSixMonths() {
        double[] count = new double[6];
        double[] value = new double[6];
        java.time.YearMonth current = java.time.YearMonth.now();
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equals("Cancelled")) continue;
            try {
                java.time.YearMonth ym = java.time.YearMonth.from(LocalDate.parse(r.checkIn));
                long back = java.time.temporal.ChronoUnit.MONTHS.between(ym, current);
                if (back < 0 || back > 5) continue;
                int i = 5 - (int) back;
                count[i]++;
                value[i] += HotelData.getTotalBill(r.id);
            } catch (Exception ignored) {
                // skip unreadable dates
            }
        }
        return new double[][]{count, value};
    }

    private static void fillMonths(HBox row) {
        row.getChildren().clear();
        java.time.YearMonth current = java.time.YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            Label m = new Label(current.minusMonths(i).getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH));
            m.getStyleClass().add("spark-month");
            m.setMaxWidth(Double.MAX_VALUE);
            m.setAlignment(i == 5 ? Pos.CENTER_LEFT : i == 0 ? Pos.CENTER_RIGHT : Pos.CENTER);
            HBox.setHgrow(m, Priority.ALWAYS);
            row.getChildren().add(m);
        }
    }

    /** "Last month vs the month before" for the label under the big number. */
    private static void setDelta(Label label, double latest, double before, boolean money) {
        label.getStyleClass().removeAll("up", "down", "flat");
        if (before <= 0) {
            label.setText("this month so far");
            label.getStyleClass().add("flat");
            return;
        }
        double pct = (latest - before) / before * 100;
        label.setText((pct >= 0 ? "\u25b2 " : "\u25bc ") + String.format("%.0f%%", Math.abs(pct)) + " vs last month");
        label.getStyleClass().add(pct >= 0 ? "up" : "down");
    }

    // =================================================================
    // Team
    // =================================================================

    private Node teamCard() {
        teamSummary.getStyleClass().add("summary-muted");
        teamSummary.setId("team-summary");
        HBox filters = new HBox(6);
        javafx.scene.control.ToggleGroup group = new javafx.scene.control.ToggleGroup();
        for (String f : new String[]{"All", "On duty", "Off duty", "On leave"}) {
            javafx.scene.control.ToggleButton chip = new javafx.scene.control.ToggleButton(f);
            chip.getStyleClass().add("filter-chip");
            chip.setToggleGroup(group);
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setId("team-filter-" + f.toLowerCase().replace(' ', '-'));
            chip.setSelected(f.equals("All"));
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                teamFilter = f;
                refreshTeam();
            });
            filters.getChildren().add(chip);
        }
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(12, teamSummary, g, filters);
        top.setAlignment(Pos.CENTER_LEFT);
        teamList.setId("team-list");
        VBox card = new VBox(14, top, teamList);
        card.getStyleClass().add("apple-card");
        return card;
    }

    private void refreshTeam() {
        LocalTime now = LocalTime.now();
        int onDuty = 0;
        for (StaffData.Staff s : StaffData.TEAM) if (s.active(now)) onDuty++;
        teamSummary.setText(onDuty + " of " + StaffData.TEAM.size() + " on duty right now  \u00b7  "
                + now.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)));
        teamList.getChildren().clear();
        // On duty first, then off duty, then on leave.
        java.util.List<StaffData.Staff> sorted = new java.util.ArrayList<>(StaffData.TEAM);
        sorted.sort(java.util.Comparator.comparingInt((StaffData.Staff s) -> s.active(now) ? 0 : s.onLeave() ? 2 : 1));
        for (StaffData.Staff s : sorted) {
            String status = s.status(now);
            if (!teamFilter.equals("All") && !teamFilter.equals(status)) continue;
            teamList.getChildren().add(staffRow(s, status, main.getRole() == Role.ADMIN));
        }
        if (teamList.getChildren().isEmpty()) {
            Label none = new Label("Nobody here right now.");
            none.getStyleClass().add("summary-muted");
            teamList.getChildren().add(none);
        }
    }

    private Node staffRow(StaffData.Staff s, String status, boolean canEdit) {
        Label avatar = new Label(s.initials());
        avatar.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(s.name().hashCode() % 5));
        avatar.setMinSize(38, 38);
        avatar.setMaxSize(38, 38);
        avatar.setAlignment(Pos.CENTER);
        Region dot = new Region();
        dot.getStyleClass().addAll("presence-dot", status.equals("On duty") ? "on" : status.equals("On leave") ? "leave" : "off");
        dot.setMinSize(12, 12);
        dot.setMaxSize(12, 12);
        StackPane face = new StackPane(avatar, dot);
        StackPane.setAlignment(dot, Pos.BOTTOM_RIGHT);
        face.setMaxSize(40, 40);
        Label name = new Label(s.name());
        name.getStyleClass().add("staff-name");
        Label job = new Label(s.job());
        job.getStyleClass().add("staff-job");
        VBox who = new VBox(1, name, job);
        HBox.setHgrow(who, Priority.ALWAYS);
        Label shift = new Label(s.shift().label + " shift  \u00b7  " + s.shift().hours());
        shift.getStyleClass().add("staff-shift");
        shift.setMinWidth(Region.USE_PREF_SIZE);
        Label how = new Label(s.manual() ? "Set by admin" : "By shift");
        how.getStyleClass().addAll("staff-how", s.manual() ? "manual" : "auto");
        VBox when = new VBox(1, shift, how);
        when.setAlignment(Pos.CENTER_RIGHT);
        String tone = status.equals("On duty") ? "on" : status.equals("On leave") ? "leave" : "off";
        Node badge;
        if (canEdit) {
            // Admin: pick the status from a small menu.
            javafx.scene.control.MenuButton menu = new javafx.scene.control.MenuButton(status);
            menu.getStyleClass().addAll("staff-status", "staff-status-menu", tone);
            menu.setId("staff-status-" + s.name().toLowerCase().replace(' ', '-'));
            for (String option : StaffData.STATUSES) {
                javafx.scene.control.MenuItem item = new javafx.scene.control.MenuItem(option);
                item.setOnAction(e -> setStaffStatus(s, option));
                menu.getItems().add(item);
            }
            javafx.scene.control.MenuItem auto = new javafx.scene.control.MenuItem("Automatic (by shift)");
            auto.setOnAction(e -> setStaffStatus(s, null));
            menu.getItems().addAll(new javafx.scene.control.SeparatorMenuItem(), auto);
            menu.setMinWidth(112);
            badge = menu;
        } else {
            Label label = new Label(status);
            label.getStyleClass().addAll("staff-status", tone);
            label.setMinWidth(84);
            label.setAlignment(Pos.CENTER);
            badge = label;
        }
        HBox row = new HBox(14, face, who, when, badge);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("staff-row");
        return row;
    }

    /** Admin changed someone's status (null = back to automatic, by shift). Saved straight away. */
    private void setStaffStatus(StaffData.Staff s, String status) {
        if (status == null) StaffData.OVERRIDES.remove(s.name());
        else StaffData.OVERRIDES.put(s.name(), status);
        DataStore.save();
        refreshTeam();
    }

    private static Label metric(String id) {
        Label label = new Label("0");
        label.setId(id);
        label.getStyleClass().add("metric-value");
        return label;
    }

    private static Label sectionTitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("step-title");
        return l;
    }

    /** Compact tile: icon on the left, number and label on the right. */
    private static HBox tile(String svg, String heading, Label value, String tone) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.setFillRule(FillRule.EVEN_ODD);
        icon.getStyleClass().add("dash-icon");
        icon.setScaleX(0.7);
        icon.setScaleY(0.7);
        StackPane badge = new StackPane(new Group(icon));
        badge.getStyleClass().addAll("dash-badge", tone);
        badge.setMinSize(34, 34);
        badge.setMaxSize(34, 34);
        Label title = new Label(heading);
        title.getStyleClass().add("metric-heading");
        value.setMinWidth(Region.USE_PREF_SIZE);   // show the full amount, never "₱547,000...."
        VBox text = new VBox(0, value, title);
        text.setAlignment(Pos.CENTER_LEFT);
        HBox card = new HBox(12, badge, text);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().addAll("dash-tile", "compact", tone);
        card.setMinWidth(180);                         // same size for most tiles...
        card.setPrefWidth(Region.USE_COMPUTED_SIZE);   // ...but wider when the amount needs it
        ScaleTransition lift = new ScaleTransition(Duration.millis(180), card);
        card.setOnMouseEntered(e -> { lift.stop(); lift.setToX(1.03); lift.setToY(1.03); lift.playFromStart(); });
        card.setOnMouseExited(e -> { lift.stop(); lift.setToX(1); lift.setToY(1); lift.playFromStart(); });
        return card;
    }

    private static Button action(String text, Runnable run) {
        Button b = new Button(text + "  ›");
        b.getStyleClass().add("hero-action");
        b.setOnAction(e -> run.run());
        return b;
    }

    public void refreshData() {
        int hour = LocalTime.now().getHour();
        String part = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        greeting.setText(part + ", " + (main.getRole() == Role.ADMIN ? "Administrator" : "Front desk"));

        LocalDate today = LocalDate.now();
        int waiting = 0, in = 0, out = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equals("Cancelled")) continue;
            if (!r.approved && r.status.equals("Reserved")) waiting++;
            if (r.status.equals("Reserved") && today.toString().equals(r.checkIn)) in++;
            if (r.status.equals("Checked In") && today.toString().equals(r.checkOut)) out++;
        }
        totalRooms.setText(String.valueOf(HotelData.rooms.size()));
        availableRooms.setText(String.valueOf(HotelData.countRooms("Available")));
        reservedRooms.setText(String.valueOf(HotelData.countRooms("Reserved")));
        occupiedRooms.setText(String.valueOf(HotelData.countRooms("Occupied")));
        pending.setText(String.valueOf(waiting));
        arrivals.setText(String.valueOf(in));
        departures.setText(String.valueOf(out));
        // Short amounts on the tiles (₱547k); the exact amount shows on hover.
        double all = HotelData.getRevenue();
        double thisYear = HotelData.yearSummary(today.getYear())[0];
        revenue.setText(Ui.shortMoney(all));
        yearRevenue.setText(Ui.shortMoney(thisYear));
        revenue.setTooltip(new javafx.scene.control.Tooltip(Ui.money(all)));
        yearRevenue.setTooltip(new javafx.scene.control.Tooltip(Ui.money(thisYear)));

        // Mini graphs: last 6 months
        double[][] six = lastSixMonths();
        bookingsSpark.setValues(six[0]);
        revenueSpark.setValues(six[1]);
        bookingsNow.setText(String.valueOf((int) six[0][5]));
        revenueNow.setText(Ui.shortMoney(six[1][5]));
        revenueNow.setTooltip(new javafx.scene.control.Tooltip(Ui.money(six[1][5])));
        setDelta(bookingsDelta, six[0][5], six[0][4], false);
        setDelta(revenueDelta, six[1][5], six[1][4], true);
        fillMonths(sparkMonths);
        fillMonths(sparkMonths2);
        refreshTeam();
    }
}
