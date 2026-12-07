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
    // Admin dashboard: "Needs your attention" counts, today's guests, and the team at a glance.
    private final Label attnBookings = metric("attn-bookings");
    private final Label attnTimeOff = metric("attn-time-off");
    private final Label attnAccounts = metric("attn-accounts");
    private final Label attnFeedback = metric("attn-feedback");
    private final Label inHouse = metric("in-house");
    private final Label freeRooms = metric("free-rooms");
    private final VBox teamGlance = new VBox(10);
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
    private final MonthSummary monthSummary = new MonthSummary();   // bookings, paid and cancelled this month
    private boolean teamExpanded;
    private static final int TEAM_SHOWN = 15;
    private final javafx.scene.control.TextField teamSearch = new javafx.scene.control.TextField();
    // Time-off requests (admin approves)
    private final VBox timeOffList = new VBox(4);
    private Node timeOffCard;
    private final Label timeOffTitle = new Label();
    private final VBox recordList = new VBox(3);
    private final java.util.List<String> decisionLines = new java.util.ArrayList<>();
    private static final int RECORD_SHOWN = 5;
    // Accounts (admin)
    private final VBox accountList = new VBox(2);
    private final VBox activityList = new VBox(3);
    private final Label accountSummary = new Label();
    private String accountTab = "Staff";
    private final javafx.scene.control.TextField accountSearch = new javafx.scene.control.TextField();
    private final java.util.Map<String, javafx.scene.control.ToggleButton> accountTabs = new java.util.HashMap<>();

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
        boolean manager = main.getRole() == Role.MANAGER;

        // ---------- Banner ----------
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/login-bg-1.jpg");
        Region shade = new Region();
        shade.getStyleClass().add("history-hero-shade");
        shade.setMouseTransparent(true);
        Label date = new Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)).toUpperCase()
                + "  \u00b7  " + (admin ? "ADMINISTRATION" : manager ? "MANAGEMENT" : "FRONT DESK"));
        date.getStyleClass().add("lobby-eyebrow");
        greeting.getStyleClass().add("history-hero-title");
        Label sub = new Label(admin
                ? "Today's overview of the hotel: room status, guest movement and revenue."
                : manager
                ? "Today's operations at a glance: guests, rooms, revenue and the team on shift. Targets, roster and handover notes are in Manager hub."
                : "Today's overview of the front desk: arrivals, departures and booking requests awaiting approval.");
        sub.getStyleClass().add("history-hero-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(520);
        VBox text = new VBox(6, date, greeting, sub);

        HBox quick = new HBox(10);
        if (admin) {
            quick.getChildren().addAll(
                    action("Manage rooms", () -> main.showPage("Rooms")),
                    action("View reports", () -> main.showPage("Reports")));
        } else if (manager) {
            quick.getChildren().addAll(
                    action("Open Manager hub", () -> main.showPage("Manager")),
                    action("View reports", () -> main.showPage("Reports")),
                    action("Request time off", this::requestMyTimeOff));
        } else {
            quick.getChildren().addAll(
                    action("Review booking requests", () -> main.showPage("Reservations")),
                    action("Check-in / check-out", () -> main.showPage("Reception")),
                    action("View records", () -> main.showPage("Records")),
                    action("Request time off", this::requestMyTimeOff));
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
        Label roomsTitle = sectionTitle("Room status");
        FlowPane roomTiles = new FlowPane(12, 12,
                tile(I_ROOMS, "Total rooms", totalRooms, "tone-neutral"),
                tile(I_CHECK, "Available", availableRooms, "tone-green"),
                tile(I_CAL, "Reserved", reservedRooms, "tone-amber"),
                tile(I_DOOR, "Occupied", occupiedRooms, "tone-blue"));
        Label todayTitle = sectionTitle(admin ? "Today" : manager ? "Today in the hotel" : "Today at the front desk");
        FlowPane todayTiles = new FlowPane(12, 12,
                tile(I_BELL, "Pending approvals", pending, "tone-amber"),
                tile(I_IN, "Arrivals today", arrivals, "tone-green"),
                tile(I_OUT, "Departures today", departures, "tone-blue"));
        if (admin || manager) {
            todayTiles.getChildren().addAll(
                    tile(I_MONEY, "Revenue in " + LocalDate.now().getYear(), yearRevenue, "tone-accent"),
                    tile(I_MONEY, "All recorded", revenue, "tone-neutral"));
        }

        // ---------- Mini graphs ----------
        Label trendTitle = sectionTitle("Trends  \u00b7  last 6 months");
        HBox trends = new HBox(16, sparkCard("Bookings", bookingsNow, bookingsDelta, bookingsSpark, sparkMonths),
                sparkCard(admin || manager ? "Booking revenue" : "Booking value", revenueNow, revenueDelta, revenueSpark, sparkMonths2));
        for (Node n : trends.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);

        // ---------- Team ----------
        Label teamTitle = sectionTitle(admin || manager ? "Team" : "Team on shift");
        Node team = teamCard();
        Label requestsTitle = timeOffTitle;
        requestsTitle.setText("Time-off requests");
        requestsTitle.getStyleClass().add("step-title");
        Label requestsSub = new Label("Approve or decline staff absences. The substitute covers the shift.");
        requestsSub.getStyleClass().add("summary-muted");
        timeOffList.setId("time-off-list");
        Label recordTitle = new Label("Decision record");
        recordTitle.getStyleClass().add("summary-section");
        Label recordSub = new Label("The 5 latest changes. Use Search or History to see them all. It can't be edited or deleted.");
        recordSub.getStyleClass().add("summary-muted");
        recordList.setId("decision-record");
        VBox recordBox = new VBox(6, new VBox(1, recordTitle, recordSub), recordList);
        recordBox.getStyleClass().add("record-box");
        VBox offCard = new VBox(10, new VBox(2, requestsTitle, requestsSub), timeOffList, recordBox);
        offCard.getStyleClass().add("apple-card");
        timeOffCard = offCard;
        boolean showRequests = leads();
        offCard.setVisible(showRequests);
        offCard.setManaged(showRequests);

        if (admin) {
            // Admin: each thing once, in order of "what needs me" -> today -> rooms -> money -> trends -> people.
            // (The full team list is on the Team page, the activity record on Accounts, revenue details in Reports.)
            offCard.setPrefWidth(560);
            HBox people = new HBox(16, offCard, teamGlanceCard());
            HBox.setHgrow(offCard, Priority.ALWAYS);
            getChildren().addAll(adminHero(date, sub),
                    sectionTitle("Needs your attention"), attentionRow(offCard),
                    sectionTitle("Today"), adminTodayStrip(),
                    sectionTitle("Room status"), roomBarCard(),
                    sectionTitle("This month"), monthSummary,
                    trendTitle, trends,
                    sectionTitle("Team"), people);
        } else {
            // Front desk: today's work first, then rooms, then the month and trends, then the team.
            getChildren().addAll(hero, todayTitle, todayTiles, roomsTitle, roomTiles,
                    sectionTitle("This month"), monthSummary, trendTitle, trends, teamTitle, offCard, team);
        }
        if (main.getRole() == Role.ADMIN) {
            accountsCard();   // accounts and the activity record have their own page (Accounts tab);
            activityCard();   // built here only for their helpers, not shown twice
        }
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
        // Search: name, job or shift
        teamSearch.setPromptText("Search name, job or shift\u2026");
        teamSearch.setId("team-search-box");
        teamSearch.getStyleClass().add("account-search");
        HBox.setHgrow(teamSearch, Priority.ALWAYS);
        teamSearch.setOnAction(e -> refreshTeam());
        teamSearch.textProperty().addListener((o, a, b) -> refreshTeam());
        Button searchBtn = new Button("Search");
        searchBtn.getStyleClass().add("history-search-btn");
        searchBtn.setId("team-search-button");
        searchBtn.setMinWidth(Region.USE_PREF_SIZE);
        searchBtn.setOnAction(e -> refreshTeam());
        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("pill-outline");
        clearBtn.setMinWidth(Region.USE_PREF_SIZE);
        clearBtn.setOnAction(e -> teamSearch.clear());
        HBox searchRow = new HBox(8, teamSearch, searchBtn, clearBtn);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        teamList.setId("team-list");
        VBox card = new VBox(14, top, searchRow, teamList);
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
        String q = teamSearch.getText() == null ? "" : teamSearch.getText().trim().toLowerCase(Locale.ROOT);
        java.util.List<StaffData.Staff> matches = new java.util.ArrayList<>();
        for (StaffData.Staff s : sorted) {
            String status = s.status(now);
            if (!teamFilter.equals("All") && !teamFilter.equals(status)) continue;
            if (!q.isEmpty() && !(s.name() + " " + s.job() + " " + s.shift().label + " shift").toLowerCase(Locale.ROOT).contains(q)) continue;
            matches.add(s);
        }
        // More than 15: show 15 and a "See more" button.
        int limit = teamExpanded ? matches.size() : Math.min(TEAM_SHOWN, matches.size());
        for (int i = 0; i < limit; i++) {
            StaffData.Staff s = matches.get(i);
            teamList.getChildren().add(staffRow(s, s.status(now), leads()));
        }
        if (matches.size() > TEAM_SHOWN) {
            Button more = new Button(teamExpanded ? "See less" : "See more (" + (matches.size() - TEAM_SHOWN) + " more)");
            more.getStyleClass().add("record-history");
            more.setId("team-see-more");
            more.setOnAction(e -> { teamExpanded = !teamExpanded; refreshTeam(); });
            HBox bar = new HBox(more);
            bar.setAlignment(Pos.CENTER);
            bar.setPadding(new Insets(6, 0, 0, 0));
            teamList.getChildren().add(bar);
        }
        main.refreshIfBuilt("Team");   // the Team page shows the same people
        if (teamList.getChildren().isEmpty()) {
            Label none = new Label(q.isEmpty() ? "Nobody here right now." : "Nobody matches \u201c" + teamSearch.getText().trim() + "\u201d.");
            none.getStyleClass().add("summary-muted");
            teamList.getChildren().add(none);
        }
    }

    /** Where pop-ups attach: this page, or the page on screen (when the Team page uses these rows). */
    private Node owner() {
        return getScene() != null ? this : main.screenRoot();
    }

    /** A staff row with the admin's controls (status menu, Set day off) for other pages, e.g. Team. */
    Node staffRowFor(StaffData.Staff s) {
        return staffRow(s, s.status(LocalTime.now()), leads());
    }

    /** Receptionists and managers ask for time off too (the same form staff use). */
    private void requestMyTimeOff() {
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        if (me == null) {
            Ui.message(owner(), "Your account isn't on the team list, so you can't request time off.");
            return;
        }
        if (EmployeeHome.requestTimeOff(owner(), me)) refreshData();
    }

    /** Admin and manager can change staff statuses, set days off and answer time-off requests. */
    private boolean leads() {
        return main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER;
    }

    private Node staffRow(StaffData.Staff s, String status, boolean canEdit) {
        // A manager can't change the administrator: no status menu, no day off, no remove.
        boolean lockedForManager = canEdit && main.getRole() == Role.MANAGER && MessageStore.isAdmin(s.name());
        if (lockedForManager) canEdit = false;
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
        // Approved time off in the next 14 days
        LocalDate today = LocalDate.now();
        StaffData.Absence soon = null;
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (!a.staff.equals(s.name()) || !a.status.equals("Approved")) continue;
            LocalDate d = LocalDate.parse(a.date);
            if (!d.isBefore(today) && d.isBefore(today.plusDays(14)) && (soon == null || a.date.compareTo(soon.date) < 0)) soon = a;
        }
        if (soon != null) {
            LocalDate d = LocalDate.parse(soon.date);
            Label off = new Label(d.equals(today) ? "Off today" : "Off " + d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)));
            off.getStyleClass().add("off-tag");
            job.setGraphic(off);
            job.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            job.setGraphicTextGap(8);
        }
        VBox who = new VBox(1, name, job);
        HBox.setHgrow(who, Priority.ALWAYS);
        Label shift = new Label(s.shift().label + " shift  \u00b7  " + s.shift().hours());
        shift.getStyleClass().add("staff-shift");
        shift.setMinWidth(Region.USE_PREF_SIZE);
        Label how = new Label(s.manual() ? "Set manually" : "By shift");
        how.getStyleClass().addAll("staff-how", s.manual() ? "manual" : "auto");
        VBox when = new VBox(1, shift, how);
        when.setAlignment(Pos.CENTER_RIGHT);
        String tone = status.equals("On duty") ? "on" : status.equals("On leave") ? "leave" : "off";
        Node badge;
        if (canEdit) {
            // Admin: the pill is a small menu with the other statuses, like the time-off tags.
            javafx.scene.control.MenuButton menu = new javafx.scene.control.MenuButton(status);
            menu.getStyleClass().addAll("staff-status", "staff-status-menu", tone);
            menu.setId("staff-status-" + s.name().toLowerCase().replace(' ', '-'));
            menu.setTooltip(new javafx.scene.control.Tooltip("Click to change"));
            for (String option : StaffData.STATUSES) {
                if (option.equals(status)) continue;
                javafx.scene.control.MenuItem item = new javafx.scene.control.MenuItem(option);
                item.setOnAction(e -> setStaffStatus(s, option));
                menu.getItems().add(item);
            }
            if (s.manual()) {
                javafx.scene.control.MenuItem back = new javafx.scene.control.MenuItem("Back to shift");
                back.setOnAction(e -> setStaffStatus(s, null));
                menu.getItems().add(back);
            }
            if (!s.name().equalsIgnoreCase(adminName()) && main.getRole() == Role.ADMIN) {   // removing people: admin only
                javafx.scene.control.MenuItem remove = new javafx.scene.control.MenuItem("Remove");
                remove.getStyleClass().add("danger-item");
                remove.setOnAction(e -> removePerson(s.name()));
                menu.getItems().addAll(new javafx.scene.control.SeparatorMenuItem(), remove);
            }
            menu.setMinWidth(Region.USE_PREF_SIZE);
            badge = menu;
        } else {
            Label label = new Label(status);
            label.getStyleClass().addAll("staff-status", tone);
            label.setMinWidth(84);
            label.setAlignment(Pos.CENTER);
            if (lockedForManager) {
                label.setTooltip(new javafx.scene.control.Tooltip("Only the administrator can change the administrator's status or days off."));
                Label lock = new Label("Admin");
                lock.getStyleClass().add("staff-locked");
                lock.setMinWidth(Region.USE_PREF_SIZE);
                lock.setTooltip(new javafx.scene.control.Tooltip("Managers can't change or remove the administrator."));
                HBox both = new HBox(8, label, lock);
                both.setAlignment(Pos.CENTER_RIGHT);
                both.setMinWidth(Region.USE_PREF_SIZE);
                badge = both;
            } else {
                badge = label;
            }
        }
        HBox row = new HBox(14, face, who, when, badge);
        if (canEdit) {
            Button dayOff = new Button("Set day off");
            dayOff.getStyleClass().add("staff-dayoff");
            dayOff.setId("staff-dayoff-" + s.name().toLowerCase().replace(' ', '-'));
            dayOff.setMinWidth(Region.USE_PREF_SIZE);
            dayOff.setOnAction(e -> setDayOff(s));
            row.getChildren().add(dayOff);
        }
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("staff-row");
        return row;
    }

    /** Pending absences first, then the latest decided ones. */
    private void refreshTimeOff() {
        if (timeOffCard == null) return;
        timeOffList.getChildren().clear();
        java.util.List<StaffData.Absence> list = new java.util.ArrayList<>(StaffData.ABSENCES);
        list.sort((a, b) -> {
            boolean pa = a.status.equals("Pending"), pb = b.status.equals("Pending");
            if (pa != pb) return pa ? -1 : 1;
            return b.date.compareTo(a.date);
        });
        int shown = 0, pendingCount = 0;
        for (StaffData.Absence a : list) {
            boolean pending = a.status.equals("Pending");
            if (pending) pendingCount++;
            if (!pending && shown >= 6) continue;   // all pending ones, plus the 6 latest decided
            if (!pending) shown++;
            timeOffList.getChildren().add(timeOffRow(a));
        }
        timeOffTitle.setText(pendingCount > 0 ? "Time-off requests (" + pendingCount + " waiting)" : "Time-off requests");

        // Decision record: every line from every request, newest first (read-only)
        recordList.getChildren().clear();
        java.util.List<String[]> all = new java.util.ArrayList<>();
        for (StaffData.Absence a : StaffData.ABSENCES) {
            java.util.List<String> lines = a.record();
            for (int i = 0; i < lines.size(); i++) all.add(new String[]{a.staff, a.date, lines.get(i), String.valueOf(i)});
        }
        // Newest first, by the date and time at the start of each line.
        DateTimeFormatter stamp = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
        all.sort((x, y) -> recordTime(y[2], stamp).compareTo(recordTime(x[2], stamp)));
        decisionLines.clear();
        for (String[] e : all) {
            String day;
            try {
                day = LocalDate.parse(e[1]).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH));
            } catch (Exception ex) {
                day = e[1];
            }
            decisionLines.add(e[2] + "  \u00b7  " + e[0] + "'s day off on " + day);
        }
        showLatest(recordList, decisionLines, "Decision record", "decision-history");
        if (all.isEmpty()) {
            Label none = new Label("No changes recorded yet.");
            none.getStyleClass().add("summary-muted");
            recordList.getChildren().add(none);
        }
        if (list.isEmpty()) {
            Label none = new Label("No time-off requests.");
            none.getStyleClass().add("summary-muted");
            timeOffList.getChildren().add(none);
        }
    }

    private Node timeOffRow(StaffData.Absence a) {
        StaffData.Staff s = StaffData.find(a.staff);
        Label name = new Label(a.staff + (s == null ? "" : "  \u00b7  " + s.job()));
        name.getStyleClass().add("staff-name");
        String date;
        try {
            date = LocalDate.parse(a.date).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH));
        } catch (Exception ex) {
            date = a.date;
        }
        Label what = new Label(date + "  \u00b7  " + a.reason + "  \u00b7  "
                + (a.substitute.isBlank() ? "no substitute yet" : "substitute: " + a.substitute));
        what.getStyleClass().add("staff-job");
        VBox text = new VBox(1, name, what);
        java.util.List<String> record = a.record();
        if (!record.isEmpty()) {
            // Read-only history of this request; click to show or hide it.
            VBox lines = new VBox(2);
            for (String line : record) {
                Label l = new Label(line);
                l.getStyleClass().add("record-line");
                lines.getChildren().add(l);
            }
            Label note = new Label("This record can't be edited or deleted.");
            note.getStyleClass().add("record-note");
            lines.getChildren().add(note);
            lines.setVisible(false);
            lines.setManaged(false);
            javafx.scene.control.Hyperlink toggle = new javafx.scene.control.Hyperlink("Record (" + record.size() + ") \u25be");
            toggle.getStyleClass().add("record-link");
            toggle.setOnAction(e -> {
                boolean show = !lines.isVisible();
                lines.setVisible(show);
                lines.setManaged(show);
                toggle.setText("Record (" + record.size() + ") " + (show ? "\u25b4" : "\u25be"));
            });
            text.getChildren().addAll(toggle, lines);
        }
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(10, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("staff-row");
        if (a.status.equals("Pending")) {
            Button approve = new Button("Approve");
            approve.getStyleClass().add("pill-primary-small");
            approve.setOnAction(e -> decide(a, "Approved"));
            Button decline = new Button("Decline");
            decline.getStyleClass().add("pill-outline");
            decline.setOnAction(e -> decide(a, "Declined"));
            row.getChildren().addAll(decline, approve);
        } else {
            // Already decided: the tag is a small menu so the admin can change it.
            javafx.scene.control.MenuButton status = new javafx.scene.control.MenuButton(a.status);
            status.getStyleClass().addAll("status-badge", "status-menu",
                    a.status.equals("Approved") ? "status-green" : "status-red");
            status.setId("time-off-status-" + a.staff.toLowerCase().replace(' ', '-') + "-" + a.date);
            status.setTooltip(new javafx.scene.control.Tooltip("Click to change this decision"));
            for (String option : new String[]{"Approved", "Declined", "Pending"}) {
                if (option.equals(a.status)) continue;
                javafx.scene.control.MenuItem item = new javafx.scene.control.MenuItem(
                        option.equals("Approved") ? "Approve" : option.equals("Declined") ? "Decline" : "Back to pending");
                item.setOnAction(e -> {
                    if (option.equals("Pending")) {
                        StaffData.Staff admin = StaffData.forAccount(main.getSignedInUser());
                        a.changeStatus("Pending", admin != null ? admin.name() : "Administrator");
                        DataStore.save();
                        refreshTimeOff();
                        refreshTeam();
                    } else {
                        decide(a, option);
                    }
                });
                status.getItems().add(item);
            }
            status.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            row.getChildren().add(status);
        }
        return row;
    }

    private static java.time.LocalDateTime recordTime(String line, DateTimeFormatter stamp) {
        try {
            return java.time.LocalDateTime.parse(line.split("  \u00b7  ")[0], stamp);
        } catch (Exception ex) {
            return java.time.LocalDateTime.MIN;
        }
    }

    /** Approve / decline; the employee gets a message about it. */
    private void decide(StaffData.Absence a, String status) {
        StaffData.Staff admin = StaffData.forAccount(main.getSignedInUser());
        String from = admin != null ? admin.name() : "Andrea Villanueva";
        a.changeStatus(status, from);   // also adds a line to the permanent record
        String day;
        try {
            day = LocalDate.parse(a.date).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH));
        } catch (Exception ex) {
            day = a.date;
        }
        MessageStore.add(MessageStore.dm(from, a.staff), from, status.equals("Approved")
                ? "Your time off on " + day + " is approved." + (a.substitute.isBlank() ? "" : " " + a.substitute + " will cover your shift.")
                : "Sorry, your time off on " + day + " was declined. Please talk to me if you need to.", java.time.LocalDateTime.now());
        DataStore.save();
        refreshTimeOff();
        refreshTeam();
        main.refreshMessageBadge();
        Ui.message(owner(), status.equals("Approved")
                ? "Approved: " + a.staff + " is off on " + day + ". It now shows on their schedule, and they got a message."
                : "Declined: " + a.staff + "'s request for " + day + ". They got a message.");
    }

    // =================================================================
    // Accounts (admin): create and remove logins; everything goes in the activity record
    // =================================================================

    private Node accountsCard() {
        accountSummary.getStyleClass().add("summary-muted");
        Button add = new Button("New account");
        add.getStyleClass().add("pill-primary-small");
        add.setId("account-new");
        add.setMinWidth(Region.USE_PREF_SIZE);
        add.setOnAction(e -> createAccount());
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox tabs = new HBox(6);
        javafx.scene.control.ToggleGroup tg = new javafx.scene.control.ToggleGroup();
        for (String t : new String[]{"Staff", "Customers", "Removed"}) {
            javafx.scene.control.ToggleButton chip = new javafx.scene.control.ToggleButton(t);
            chip.getStyleClass().add("filter-chip");
            chip.setToggleGroup(tg);
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setId("accounts-tab-" + t.toLowerCase());
            chip.setSelected(t.equals(accountTab));
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                accountTab = t;
                refreshAccounts();
            });
            accountTabs.put(t, chip);
            tabs.getChildren().add(chip);
        }
        HBox top = new HBox(12, accountSummary, g, tabs, add);
        top.setAlignment(Pos.CENTER_LEFT);
        // Search (name, username, job, or anything in the kept info)
        accountSearch.setPromptText("Search name, username or job\u2026");
        accountSearch.setId("account-search");
        accountSearch.getStyleClass().add("account-search");
        HBox.setHgrow(accountSearch, Priority.ALWAYS);
        accountSearch.setOnAction(e -> refreshAccounts());
        accountSearch.textProperty().addListener((o, a, b) -> refreshAccounts());
        Button searchBtn = new Button("Search");
        searchBtn.getStyleClass().add("history-search-btn");
        searchBtn.setId("account-search-button");
        searchBtn.setMinWidth(Region.USE_PREF_SIZE);
        searchBtn.setOnAction(e -> refreshAccounts());
        Button clear = new Button("Clear");
        clear.getStyleClass().add("pill-outline");
        clear.setMinWidth(Region.USE_PREF_SIZE);
        clear.setOnAction(e -> accountSearch.clear());
        HBox searchRow = new HBox(8, accountSearch, searchBtn, clear);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        accountList.setId("account-list");
        VBox card = new VBox(14, top, searchRow, accountList);
        card.getStyleClass().add("apple-card");
        return card;
    }

    /** Its own card under Accounts: the permanent activity record. */
    private Node activityCard() {
        Label title = new Label("Everything the admin changed");
        title.getStyleClass().add("step-title");
        Label sub = new Label("Status changes, days off, and accounts created, removed or restored. The 5 latest are shown; "
                + "use Search or History to see them all. It can't be edited or deleted.");
        sub.getStyleClass().add("summary-muted");
        sub.setWrapText(true);
        activityList.setId("activity-record");
        VBox card = new VBox(14, new VBox(2, title, sub), activityList);
        card.getStyleClass().addAll("apple-card", "activity-card");
        return card;
    }

    private void refreshAccounts() {
        if (main.getRole() != Role.ADMIN) return;
        main.refreshIfBuilt("Accounts");   // the Accounts page shows the same data
        accountList.getChildren().clear();
        String q = accountSearch.getText() == null ? "" : accountSearch.getText().trim().toLowerCase();
        // Staff logins: built-in demo ones (unless removed) and the ones the admin added
        java.util.List<Node> staffRows = new java.util.ArrayList<>();
        int staffCount = 0, customerCount = 0;
        String[][] demoStaff = {{"admin", "Administrator"}, {"manager", "Manager"}, {"receptionist", "Receptionist"}, {"staff", "Staff"}};
        for (String[] d : demoStaff) {
            if (StaffData.loginRemoved(d[0])) continue;
            String who = StaffData.ACCOUNTS.get(d[0]);
            StaffData.Staff st = StaffData.find(who);
            if (st == null) continue;
            staffCount++;
            if (matches(q, who, d[0], d[1], st.job())) staffRows.add(accountRow(who, d[0], d[1], true));
        }
        for (StaffData.Account a : StaffData.CREATED.values()) {
            if (a.role == Role.CUSTOMER) continue;
            staffCount++;
            if (matches(q, a.name, a.username, roleName(a.role), a.job)) staffRows.add(accountRow(a.name, a.username, roleName(a.role), false));
        }
        // Customer logins
        java.util.List<Node> customerRows = new java.util.ArrayList<>();
        if (!StaffData.loginRemoved("customer")) {
            customerCount++;
            if (matches(q, "Demo customer", "customer")) customerRows.add(accountRow("Demo customer", "customer", "Customer", true));
        }
        for (String u : new java.util.TreeSet<>(LoginPanel.customerAccounts().keySet())) {
            customerCount++;
            if (matches(q, u)) customerRows.add(accountRow(u, u, "Customer", false));
        }
        // Removed (newest first)
        java.util.List<Node> removedRows = new java.util.ArrayList<>();
        for (int i = StaffData.REMOVED.size() - 1; i >= 0; i--) {
            StaffData.Removed r = StaffData.REMOVED.get(i);
            if (matches(q, String.join(" ", keptLines(r)), r.name, r.kind, String.join(" ", r.usernames()))) removedRows.add(removedRow(r));
        }
        accountTabs.get("Staff").setText("Staff (" + staffCount + ")");
        accountTabs.get("Customers").setText("Customers (" + customerCount + ")");
        accountTabs.get("Removed").setText("Removed (" + StaffData.REMOVED.size() + ")");
        java.util.List<Node> shown = switch (accountTab) {
            case "Customers" -> customerRows;
            case "Removed" -> removedRows;
            default -> staffRows;
        };
        accountList.getChildren().addAll(shown);
        if (shown.isEmpty()) {
            Label none = new Label(!q.isEmpty() ? "Nothing matches \"" + accountSearch.getText().trim() + "\"."
                    : accountTab.equals("Removed") ? "Nobody has been removed."
                    : "No accounts here yet.");
            none.getStyleClass().add("summary-muted");
            accountList.getChildren().add(none);
        }
        accountSummary.setText(switch (accountTab) {
            case "Removed" -> "Removed: data kept, can be restored or deleted.";
            default -> (staffCount + customerCount) + " accounts that can sign in";
        });

        java.util.List<String> lines = new java.util.ArrayList<>(StaffData.activity());
        java.util.Collections.reverse(lines);   // newest first
        showLatest(activityList, lines, "Activity record", "activity-history");
        if (lines.isEmpty()) {
            activityList.getChildren().clear();
            Label none = new Label("Nothing recorded yet.");
            none.getStyleClass().add("summary-muted");
            activityList.getChildren().add(none);
        }
    }

    // ---------- Records (Decision record, Activity record) ----------

    /** One record line split up: date, time, who, what. */
    private record LogLine(String date, String time, String by, String what) {
        static LogLine of(String line) {
            String[] parts = line.split("  ·  ", 3);
            String stamp = parts[0];
            int comma = stamp.indexOf(',');
            String date = comma > 0 ? stamp.substring(0, comma) : stamp;
            String time = comma > 0 ? stamp.substring(comma + 1).trim() : "";
            return new LogLine(date, time, parts.length > 1 ? parts[1] : "", parts.length > 2 ? parts[2] : (parts.length > 1 ? "" : line));
        }

        /** Kind of change, for the colour and the filter chips. */
        String kind() {
            String w = what.toLowerCase();
            if (w.startsWith("deleted")) return "Deleted";
            if (w.startsWith("removed the status")) return "Status";
            if (w.startsWith("removed")) return "Removed";
            if (w.startsWith("created") || w.startsWith("restored") || w.startsWith("blocked") || w.startsWith("unblocked")
                    || w.startsWith("set a new password")) return "Accounts";
            if (w.startsWith("cancelled")) return "Removed";
            if (w.contains("day off") || w.startsWith("requested") || w.contains("pending") || w.contains("approved") || w.contains("declined")) return "Time off";
            if (w.contains("→")) return "Status";
            return "Other";
        }
    }

    private static final String[] LOG_KINDS = {"All", "Status", "Time off", "Accounts", "Removed", "Deleted"};

    /** A record row: coloured dot, what happened (bold), and when / who under it, with a kind tag. */
    private Node logRow(String line, boolean showDate) {
        LogLine l = LogLine.of(line);
        String kind = l.kind();
        String tone = "log-" + kind.toLowerCase().replace(' ', '-');
        javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(5);
        dot.getStyleClass().addAll("log-dot", tone);
        StackPane dotBox = new StackPane(dot);
        dotBox.setMinWidth(16);
        dotBox.setAlignment(Pos.TOP_CENTER);
        dotBox.setPadding(new Insets(5, 0, 0, 0));
        Label what = new Label(l.what().isBlank() ? line : l.what());
        what.getStyleClass().add("log-what");
        what.setWrapText(true);
        Label meta = new Label((showDate ? l.date() + "  ·  " : "") + l.time() + (l.by().isBlank() ? "" : "  ·  " + l.by()));
        meta.getStyleClass().add("log-meta");
        VBox text = new VBox(2, what, meta);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label tag = new Label(kind);
        tag.getStyleClass().addAll("log-tag", tone);
        tag.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(12, dotBox, text, tag);
        row.setAlignment(Pos.TOP_LEFT);
        row.getStyleClass().add("log-row");
        // Everyone named in the line gets a "View info" link (staff, customers, removed or deleted people).
        HBox links = new HBox(10);
        for (String person : peopleIn(l.what())) {
            javafx.scene.control.Hyperlink info = new javafx.scene.control.Hyperlink("View info: " + person);
            info.getStyleClass().add("record-link");
            info.setOnAction(e -> viewPerson(person));
            links.getChildren().add(info);
        }
        if (!links.getChildren().isEmpty()) text.getChildren().add(links);
        return row;
    }

    /** Names (or customer usernames) mentioned in a record line, at most 2. */
    private static java.util.List<String> peopleIn(String what) {
        java.util.LinkedHashSet<String> found = new java.util.LinkedHashSet<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (StaffData.Staff t : StaffData.TEAM) names.add(t.name());
        for (StaffData.Removed r : StaffData.REMOVED) names.add(r.name);
        for (StaffData.Deleted d : StaffData.DELETED) names.add(d.name);
        for (StaffData.Account a : StaffData.CREATED.values()) names.add(a.name);
        names.sort((x, y) -> y.length() - x.length());   // longest first, so "Lea Tan" beats "Lea"
        for (String n : names) {
            if (found.size() >= 2) break;
            if (!n.isBlank() && what.contains(n) && found.stream().noneMatch(f -> f.contains(n))) found.add(n);
        }
        if (found.size() < 2) {
            for (String u : LoginPanel.customerAccounts().keySet()) {
                if (what.contains("@" + u + " ") || what.endsWith("@" + u) || what.contains("@" + u + ")")) found.add(u);
            }
        }
        return new java.util.ArrayList<>(found);
    }

    /** Show what the system knows about a person, wherever they are now. */
    private void viewPerson(String name) {
        for (StaffData.Deleted d : StaffData.DELETED) {
            if (d.name.equals(name)) {
                java.util.List<String> lines = new java.util.ArrayList<>();
                lines.add("Deleted: " + d.deletedAt + " by " + d.deletedBy);
                lines.addAll(d.info);
                showInfo(d.name, "Deleted for good. This info can't be restored, edited or deleted.", lines, null);
                return;
            }
        }
        for (StaffData.Removed r : StaffData.REMOVED) {
            if (r.name.equals(name)) {
                showRemovedData(r);
                return;
            }
        }
        StaffData.Staff s = StaffData.find(name);
        if (s != null) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            LocalTime now = LocalTime.now();
            lines.add("Job: " + s.job());
            lines.add("Shift: " + s.shift().label + "  \u00b7  " + s.shift().hours());
            lines.add("Rest day: " + StaffData.restDay(s).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH));
            lines.add("Status now: " + s.status(now) + (s.manual() ? " (set by admin)" : " (by shift)"));
            lines.add("Daily rate: " + Ui.money(StaffData.dailyRate(s.job())));
            java.util.List<String> logins = new java.util.ArrayList<>();
            for (java.util.Map.Entry<String, String> e : StaffData.ACCOUNTS.entrySet()) {
                if (e.getValue().equals(s.name()) && !StaffData.loginRemoved(e.getKey())) logins.add("@" + e.getKey() + " (demo)");
            }
            for (StaffData.Account a : StaffData.CREATED.values()) {
                if (a.name.equals(s.name())) logins.add("@" + a.username + " (" + roleName(a.role) + ", added " + a.createdAt + " by " + a.createdBy + ")");
            }
            lines.add("Logins: " + (logins.isEmpty() ? "none" : String.join(", ", logins)));
            String group = MessageStore.groupOf(s);
            if (group != null) lines.add("Group chat: " + MessageStore.GROUPS.getOrDefault(group, group));
            java.util.List<StaffData.Absence> offs = StaffData.absencesFor(s.name());
            lines.add("Time off (" + offs.size() + "):");
            for (StaffData.Absence a : offs) {
                lines.add("   " + a.date + "  \u00b7  " + a.reason + "  \u00b7  " + a.status
                        + (a.substitute.isBlank() ? "" : "  \u00b7  covered by " + a.substitute));
            }
            int covers = 0;
            for (StaffData.Absence a : StaffData.ABSENCES) if (a.substitute.equalsIgnoreCase(s.name())) covers++;
            lines.add("Covering for others: " + covers + " shift" + (covers == 1 ? "" : "s"));
            showInfo(s.name(), "Current team member. To change anything, use the Team list.", lines, null);
            return;
        }
        if (LoginPanel.customerAccounts().containsKey(name)) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            lines.add("Login: @" + name + " (customer)");
            int count = 0;
            java.util.List<String> rows = new java.util.ArrayList<>();
            for (HotelData.Reservation r : HotelData.reservations) {
                if (!name.equalsIgnoreCase(r.account)) continue;
                count++;
                rows.add("   #" + r.id + "  \u00b7  Room " + r.roomNumber + "  \u00b7  " + r.checkIn + " to " + r.checkOut + "  \u00b7  " + r.status);
            }
            lines.add("Bookings (" + count + "):");
            lines.addAll(rows);
            showInfo(name, "Customer account.", lines, null);
            return;
        }
        Ui.message(owner(), "No info found for " + name + ".");
    }

    /** The newest 5 lines of a record, with Search and History buttons. */
    private void showLatest(VBox box, java.util.List<String> newestFirst, String title, String id) {
        box.getChildren().clear();
        VBox rows = new VBox(0);
        rows.getStyleClass().add("log-list");
        for (int i = 0; i < Math.min(RECORD_SHOWN, newestFirst.size()); i++) rows.getChildren().add(logRow(newestFirst.get(i), true));
        if (!newestFirst.isEmpty()) box.getChildren().add(rows);
        if (!newestFirst.isEmpty()) {
            java.util.List<String> copy = java.util.List.copyOf(newestFirst);
            Button search = new Button("⌕  Search");
            search.getStyleClass().add("record-history");
            search.setId(id + "-search");
            search.setMinWidth(Region.USE_PREF_SIZE);
            search.setOnAction(e -> showHistory(title, copy, true));
            Button history = new Button("History (" + copy.size() + ")");
            history.getStyleClass().add("record-history");
            history.setId(id);
            history.setMinWidth(Region.USE_PREF_SIZE);
            history.setOnAction(e -> showHistory(title, copy, false));
            Label more = new Label(copy.size() > RECORD_SHOWN ? "Showing the latest " + RECORD_SHOWN + " of " + copy.size() : "");
            more.getStyleClass().add("summary-muted");
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            HBox bar = new HBox(8, more, gap, search, history);
            bar.setAlignment(Pos.CENTER_LEFT);
            bar.setPadding(new Insets(6, 0, 0, 0));
            box.getChildren().add(bar);
        }
    }

    /** The whole record in a window: search box, kind filters, grouped by day (read-only). */
    private void showHistory(String title, java.util.List<String> newestFirst, boolean focusSearch) {
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle(title);
        Ui.prepareDialog(dialog, owner());
        Label head = new Label(title);
        head.getStyleClass().add("sheet-title");
        Label sub = new Label(newestFirst.size() + " entries, newest first  ·  can't be edited or deleted");
        sub.getStyleClass().add("sheet-sub");

        javafx.scene.control.TextField find = new javafx.scene.control.TextField();
        find.setPromptText("Search name, action or date…");
        find.setId("history-search");
        find.getStyleClass().add("account-search");
        HBox.setHgrow(find, Priority.ALWAYS);
        Button go = new Button("Search");
        go.getStyleClass().add("history-search-btn");
        go.setId("history-search-button");
        go.setMinWidth(Region.USE_PREF_SIZE);
        Button clear = new Button("Clear");
        clear.getStyleClass().add("pill-outline");
        clear.setMinWidth(Region.USE_PREF_SIZE);
        HBox searchRow = new HBox(8, find, go, clear);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        String[] kind = {"All"};
        HBox chips = new HBox(6);
        javafx.scene.control.ToggleGroup group = new javafx.scene.control.ToggleGroup();
        Label count = new Label();
        count.getStyleClass().add("summary-muted");
        VBox list = new VBox(0);
        list.getStyleClass().add("log-list");
        Runnable fill = () -> {
            String q = find.getText() == null ? "" : find.getText().trim().toLowerCase();
            list.getChildren().clear();
            String lastDay = null;
            int n = 0;
            for (String line : newestFirst) {
                LogLine l = LogLine.of(line);
                if (!kind[0].equals("All") && !l.kind().equals(kind[0])) continue;
                if (!q.isEmpty() && !line.toLowerCase().contains(q)) continue;
                if (!l.date().equals(lastDay)) {
                    Label d = new Label(dayHeading(l.date()));
                    d.getStyleClass().add("log-day");
                    list.getChildren().add(d);
                    lastDay = l.date();
                }
                list.getChildren().add(logRow(line, false));
                n++;
            }
            count.setText(n == newestFirst.size() ? n + " entries" : n + " of " + newestFirst.size() + " entries");
            if (n == 0) {
                Label none = new Label(q.isEmpty() ? "Nothing here." : "Nothing matches \"" + find.getText().trim() + "\".");
                none.getStyleClass().add("summary-muted");
                none.setPadding(new Insets(12, 0, 0, 4));
                list.getChildren().add(none);
            }
        };
        for (String k : LOG_KINDS) {
            javafx.scene.control.ToggleButton chip = new javafx.scene.control.ToggleButton(k);
            chip.getStyleClass().add("filter-chip");
            chip.setToggleGroup(group);
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setSelected(k.equals("All"));
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                kind[0] = k;
                fill.run();
            });
            chips.getChildren().add(chip);
        }
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox chipRow = new HBox(8, chips, gap, count);
        chipRow.setAlignment(Pos.CENTER_LEFT);
        go.setOnAction(e -> fill.run());
        find.setOnAction(e -> fill.run());
        find.textProperty().addListener((o, a, b) -> fill.run());
        clear.setOnAction(e -> find.clear());
        fill.run();

        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(380);
        scroll.getStyleClass().add("history-scroll");
        VBox content = new VBox(12, new VBox(2, head, sub), searchRow, chipRow, scroll);
        content.setPrefWidth(680);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(
                new javafx.scene.control.ButtonType("Close", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));
        if (focusSearch) javafx.application.Platform.runLater(find::requestFocus);
        dialog.showAndWait();
    }

    /** "Today", "Yesterday" or the date. */
    private static String dayHeading(String date) {
        try {
            LocalDate d = LocalDate.parse(date, DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
            if (d.equals(LocalDate.now())) return "Today  ·  " + date;
            if (d.equals(LocalDate.now().minusDays(1))) return "Yesterday  ·  " + date;
        } catch (Exception ignored) {
            // not a date: show as is
        }
        return date;
    }

    static String roleName(Role role) {
        return switch (role) {
            case ADMIN -> "Administrator";
            case RECEPTIONIST -> "Receptionist";
            case EMPLOYEE -> "Staff";
            case CUSTOMER -> "Customer";
            case MANAGER -> "Manager";
        };
    }

    private Node accountRow(String name, String username, String role, boolean demo) {
        String[] parts = name.split(" ");
        Label avatar = new Label((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        avatar.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(name.hashCode() % 5));
        avatar.setMinSize(38, 38);
        avatar.setMaxSize(38, 38);
        avatar.setAlignment(Pos.CENTER);
        Label n = new Label(name);
        n.getStyleClass().add("staff-name");
        Label u = new Label("@" + username + "  \u00b7  " + role);
        u.getStyleClass().add("staff-job");
        VBox who = new VBox(1, n, u);
        HBox.setHgrow(who, Priority.ALWAYS);
        HBox row = new HBox(14, avatar, who);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("staff-row");
        if (demo) {
            Label tag = new Label("Demo");
            tag.getStyleClass().add("account-demo");
            tag.setTooltip(new javafx.scene.control.Tooltip("Built-in demo login"));
            row.getChildren().add(tag);
        }
        if (name.equalsIgnoreCase(adminName()) && !role.equals("Customer")) {
            Label you = new Label("You");
            you.getStyleClass().add("account-demo");
            you.setTooltip(new javafx.scene.control.Tooltip("You can't remove the account you're signed in with."));
            row.getChildren().add(you);
        } else {
            Button remove = new Button("Remove");
            remove.getStyleClass().add("staff-remove");
            remove.setId("account-remove-" + username);
            remove.setMinWidth(Region.USE_PREF_SIZE);
            remove.setOnAction(e -> removeAccount(username, name, role, demo));
            row.getChildren().add(remove);
        }
        return row;
    }

    private static boolean matches(String q, String... fields) {
        if (q.isEmpty()) return true;
        for (String f : fields) if (f != null && f.toLowerCase().contains(q)) return true;
        return false;
    }

    void deleteForGood(StaffData.Removed r) {
        if (!Ui.confirm(owner(), "Delete " + r.name, "Delete " + r.name + " for good? They can't be restored. "
                + "Their time off and chats are deleted. A short info sheet stays in the Activity record.")) return;
        StaffData.deleteForGood(r, keptLines(r), adminName());
        StaffData.logActivity(adminName(), "Deleted " + r.name + " for good"
                + (r.usernames().isEmpty() ? "" : " (@" + String.join(", @", r.usernames()) + ")"));
        DataStore.save();
        refreshAccounts();
        Ui.message(owner(), "Deleted " + r.name + " for good.");
    }

    private Node removedRow(StaffData.Removed r) {
        String[] parts = r.name.split(" ");
        Label avatar = new Label((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        avatar.getStyleClass().addAll("staff-avatar", "avatar-removed");
        avatar.setMinSize(38, 38);
        avatar.setMaxSize(38, 38);
        avatar.setAlignment(Pos.CENTER);
        Label n = new Label(r.name);
        n.getStyleClass().add("staff-name");
        String what = r.kind.equals("Customer") ? "Customer" : r.staff != null ? r.staff.job() : "Staff";
        java.util.List<String> users = r.usernames();
        Label u = new Label((users.isEmpty() ? "" : "@" + String.join(", @", users) + "  \u00b7  ") + what
                + "  \u00b7  removed " + r.removedAt + " by " + r.removedBy);
        u.getStyleClass().add("staff-job");
        u.setWrapText(true);
        VBox who = new VBox(1, n, u);
        HBox.setHgrow(who, Priority.ALWAYS);
        Button view = new Button("View data");
        view.getStyleClass().add("record-history");
        view.setMinWidth(Region.USE_PREF_SIZE);
        view.setOnAction(e -> showRemovedData(r));
        Button restore = new Button("Restore");
        restore.getStyleClass().add("staff-dayoff");
        restore.setId("account-restore-" + r.name.toLowerCase().replace(' ', '-'));
        restore.setMinWidth(Region.USE_PREF_SIZE);
        restore.setOnAction(e -> restoreRemoved(r));
        Button delete = new Button("Delete");
        delete.getStyleClass().add("staff-remove");
        delete.setId("account-delete-" + r.name.toLowerCase().replace(' ', '-'));
        delete.setMinWidth(Region.USE_PREF_SIZE);
        delete.setOnAction(e -> deleteForGood(r));
        HBox row = new HBox(14, avatar, who, view, restore, delete);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().addAll("staff-row", "removed-row");
        return row;
    }

    /** Everything kept about a removed person, as text lines. */
    private static java.util.List<String> keptLines(StaffData.Removed r) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("Removed: " + r.removedAt + " by " + r.removedBy);
        java.util.List<String> users = r.usernames();
        lines.add("Logins: " + (users.isEmpty() ? "none" : "@" + String.join(", @", users)) + " (turned off)");
        if (r.staff != null) {
            lines.add("Job: " + r.staff.job());
            lines.add("Shift: " + r.staff.shift().label + "  \u00b7  " + r.staff.shift().hours());
        }
        if (r.status != null) lines.add("Status set by admin: " + r.status);
        if (r.kind.equals("Customer")) {
            int bookings = 0;
            String acc = r.customerUser != null ? r.customerUser : "customer";
            for (HotelData.Reservation res : HotelData.reservations) if (acc.equalsIgnoreCase(res.account)) bookings++;
            lines.add("Bookings kept in the records: " + bookings);
        }
        if (!r.absences.isEmpty()) {
            lines.add("Time off (" + r.absences.size() + "):");
            for (StaffData.Absence a : r.absences) {
                lines.add("   " + a.date + "  \u00b7  " + a.reason + "  \u00b7  " + a.status
                        + (a.substitute.isBlank() ? "" : "  \u00b7  covered by " + a.substitute));
            }
        }
        if (!r.chats.isEmpty()) {
            lines.add("Chats (" + r.chats.size() + "):");
            r.chats.forEach((id, msgs) -> {
                java.util.List<String> who = MessageStore.participants(id);
                String other = who.stream().filter(p -> !p.equalsIgnoreCase(r.name)).findFirst().orElse(id);
                lines.add("   with " + other + "  \u00b7  " + msgs.size() + " messages"
                        + (msgs.isEmpty() ? "" : "  \u00b7  last: \"" + shorten(msgs.get(msgs.size() - 1).text) + "\""));
            });
        }
        return lines;
    }

    /** Everything kept about a removed person (read-only), with Restore. */
    void showRemovedData(StaffData.Removed r) {
        showInfo(r.name, "Removed from the system. This data is kept so you can check it or restore the account.",
                keptLines(r), () -> restoreRemoved(r));
    }

    /** A read-only info window with a search box. onRestore may be null. */
    private void showInfo(String name, String subtitle, java.util.List<String> lines, Runnable onRestore) {
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Info");
        Ui.prepareDialog(dialog, owner());
        Label head = new Label(name);
        head.getStyleClass().add("sheet-title");
        Label sub = new Label(subtitle);
        sub.getStyleClass().add("sheet-sub");
        sub.setWrapText(true);
        javafx.scene.control.TextField find = new javafx.scene.control.TextField();
        find.setPromptText("Search this info\u2026");
        find.setId("info-search");
        find.getStyleClass().add("account-search");
        HBox.setHgrow(find, Priority.ALWAYS);
        VBox list = new VBox(4);
        Runnable fill = () -> {
            String q = find.getText() == null ? "" : find.getText().trim().toLowerCase();
            list.getChildren().clear();
            for (String l : lines) {
                if (!q.isEmpty() && !l.toLowerCase().contains(q)) continue;
                Label x = new Label(l);
                x.getStyleClass().add(l.startsWith("   ") ? "record-line" : "kept-line");
                x.setWrapText(true);
                list.getChildren().add(x);
            }
            if (list.getChildren().isEmpty()) {
                Label none = new Label("Nothing matches.");
                none.getStyleClass().add("summary-muted");
                list.getChildren().add(none);
            }
        };
        Button go = new Button("Search");
        go.getStyleClass().add("history-search-btn");
        go.setMinWidth(Region.USE_PREF_SIZE);
        go.setOnAction(e -> fill.run());
        find.setOnAction(e -> fill.run());
        find.textProperty().addListener((o, a, b) -> fill.run());
        fill.run();
        HBox searchRow = new HBox(8, find, go);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(320);
        scroll.getStyleClass().add("history-scroll");
        VBox content = new VBox(10, new VBox(2, head, sub), searchRow, scroll);
        content.setPrefWidth(540);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(
                new javafx.scene.control.ButtonType("Close", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));
        javafx.scene.control.ButtonType restore = new javafx.scene.control.ButtonType("Restore", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        if (onRestore != null) dialog.getDialogPane().getButtonTypes().add(restore);
        if (dialog.showAndWait().filter(b -> b == restore).isPresent() && onRestore != null) onRestore.run();
    }

    private static String shorten(String text) {
        return text.length() > 40 ? text.substring(0, 40) + "\u2026" : text;
    }

    void restoreRemoved(StaffData.Removed r) {
        for (String u : r.usernames()) {
            if (!StaffData.ACCOUNTS.containsKey(u) && LoginPanel.usernameTaken(u)) {
                Ui.message(owner(), "Can't restore: the username @" + u + " is now used by another account.");
                return;
            }
        }
        if (r.staff != null && StaffData.find(r.staff.name()) != null) {
            Ui.message(owner(), "Can't restore: someone named " + r.name + " is already on the team.");
            return;
        }
        StaffData.restore(r);
        StaffData.logActivity(adminName(), "Restored " + r.name + (r.usernames().isEmpty() ? "" : " (@" + String.join(", @", r.usernames()) + ")"));
        DataStore.save();
        refreshTeam();
        refreshTimeOff();
        refreshAccounts();
        main.refreshMessageBadge();
        Ui.message(owner(), r.name + " is back, with all their kept data.");
    }

    /** Remove a team member from the team list (and the whole system). Their data is kept. */
    private void removePerson(String name) {
        if (!Ui.confirm(owner(), "Remove " + name, "Remove " + name + " from the system? They disappear from the team list, "
                + "time off and chats, and any login they have stops working. Their data is kept under Accounts \u203a Removed, "
                + "where you can restore them.")) return;
        StaffData.Removed r = StaffData.removePerson(name, adminName());
        StaffData.logActivity(adminName(), "Removed " + name + " from the system"
                + (r.usernames().isEmpty() ? "" : " (logins @" + String.join(", @", r.usernames()) + " turned off)"));
        afterRemove(name);
    }

    private void afterRemove(String name) {
        DataStore.save();
        refreshTeam();
        refreshTimeOff();
        refreshAccounts();
        main.refreshMessageBadge();
        Ui.message(owner(), "Removed " + name + ". Their data is kept under Accounts \u203a Removed.");
    }

    void removeAccount(String username, String name, String role, boolean demo) {
        java.util.List<HotelData.Reservation> open = role.equals("Customer") ? openBookings(username) : java.util.List.of();
        String bookings = open.isEmpty() ? "They have no upcoming bookings."
                : "Their " + open.size() + (open.size() == 1 ? " upcoming booking" : " upcoming bookings")
                  + " (#" + open.stream().map(r -> String.valueOf(r.id)).collect(java.util.stream.Collectors.joining(", #"))
                  + ") will be cancelled.";
        if (!Ui.confirm(owner(), "Remove account", "Remove " + name + "'s account (@" + username + ")? "
                + (role.equals("Customer") ? "They won't be able to sign in. " + bookings
                        : "They disappear from the team list, time off and chats, and can't sign in.")
                + " Their data is kept under Removed, where you can restore it.")) return;
        if (role.equals("Customer")) {
            String pass = demo ? "customer123" : LoginPanel.customerAccounts().remove(username);
            StaffData.removeCustomer(username, pass, demo, adminName());
            for (HotelData.Reservation r : open) HotelData.updateReservationStatus(r.id, "Cancelled");
        } else {
            StaffData.removePerson(name, adminName());
        }
        StaffData.unblock(username);
        StaffData.logActivity(adminName(), "Removed the " + role.toLowerCase() + " account @" + username + " (" + name + ")");
        if (!open.isEmpty()) {
            StaffData.logActivity(adminName(), "Cancelled " + open.size() + (open.size() == 1 ? " booking" : " bookings")
                    + " of @" + username + " because the account was removed (#"
                    + open.stream().map(r -> String.valueOf(r.id)).collect(java.util.stream.Collectors.joining(", #")) + ")");
        }
        afterRemove(name);
    }

    /** A customer's bookings that haven't started yet (not checked in, checked out or cancelled). */
    static java.util.List<HotelData.Reservation> openBookings(String username) {
        java.util.List<HotelData.Reservation> list = new java.util.ArrayList<>();
        for (HotelData.Reservation r : HotelData.bookingsForAccount(username)) {
            String s = r.status == null ? "" : r.status;
            if (s.equalsIgnoreCase("Cancelled") || s.equalsIgnoreCase("Checked In") || s.equalsIgnoreCase("Checked Out")) continue;
            list.add(r);
        }
        return list;
    }

    /** Block or unblock an account. A blocked person keeps their data but can't sign in. */
    void toggleBlock(String username, String name) {
        boolean blocked = StaffData.isBlocked(username);
        if (blocked) {
            if (!Ui.confirm(owner(), "Unblock account", "Unblock " + name + " (@" + username + ")? They can sign in again right away.")) return;
            StaffData.unblock(username);
            StaffData.logActivity(adminName(), "Unblocked the account @" + username + " (" + name + ")");
        } else {
            if (!Ui.confirm(owner(), "Block account", "Block " + name + " (@" + username + ")? They can't sign in until you unblock them. "
                    + "The sign-in screen tells them to call customer service at " + StaffData.SUPPORT_PHONE
                    + ". Their bookings and data stay as they are.")) return;
            StaffData.block(username, adminName());
            StaffData.logActivity(adminName(), "Blocked the account @" + username + " (" + name + ")");
        }
        DataStore.save();
        refreshAccounts();
    }

    void createAccount() {
        javafx.scene.control.TextField name = new javafx.scene.control.TextField();
        name.setId("account-name");
        name.setPromptText("e.g. Maria Santos");
        javafx.scene.control.TextField user = new javafx.scene.control.TextField();
        user.setId("account-username");
        user.setPromptText("e.g. maria");
        javafx.scene.control.PasswordField pass = new javafx.scene.control.PasswordField();
        pass.setId("account-password");
        pass.setPromptText("At least 6 characters");
        javafx.scene.control.ComboBox<String> type = new javafx.scene.control.ComboBox<>();
        type.getItems().addAll("Staff", "Receptionist", "Manager", "Administrator", "Customer");
        type.setValue("Staff");
        type.setId("account-type");
        javafx.scene.control.TextField job = new javafx.scene.control.TextField("Housekeeping");
        job.setId("account-job");
        javafx.scene.control.ComboBox<StaffData.Shift> shift = new javafx.scene.control.ComboBox<>();
        shift.getItems().addAll(StaffData.Shift.values());
        shift.setValue(StaffData.Shift.MORNING);
        shift.setId("account-shift");
        shift.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(StaffData.Shift sh) { return sh == null ? "" : sh.label + "  \u00b7  " + sh.hours(); }
            @Override public StaffData.Shift fromString(String text) { return null; }
        });
        VBox jobField = field("Job", job);
        VBox shiftField = field("Shift", shift);
        type.valueProperty().addListener((o, a, b) -> {
            boolean staff = !"Customer".equals(b);
            jobField.setVisible(staff);
            jobField.setManaged(staff);
            shiftField.setVisible(staff);
            shiftField.setManaged(staff);
            if ("Receptionist".equals(b)) job.setText("Receptionist");
            else if ("Administrator".equals(b)) job.setText("Manager");
            else if ("Manager".equals(b)) job.setText("Operations Manager");
            else if ("Staff".equals(b) && (job.getText().equals("Receptionist") || job.getText().equals("Manager"))) job.setText("Housekeeping");
        });
        for (Region r : java.util.List.of(name, user, pass, type, job, shift)) r.setMaxWidth(Double.MAX_VALUE);

        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("New account");
        Ui.prepareDialog(dialog, owner());
        Label title = new Label("New account");
        title.getStyleClass().add("sheet-title");
        Label hint = new Label("Staff, receptionists and administrators also join the team list. Use the username and password to sign in.");
        hint.getStyleClass().add("sheet-sub");
        hint.setWrapText(true);
        VBox content = new VBox(12, title, field("Account type", type), field("Full name", name), field("Username", user),
                field("Password", pass), jobField, shiftField, hint);
        content.setPrefWidth(440);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        javafx.scene.control.ButtonType save = new javafx.scene.control.ButtonType("Create account", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                new javafx.scene.control.ButtonType("Cancel", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE), save);
        // Check the form before the dialog closes.
        javafx.scene.Node ok = dialog.getDialogPane().lookupButton(save);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problem = accountProblem(name.getText(), user.getText(), pass.getText(), type.getValue(), job.getText());
            if (problem != null) {
                ev.consume();
                Ui.message(owner(), problem);
            }
        });
        if (dialog.showAndWait().filter(b -> b == save).isEmpty()) return;

        String u = user.getText().trim().toLowerCase();
        String full = name.getText().trim().replaceAll("\\s+", " ");
        String kind = type.getValue();
        LoginPanel.passwordResets().remove(u);   // a new account never takes an old reset password
        if (kind.equals("Customer")) {
            LoginPanel.customerAccounts().put(u, pass.getText());
        } else {
            Role role = kind.equals("Receptionist") ? Role.RECEPTIONIST : kind.equals("Administrator") ? Role.ADMIN
                    : kind.equals("Manager") ? Role.MANAGER : Role.EMPLOYEE;
            StaffData.addAccount(new StaffData.Account(u, pass.getText(), full, job.getText().trim(), shift.getValue(), role, adminName()));
        }
        StaffData.logActivity(adminName(), "Created the " + kind.toLowerCase() + " account @" + u
                + (kind.equals("Customer") ? "" : " (" + full + ", " + job.getText().trim() + ")"));
        DataStore.save();
        refreshTeam();
        refreshAccounts();
        Ui.message(owner(), "Account created. " + (kind.equals("Customer") ? u : full) + " can sign in as \"" + u + "\".");
    }

    private static String accountProblem(String name, String user, String pass, String type, String job) {
        String u = user.trim().toLowerCase();
        if (!type.equals("Customer") && name.isBlank()) return "Please enter the full name.";
        if (!type.equals("Customer") && StaffData.find(name.trim()) != null) return "Someone with that name is already on the team.";
        if (!u.matches("[a-z0-9._-]{3,20}")) return "Username must be 3\u201320 letters, numbers, dots, dashes or underscores.";
        if (LoginPanel.usernameTaken(u)) return "That username is already taken.";
        if (pass.length() < 6) return "Password must be at least 6 characters.";
        if (!type.equals("Customer") && job.isBlank()) return "Please enter the job.";
        return null;
    }

    /** Admin gives an employee a day off. It is approved straight away and goes in the record. */
    private void setDayOff(StaffData.Staff s) {
        javafx.scene.control.DatePicker date = new javafx.scene.control.DatePicker(LocalDate.now().plusDays(1));
        date.setId("dayoff-date");
        date.setDayCellFactory(p -> new javafx.scene.control.DateCell() {
            @Override public void updateItem(LocalDate d, boolean empty) {
                super.updateItem(d, empty);
                setDisable(empty || d.isBefore(LocalDate.now()));
            }
        });
        javafx.scene.control.ComboBox<String> reason = new javafx.scene.control.ComboBox<>();
        reason.getItems().addAll("Day off", "Rest day swap", "Vacation leave", "Sick", "Holiday", "Other");
        reason.setValue("Day off");
        reason.setId("dayoff-reason");
        javafx.scene.control.ComboBox<String> sub = new javafx.scene.control.ComboBox<>();
        sub.getItems().add("No one");
        for (StaffData.Staff t : StaffData.TEAM) {
            boolean sameKind = t.job().split(" ")[0].equalsIgnoreCase(s.job().split(" ")[0]);
            if (!t.name().equals(s.name()) && sameKind && !t.onLeave()) sub.getItems().add(t.name() + " \u2014 " + t.job());
        }
        sub.setValue(sub.getItems().size() > 1 ? sub.getItems().get(1) : "No one");
        sub.setId("dayoff-substitute");
        for (Region r : java.util.List.of(date, reason, sub)) r.setMaxWidth(Double.MAX_VALUE);

        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Set day off");
        Ui.prepareDialog(dialog, owner());
        Label title = new Label("Set a day off for " + s.name());
        title.getStyleClass().add("sheet-title");
        Label sub1 = new Label(s.job() + "  \u00b7  " + s.shift().label + " shift");
        sub1.getStyleClass().add("sheet-sub");
        Label hint = new Label("It's approved straight away, shows on their schedule, and they get a message.");
        hint.getStyleClass().add("sheet-sub");
        hint.setWrapText(true);
        VBox content = new VBox(12, new VBox(2, title, sub1), field("Date", date), field("Reason", reason),
                field("Who covers the shift?", sub), hint);
        content.setPrefWidth(440);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        javafx.scene.control.ButtonType save = new javafx.scene.control.ButtonType("Set day off", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                new javafx.scene.control.ButtonType("Cancel", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE), save);
        if (dialog.showAndWait().filter(b -> b == save).isEmpty() || date.getValue() == null) return;

        String day = date.getValue().format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH));
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (a.staff.equals(s.name()) && a.date.equals(date.getValue().toString()) && a.status.equals("Approved")) {
                Ui.message(owner(), s.name() + " is already off on " + day + ".");
                return;
            }
        }
        StaffData.Staff admin = StaffData.forAccount(main.getSignedInUser());
        String from = admin != null ? admin.name() : "Andrea Villanueva";
        String substitute = sub.getValue() == null || sub.getValue().equals("No one") ? "" : sub.getValue().split(" \u2014 ")[0];
        StaffData.Absence off = new StaffData.Absence(s.name(), date.getValue().toString(), reason.getValue(), substitute, "Approved");
        off.addRecord(from, "Day off set by admin" + (substitute.isBlank() ? "" : " (substitute: " + substitute + ")"));
        StaffData.ABSENCES.add(off);
        StaffData.logActivity(from, "Set a day off for " + s.name() + " on " + day + (substitute.isBlank() ? "" : " (" + substitute + " covers)"));
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        MessageStore.add(MessageStore.dm(from, s.name()), from, "I've given you a day off on " + day + " (" + reason.getValue().toLowerCase() + ")."
                + (substitute.isBlank() ? "" : " " + substitute + " will cover your shift."), now);
        if (!substitute.isBlank()) {
            MessageStore.add(MessageStore.dm(from, substitute), from, "Hi! Could you cover " + s.name() + "'s "
                    + s.shift().label.toLowerCase() + " shift on " + day + "? They have the day off.", now);
        }
        DataStore.save();
        refreshTimeOff();
        refreshTeam();
        refreshAccounts();
        main.refreshMessageBadge();
        Ui.message(owner(), s.name() + " is off on " + day + ". It's on their schedule and they got a message.");
    }

    private static VBox field(String caption, Node control) {
        Label l = new Label(caption);
        l.getStyleClass().add("field-label");
        return new VBox(4, l, control);
    }

    /** Admin changed someone's status (null = back to automatic, by shift). Saved straight away. */
    private void setStaffStatus(StaffData.Staff s, String status) {
        String before = s.status(LocalTime.now());
        if (status == null) StaffData.OVERRIDES.remove(s.name());
        else StaffData.OVERRIDES.put(s.name(), status);
        StaffData.logActivity(adminName(), status == null
                ? "Removed the status set for " + s.name() + " (was " + before + ", back to their shift)"
                : s.name() + ": " + before + " \u2192 " + status);
        DataStore.save();
        refreshTeam();
        refreshAccounts();
    }

    private String adminName() {
        StaffData.Staff admin = StaffData.forAccount(main.getSignedInUser());
        return admin != null ? admin.name() : "Administrator";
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

    // =================================================================
    // Admin header and room-status bar (admin only)
    // =================================================================

    private final javafx.scene.shape.Arc ring = new javafx.scene.shape.Arc(0, 0, 46, 46, 90, 0);
    private final Label ringValue = new Label("0%");
    private final Label heroHello = new Label("Good morning,");
    private final Label heroName = new Label("Administrator.");
    private final Label heroRevenue = new Label();
    private final Label heroPending = new Label();
    private final Label heroGuests = new Label();
    private final GridPane roomBar = new GridPane();
    private final HBox roomLegend = new HBox(18);
    private final Label roomBarTitle = new Label();

    private Node adminHero(Label date, Label sub) {
        greeting.getStyleClass().setAll("label", "admin-hero-title");
        date.getStyleClass().setAll("label", "admin-hero-eyebrow");
        sub.getStyleClass().setAll("label", "admin-hero-sub");
        // Minimal, like a brand card: an outlined mark, the name in wide spaced letters, one quiet line under it.
        Label mark = new Label("SD");
        mark.getStyleClass().add("admin-mark");
        mark.setMinSize(46, 46);
        mark.setMaxSize(46, 46);
        mark.setAlignment(Pos.CENTER);
        Label brand = new Label(spaced("SENIOR DEVELOPERS"));
        brand.getStyleClass().add("admin-brand");
        HBox logo = new HBox(16, mark, brand);
        logo.setAlignment(Pos.CENTER);
        heroHello.getStyleClass().add("admin-tagline");
        VBox left = new VBox(16, logo, heroHello);
        left.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(left, Priority.ALWAYS);

        // Occupancy ring
        javafx.scene.shape.Circle track = new javafx.scene.shape.Circle(46);
        track.getStyleClass().add("admin-ring-track");
        ring.setType(javafx.scene.shape.ArcType.OPEN);
        ring.getStyleClass().add("admin-ring");
        ringValue.getStyleClass().add("admin-ring-value");
        Label ringLabel = new Label("occupied");
        ringLabel.getStyleClass().add("admin-ring-label");
        StackPane ringBox = new StackPane(new Group(track, ring), new VBox(0, ringValue, ringLabel) {{ setAlignment(Pos.CENTER); }});
        ringBox.setMinSize(110, 110);

        // Three key numbers
        VBox revenueStat = heroStat(heroRevenue, "Revenue this year");
        VBox pendingStat = heroStat(heroPending, "Waiting for approval");
        VBox guestsStat = heroStat(heroGuests, "Guests in house");
        revenueStat.getStyleClass().add("admin-stat-divided");
        pendingStat.getStyleClass().add("admin-stat-divided");
        VBox stats = new VBox(0, revenueStat, pendingStat, guestsStat);
        stats.setMinWidth(170);
        stats.setAlignment(Pos.CENTER_LEFT);
        HBox right = new HBox(22, ringBox, stats);
        right.setAlignment(Pos.CENTER);
        right.getStyleClass().add("admin-hero-panel");

        // Centered: just the mark, the name and one line (the numbers are in the tiles below).
        left.setAlignment(Pos.CENTER);
        StackPane content = new StackPane(left);
        content.setPadding(new Insets(30, 40, 30, 40));

        // Its own photos (the hotel's balcony and entrance, slowly moving), under a dark wash for the text.
        LoginBackground photo = new LoginBackground("/room-suite.jpg", "/room-deluxe.jpg");
        Region wash = new Region();
        wash.getStyleClass().add("admin-hero-wash");
        wash.setMouseTransparent(true);
        StackPane hero = new StackPane(photo, wash, content);
        hero.getStyleClass().add("admin-hero");
        hero.setMinHeight(320);
        hero.setPrefHeight(320);
        hero.setMaxHeight(320);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(48);
        clip.setArcHeight(48);
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        hero.setClip(clip);
        return hero;
    }

    /** Admin "Today": one card, five equal columns with thin dividers (instead of five separate tiles). */
    private Node adminTodayStrip() {
        HBox strip = new HBox(0,
                stripCell(I_IN, "Arrivals", "Checking in today", arrivals, "tone-green"),
                stripCell(I_OUT, "Departures", "Checking out today", departures, "tone-blue"),
                stripCell(I_DOOR, "Guests in house", "Checked in right now", inHouse, "tone-accent"),
                stripCell(I_CHECK, "Rooms free", "Available to book now", freeRooms, "tone-neutral"));
        for (int i = 0; i < strip.getChildren().size(); i++) {
            Node cell = strip.getChildren().get(i);
            if (i > 0) cell.getStyleClass().add("strip-divided");
        }
        strip.getStyleClass().addAll("apple-card", "admin-today");
        return strip;
    }

    // =================================================================
    // Admin: needs your attention + team at a glance
    // =================================================================

    /** Four cards with what is waiting for the admin. Each opens the place to deal with it. */
    private Node attentionRow(Node timeOffCard) {
        HBox row = new HBox(12,
                attentionCard(attnBookings, "Booking approvals", "Customer bookings to approve", I_BELL,
                        () -> main.showPage("Reservations")),
                attentionCard(attnTimeOff, "Time-off requests", "Leave and days off to decide", I_CAL,
                        () -> scrollTo(timeOffCard)),
                attentionCard(attnAccounts, "Manager requests", "Account requests from managers", I_ROOMS,
                        () -> main.showPage("Accounts")),
                attentionCard(attnFeedback, "New feedback", "From customers and staff", I_CHECK,
                        () -> main.showPage("Feedback")));
        for (Node n : row.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
        return row;
    }

    private Node attentionCard(Label value, String title, String sub, String svg, Runnable open) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.setFillRule(FillRule.EVEN_ODD);
        icon.getStyleClass().add("dash-icon");
        icon.setScaleX(0.6);
        icon.setScaleY(0.6);
        StackPane badge = new StackPane(new Group(icon));
        badge.getStyleClass().addAll("dash-badge", "tone-amber");
        badge.setMinSize(34, 34);
        badge.setMaxSize(34, 34);
        value.getStyleClass().add("attn-value");
        Label t = new Label(title);
        t.getStyleClass().add("attn-title");
        Label s = new Label(sub);
        s.getStyleClass().add("attn-sub");
        s.setWrapText(true);
        Label go = new Label("Open \u203a");
        go.getStyleClass().add("attn-go");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(10, badge, g, value);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(6, top, t, s, go);
        card.getStyleClass().addAll("apple-card", "attn-card");
        card.setMaxWidth(Double.MAX_VALUE);
        card.setPrefWidth(220);
        card.setOnMouseClicked(e -> open.run());
        // Calm when there's nothing to do, highlighted when something waits.
        value.textProperty().addListener((o, a, b) -> {
            card.getStyleClass().remove("attn-on");
            if (!"0".equals(b)) card.getStyleClass().add("attn-on");
        });
        return card;
    }

    /** Scroll the dashboard so this card is in view. */
    private void scrollTo(Node target) {
        javafx.scene.Parent p = getParent();
        while (p != null && !(p instanceof javafx.scene.control.ScrollPane)) p = p.getParent();
        if (!(p instanceof javafx.scene.control.ScrollPane sp)) return;
        double y = target.localToScene(0, 0).getY() - localToScene(0, 0).getY();
        double extra = getHeight() - sp.getViewportBounds().getHeight();
        if (extra > 0) sp.setVvalue(Math.max(0, Math.min(1, (y - 20) / extra)));
    }

    /** Small card: who's on duty now, with counts, and a link to the Team page. */
    private Node teamGlanceCard() {
        teamGlance.getStyleClass().add("apple-card");
        teamGlance.setId("team-glance");
        teamGlance.setPrefWidth(380);
        teamGlance.setMinWidth(320);
        return teamGlance;
    }

    private void refreshAdminSections() {
        int bookings = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (!r.status.equals("Cancelled") && !r.approved && r.status.equals("Reserved")) bookings++;
        }
        int timeOff = 0;
        for (StaffData.Absence a : StaffData.ABSENCES) if (a.status.equals("Pending")) timeOff++;
        int fresh = 0;
        for (FeedbackStore.Feedback f : FeedbackStore.ALL) if (f.status.equals("New")) fresh++;
        attnBookings.setText(String.valueOf(bookings));
        attnTimeOff.setText(String.valueOf(timeOff));
        attnAccounts.setText(String.valueOf(AccountRequests.pending()));
        attnFeedback.setText(String.valueOf(fresh));
        int house = 0;
        for (HotelData.Reservation r : HotelData.reservations) if (r.status.equals("Checked In")) house++;
        inHouse.setText(String.valueOf(house));
        freeRooms.setText(String.valueOf(HotelData.countRooms("Available")));

        // Team at a glance
        teamGlance.getChildren().clear();
        LocalTime now = LocalTime.now();
        int on = 0, off = 0, leave = 0;
        java.util.List<StaffData.Staff> onDuty = new java.util.ArrayList<>();
        for (StaffData.Staff s : StaffData.TEAM) {
            String st = s.status(now);
            if (st.equals("On duty")) { on++; onDuty.add(s); }
            else if (st.equals("On leave")) leave++;
            else off++;
        }
        Label title = new Label("Team right now");
        title.getStyleClass().add("step-title");
        Label sub = new Label(StaffData.TEAM.size() + " people on the team");
        sub.getStyleClass().add("summary-muted");
        HBox counts = new HBox(8, glancePill(on + " on duty", "on"), glancePill(off + " off duty", "off"),
                glancePill(leave + " on leave", "leave"));
        VBox list = new VBox(6);
        int shown = 0;
        for (StaffData.Staff s : onDuty) {
            if (shown++ == 6) break;
            Label av = new Label(s.initials());
            av.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(s.name().hashCode() % 5));
            av.setMinSize(28, 28);
            av.setMaxSize(28, 28);
            av.setAlignment(Pos.CENTER);
            Label n = new Label(s.name());
            n.getStyleClass().add("glance-name");
            Label j = new Label(s.job());
            j.getStyleClass().add("summary-muted");
            HBox r = new HBox(10, av, new VBox(0, n, j));
            r.setAlignment(Pos.CENTER_LEFT);
            list.getChildren().add(r);
        }
        if (onDuty.isEmpty()) {
            Label none = new Label("Nobody is on duty right now.");
            none.getStyleClass().add("summary-muted");
            list.getChildren().add(none);
        } else if (onDuty.size() > 6) {
            Label more = new Label("+ " + (onDuty.size() - 6) + " more on duty");
            more.getStyleClass().add("summary-muted");
            list.getChildren().add(more);
        }
        Button open = new Button("Open Team page  \u203a");
        open.getStyleClass().add("pill-primary-small");
        open.setId("open-team-page");
        open.setOnAction(e -> main.showPage("Team"));
        Region g = new Region();
        VBox.setVgrow(g, Priority.ALWAYS);
        teamGlance.getChildren().addAll(new VBox(2, title, sub), counts, list, g, open);
    }

    private static Label glancePill(String text, String tone) {
        Label l = new Label(text);
        l.getStyleClass().addAll("staff-status", tone);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static HBox stripCell(String svg, String heading, String hint, Label value, String tone) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.setFillRule(FillRule.EVEN_ODD);
        icon.getStyleClass().add("dash-icon");
        icon.setScaleX(0.55);
        icon.setScaleY(0.55);
        StackPane badge = new StackPane(new Group(icon));
        badge.getStyleClass().addAll("dash-badge", tone);
        badge.setMinSize(30, 30);
        badge.setMaxSize(30, 30);
        value.getStyleClass().add("strip-value");
        value.setMinWidth(Region.USE_PREF_SIZE);
        Label title = new Label(heading);
        title.getStyleClass().add("strip-heading");
        VBox text = new VBox(0, value, title);
        HBox cell = new HBox(10, badge, text);
        cell.setAlignment(Pos.CENTER_LEFT);
        cell.getStyleClass().add("strip-cell");
        javafx.scene.control.Tooltip.install(cell, new javafx.scene.control.Tooltip(hint));
        HBox.setHgrow(cell, Priority.ALWAYS);
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setPrefWidth(150);
        return cell;
    }

    /** "SENIOR" -> "S E N I O R" (wide letter spacing, which JavaFX CSS doesn't have). */
    private static String spaced(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) sb.append(c == ' ' ? "   " : c + " ");
        return sb.toString().trim();
    }

    private static VBox heroStat(Label value, String caption) {
        value.getStyleClass().add("admin-stat-value");
        Label c = new Label(caption);
        c.getStyleClass().add("admin-stat-label");
        VBox box = new VBox(0, value, c);
        box.setPadding(new Insets(7, 0, 7, 0));
        return box;
    }

    private static Button adminAction(String text, Runnable run) {
        Button b = new Button(text);
        b.getStyleClass().add("admin-hero-action");
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> run.run());
        return b;
    }

    /** One card: a bar split into available / reserved / occupied / maintenance, with a legend. */
    private Node roomBarCard() {
        roomBarTitle.getStyleClass().add("summary-muted");
        roomBar.getStyleClass().add("admin-room-bar");
        roomBar.setMinHeight(10);
        roomBar.setPrefHeight(10);
        roomBar.setMaxHeight(10);
        roomBar.setHgap(3);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(10);
        clip.setArcHeight(10);
        clip.widthProperty().bind(roomBar.widthProperty());
        clip.heightProperty().bind(roomBar.heightProperty());
        roomBar.setClip(clip);
        VBox card = new VBox(14, roomBarTitle, roomBar, roomLegend);
        card.getStyleClass().addAll("apple-card", "admin-room-card");
        return card;
    }

    private void refreshAdminVisuals() {
        int hour = LocalTime.now().getHour();
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        heroHello.setText((hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening") + ", "
                + (me != null ? me.name().split(" ")[0] : "Administrator") + "  \u2014  "
                + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)));
        int total = HotelData.rooms.size();
        int occupied = HotelData.countRooms("Occupied");
        int reserved = HotelData.countRooms("Reserved");
        int available = HotelData.countRooms("Available");
        int other = Math.max(0, total - occupied - reserved - available);
        double pct = total == 0 ? 0 : (double) occupied / total;
        ring.setLength(-360 * pct);
        ring.setVisible(pct > 0);   // no dot at 0%
        ringValue.setText(Math.round(pct * 100) + "%");
        heroRevenue.setText(Ui.shortMoney(HotelData.yearSummary(LocalDate.now().getYear())[0]));
        heroPending.setText(pending.getText());
        heroGuests.setText(String.valueOf(occupied));

        roomBarTitle.setText(total + " rooms  \u00b7  " + available + " free right now");
        roomBar.getChildren().clear();
        roomBar.getColumnConstraints().clear();
        String[][] parts = {{"Available", String.valueOf(available), "bar-free"}, {"Reserved", String.valueOf(reserved), "bar-reserved"},
                {"Occupied", String.valueOf(occupied), "bar-occupied"}, {"Maintenance / other", String.valueOf(other), "bar-other"}};
        roomLegend.getChildren().clear();
        int col = 0;
        for (String[] p : parts) {
            int n = Integer.parseInt(p[1]);
            Region dot = new Region();
            dot.getStyleClass().addAll("admin-dot", p[2]);
            dot.setMinSize(10, 10);
            dot.setMaxSize(10, 10);
            Label l = new Label(p[0] + "  " + n + (total == 0 ? "" : "  \u00b7  " + Math.round(100.0 * n / total) + "%"));
            l.getStyleClass().add("admin-legend");
            HBox item = new HBox(6, dot, l);
            item.setAlignment(Pos.CENTER_LEFT);
            roomLegend.getChildren().add(item);
            if (n == 0 || total == 0) continue;
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 * n / total);
            roomBar.getColumnConstraints().add(cc);
            Region seg = new Region();
            seg.getStyleClass().addAll("admin-seg", p[2]);
            seg.setMaxWidth(Double.MAX_VALUE);
            seg.setMaxHeight(Double.MAX_VALUE);
            roomBar.add(seg, col++, 0);
        }
    }

    private static Button action(String text, Runnable run) {
        Button b = new Button(text + "  ›");
        b.getStyleClass().add("hero-action");
        b.setOnAction(e -> run.run());
        return b;
    }

    /** The Activity record (newest 5, with Search and History) drawn into another page's box. */
    void fillActivity(VBox box) {
        java.util.List<String> lines = new java.util.ArrayList<>(StaffData.activity());
        java.util.Collections.reverse(lines);
        showLatest(box, lines, "Activity record", "accounts-activity-history");
        if (lines.isEmpty()) {
            box.getChildren().clear();
            Label none = new Label("Nothing recorded yet.");
            none.getStyleClass().add("summary-muted");
            box.getChildren().add(none);
        }
    }

    public void refreshData() {
        monthSummary.refresh();
        int hour = LocalTime.now().getHour();
        String part = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        String who = me != null ? me.name().split(" ")[0] : main.getRole() == Role.ADMIN ? "Administrator"
                : main.getRole() == Role.MANAGER ? "Manager" : "Front desk";
        greeting.setText(part + ", " + who + ".");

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
        if (leads()) {
            for (StaffData.Absence a : StaffData.ABSENCES) if (a.status.equals("Pending")) waiting++;
        }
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

        if (main.getRole() == Role.ADMIN) {
            refreshAdminVisuals();
            refreshAdminSections();
        }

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
        refreshTimeOff();   // time-off requests from staff (admin)
        refreshAccounts();  // accounts and activity record (admin)
    }
}
