import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Manager hub: features only the Manager role has.
 *  - Monthly targets: revenue, bookings and occupancy goals with progress and an "on track" verdict.
 *  - End-of-day report: today's numbers in one card, copy it or share it to the Management chat.
 *  - Weekly roster: who works which shift each day; click a day to change it.
 *  - Handover notes: notes for the next shift, with priority, that can be marked done.
 *  - Leave and day-off requests from staff: approve, decline, or put back to pending.
 */
public class ManagerPanel extends VBox {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);

    private final Main main;
    private final HBox targets = new HBox(14);
    private final Label targetVerdict = new Label();
    private final VBox report = new VBox(0);
    private final GridPane roster = new GridPane();
    private final Label weekLabel = new Label();
    private final TextField rosterSearch = new TextField();
    private final VBox notes = new VBox(10);
    private final TextArea noteText = new TextArea();
    private final ComboBox<String> notePriority = new ComboBox<>();
    private LocalDate weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    private boolean showDone;
    private final VBox requests = new VBox(8);
    private final Label requestsTitle = new Label();
    private final Label waitingPill = new Label();
    private String requestFilter = "Upcoming";
    /** Header pill: how many days off are coming up (replaces the plain date). */
    private final Label upcomingPill = new Label();
    private final java.util.Map<String, ToggleButton> filterChips = new java.util.LinkedHashMap<>();
    private final VBox accountSlot = new VBox();   // account requests to the admin, and blocking customers

    public ManagerPanel(Main main) {
        this.main = main;
        getStyleClass().addAll("apple-page", "manager-page");
        setSpacing(18);

        // ---- Header
        Label eyebrow = new Label("MANAGER ONLY");
        eyebrow.getStyleClass().add("mg-eyebrow");
        Label title = new Label("Manager hub");
        title.getStyleClass().add("page-title");
        Label sub = new Label("Targets for the month, today's report, the weekly roster and notes for the next shift.");
        sub.getStyleClass().add("summary-muted");
        upcomingPill.getStyleClass().add("mg-upcoming-pill");
        upcomingPill.setId("manager-upcoming-pill");
        upcomingPill.setOnMouseClicked(e -> { requestFilter = "Upcoming"; refreshRequests(); });
        Node today = upcomingPill;
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox header = new HBox(12, new VBox(4, eyebrow, title, sub), gap, today);
        header.setAlignment(Pos.BOTTOM_LEFT);
        waitingPill.getStyleClass().add("mg-waiting-pill");
        waitingPill.setOnMouseClicked(e -> { requestFilter = "Waiting"; refreshRequests(); });
        header.getChildren().add(2, waitingPill);

        // ---- Leave and day-off requests
        HBox filters = new HBox(6);
        ToggleGroup rg = new ToggleGroup();
        for (String f : new String[]{"Upcoming", "Waiting", "Approved", "Declined", "All"}) {
            ToggleButton t = new ToggleButton(f);
            t.setToggleGroup(rg);
            t.getStyleClass().add("mg-chip");
            t.setMinWidth(Region.USE_PREF_SIZE);   // never squeezed to "..."
            t.setId("manager-requests-" + f.toLowerCase(Locale.ROOT));
            t.setSelected(f.equals(requestFilter));
            t.setOnAction(e -> { t.setSelected(true); requestFilter = f; refreshRequests(); });
            filterChips.put(f, t);
            filters.getChildren().add(t);
        }
        requests.setId("manager-requests");
        requestsTitle.getStyleClass().add("step-title");
        Label reqSub = new Label("Anyone on the team can ask in advance. Upcoming shows every day off from today on.");
        reqSub.getStyleClass().add("summary-muted");
        reqSub.setWrapText(true);
        Region rgap = new Region();
        HBox.setHgrow(rgap, Priority.ALWAYS);
        // Title on top, the filter chips on their own line under it (so they always fit).
        filters.setMinWidth(Region.USE_PREF_SIZE);
        VBox reqHead = new VBox(10, new VBox(2, requestsTitle, reqSub), filters);
        VBox requestCard = new VBox(16, reqHead, requests);
        requestCard.getStyleClass().addAll("apple-card", "mg-card");

        // ---- Targets
        Button edit = button("Edit targets", "mg-btn", this::editTargets);
        edit.setId("manager-edit-targets");
        targets.setId("manager-targets");
        targetVerdict.getStyleClass().add("summary-muted");
        VBox targetCard = card("Monthly targets", "Goals for " + LocalDate.now().getMonth().getDisplayName(
                java.time.format.TextStyle.FULL, Locale.ENGLISH) + ". Bookings and revenue count stays that start this month.",
                edit, new VBox(12, targets, targetVerdict));

        // ---- End-of-day report
        Button copy = button("Copy", "mg-btn", this::copyReport);
        copy.setId("manager-copy-report");
        Button share = button("Share to Management chat", "mg-btn-primary", this::shareReport);
        share.setId("manager-share-report");
        report.setId("manager-report");
        VBox reportCard = card("End-of-day report", "Today's numbers in one place.", new HBox(8, copy, share), report);

        // ---- Handover notes
        noteText.setPromptText("Write a note for the next shift, e.g. “VIP guest in 502 arrives at 3 PM”");
        noteText.setPrefRowCount(2);
        noteText.setWrapText(true);
        noteText.setId("manager-note-text");
        noteText.getStyleClass().add("mg-note-input");
        notePriority.getItems().addAll("Normal", "Important", "Urgent");
        notePriority.setValue("Normal");
        notePriority.setId("manager-note-priority");
        Button post = button("Post note", "mg-btn-primary", this::postNote);
        post.setId("manager-post-note");
        HBox noteBar = new HBox(8, notePriority, post);
        noteBar.setAlignment(Pos.CENTER_RIGHT);
        ToggleButton open = new ToggleButton("Open");
        ToggleButton done = new ToggleButton("Done");
        ToggleGroup tg = new ToggleGroup();
        for (ToggleButton t : new ToggleButton[]{open, done}) {
            t.setToggleGroup(tg);
            t.getStyleClass().add("mg-chip");
        }
        open.setSelected(true);
        open.setOnAction(e -> { open.setSelected(true); showDone = false; refreshNotes(); });
        done.setOnAction(e -> { done.setSelected(true); showDone = true; refreshNotes(); });
        notes.setId("manager-notes");
        VBox notesCard = card("Handover notes", "What the next shift needs to know. Mark a note done when it's handled.",
                new HBox(6, open, done), new VBox(10, noteText, noteBar, notes));

        HBox middle = new HBox(18, reportCard, notesCard);
        HBox.setHgrow(reportCard, Priority.ALWAYS);
        HBox.setHgrow(notesCard, Priority.ALWAYS);
        reportCard.setPrefWidth(420);
        notesCard.setPrefWidth(520);

        // ---- Weekly roster
        Button prev = button("‹", "mg-btn", () -> { weekStart = weekStart.minusWeeks(1); refreshRoster(); });
        Button thisWeek = button("This week", "mg-btn", () -> {
            weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            refreshRoster();
        });
        Button next = button("›", "mg-btn", () -> { weekStart = weekStart.plusWeeks(1); refreshRoster(); });
        weekLabel.getStyleClass().add("mg-week");
        rosterSearch.setPromptText("Search name or job");
        rosterSearch.getStyleClass().add("team-search");
        rosterSearch.setPrefWidth(200);
        rosterSearch.textProperty().addListener((o, a, b) -> refreshRoster());
        HBox rosterTools = new HBox(6, rosterSearch, prev, thisWeek, next, weekLabel);
        rosterTools.setAlignment(Pos.CENTER_RIGHT);
        roster.setId("manager-roster");
        roster.getStyleClass().add("mg-roster");
        roster.setHgap(6);
        roster.setVgap(6);
        HBox legend = new HBox(14, legendDot("Morning", "mg-morning"), legendDot("Afternoon", "mg-afternoon"),
                legendDot("Night", "mg-night"), legendDot("Off", "mg-off"), legendDot("Leave", "mg-leave"),
                new Label("• = changed by you"));
        legend.getChildren().get(legend.getChildren().size() - 1).getStyleClass().add("summary-muted");
        legend.setAlignment(Pos.CENTER_LEFT);
        VBox rosterCard = card("Weekly roster", "Click a day to change someone's shift or give them the day off.",
                rosterTools, new VBox(12, legend, roster));

        getChildren().addAll(header, requestCard, accountSlot, targetCard, middle, rosterCard);
        refreshData();
    }

    public void refreshData() {
        accountSlot.getChildren().setAll(AccountRequests.managerCard(main, this::refreshReport));
        refreshRequests();
        refreshTargets();
        refreshReport();
        refreshRoster();
        refreshNotes();
    }

    private String me() {
        StaffData.Staff s = StaffData.forAccount(main.getSignedInUser());
        return s != null ? s.name() : "Manager";
    }

    // =================================================================
    // Targets
    // =================================================================

    /** {revenue, bookings, occupancy %} for this month so far. */
    static double[] monthActuals() {
        LocalDate today = LocalDate.now();
        LocalDate first = today.withDayOfMonth(1);
        double revenue = 0;
        int bookings = 0;
        long roomNights = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equalsIgnoreCase("Cancelled")) continue;
            LocalDate in, out;
            try {
                in = LocalDate.parse(r.checkIn);
                out = LocalDate.parse(r.checkOut);
            } catch (Exception ex) {
                continue;
            }
            if (in.getYear() == today.getYear() && in.getMonth() == today.getMonth()) {
                revenue += HotelData.getTotalBill(r.id);
                bookings++;
            }
            for (LocalDate d = in.isBefore(first) ? first : in; d.isBefore(out) && !d.isAfter(today); d = d.plusDays(1)) {
                roomNights++;
            }
        }
        double capacity = Math.max(1, HotelData.rooms.size()) * (double) today.getDayOfMonth();
        return new double[]{revenue, bookings, Math.min(100, roomNights / capacity * 100)};
    }

    private void refreshTargets() {
        ManagerData.State st = ManagerData.state;
        double[] a = monthActuals();
        LocalDate today = LocalDate.now();
        double pace = today.getDayOfMonth() / (double) today.lengthOfMonth();
        targets.getChildren().setAll(
                targetTile("Revenue", Ui.money(a[0]), "of " + Ui.money(st.revenueTarget), a[0] / st.revenueTarget, pace, "mg-t-revenue"),
                targetTile("Bookings", String.valueOf((int) a[1]), "of " + st.bookingsTarget, a[1] / st.bookingsTarget, pace, "mg-t-bookings"),
                targetTile("Occupancy", String.format("%.0f%%", a[2]), "target " + st.occupancyTarget + "%",
                        a[2] / st.occupancyTarget, 1.0, "mg-t-occupancy"));
        for (Node n : targets.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
        int daysLeft = today.lengthOfMonth() - today.getDayOfMonth();
        double need = Math.max(0, st.revenueTarget - a[0]);
        targetVerdict.setText(need <= 0
                ? "The revenue target is reached. Well done!"
                : daysLeft == 0 ? Ui.money(need) + " short of the revenue target on the last day of the month."
                : Ui.money(need) + " to go in " + daysLeft + (daysLeft == 1 ? " day" : " days") + " (about "
                  + Ui.money(need / daysLeft) + " a day). The month is " + Math.round(pace * 100) + "% done.");
    }

    private Node targetTile(String name, String value, String of, double ratio, double pace, String style) {
        Label n = new Label(name);
        n.getStyleClass().add("mg-t-name");
        boolean onTrack = ratio >= pace - 0.05;
        Label tag = new Label(ratio >= 1 ? "Reached" : onTrack ? "On track" : "Behind");
        tag.getStyleClass().addAll("mg-tag", ratio >= 1 || onTrack ? "mg-tag-good" : "mg-tag-bad");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(8, n, g, tag);
        top.setAlignment(Pos.CENTER_LEFT);
        Label v = new Label(value);
        v.getStyleClass().add("mg-t-value");
        Label o = new Label(of);
        o.getStyleClass().add("summary-muted");
        HBox nums = new HBox(8, v, o);
        nums.setAlignment(Pos.BASELINE_LEFT);
        // Progress bar with a thin marker where the month's pace says we should be.
        Region fill = new Region();
        fill.getStyleClass().addAll("mg-bar-fill", style);
        Region track = new Region();
        track.getStyleClass().add("mg-bar-track");
        Region marker = new Region();
        marker.getStyleClass().add("mg-bar-marker");
        Pane bar = new Pane(track, fill, marker);
        bar.setPrefHeight(10);
        bar.setMinHeight(10);
        bar.setMaxHeight(10);
        double r = Math.max(0, Math.min(1, ratio));
        bar.widthProperty().addListener((obs, ow, w) -> layoutBar(bar, track, fill, marker, r, pace));
        bar.heightProperty().addListener((obs, oh, h) -> layoutBar(bar, track, fill, marker, r, pace));
        Label pct = new Label(String.format("%.0f%% of target", ratio * 100));
        pct.getStyleClass().add("mg-t-pct");
        VBox box = new VBox(8, top, nums, bar, pct);
        box.getStyleClass().add("mg-target");
        box.setMaxWidth(Double.MAX_VALUE);
        box.setPrefWidth(260);
        return box;
    }

    private static void layoutBar(Pane bar, Region track, Region fill, Region marker, double ratio, double pace) {
        double w = bar.getWidth(), h = bar.getHeight();
        track.resizeRelocate(0, 0, w, h);
        fill.resizeRelocate(0, 0, Math.max(h, w * ratio), h);
        fill.setVisible(ratio > 0);
        marker.resizeRelocate(Math.min(w - 2, w * Math.min(1, pace)), -3, 2, h + 6);
        marker.setVisible(pace < 1);
    }

    private void editTargets() {
        ManagerData.State st = ManagerData.state;
        TextField revenue = new TextField(String.valueOf(Math.round(st.revenueTarget)));
        TextField bookings = new TextField(String.valueOf(st.bookingsTarget));
        TextField occupancy = new TextField(String.valueOf(st.occupancyTarget));
        GridPane form = Ui.form();
        Ui.field(form, 0, "Revenue target (₱)", revenue, "target-revenue");
        Ui.field(form, 1, "Bookings target", bookings, "target-bookings");
        Ui.field(form, 2, "Occupancy target (%)", occupancy, "target-occupancy");
        while (Ui.showForm(this, "Monthly targets", form)) {
            try {
                double rv = Double.parseDouble(revenue.getText().replace(",", "").replace("₱", "").trim());
                int bk = Integer.parseInt(bookings.getText().trim());
                int oc = Integer.parseInt(occupancy.getText().replace("%", "").trim());
                if (rv <= 0 || bk <= 0 || oc <= 0 || oc > 100) throw new NumberFormatException();
                st.revenueTarget = rv;
                st.bookingsTarget = bk;
                st.occupancyTarget = oc;
                StaffData.logActivity(me(), "Set the monthly targets: " + Ui.money(rv) + ", " + bk + " bookings, " + oc + "% occupancy");
                DataStore.save();
                refreshTargets();
                return;
            } catch (NumberFormatException ex) {
                Ui.message(this, "Please enter positive numbers. Occupancy must be between 1 and 100.");
            }
        }
    }

    // =================================================================
    // End-of-day report
    // =================================================================

    private List<String[]> reportLines() {
        LocalDate today = LocalDate.now();
        String t = today.toString();
        String paidToday = today.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
        int arrivals = 0, departures = 0, inHouse = 0, waiting = 0, paidCount = 0;
        double paid = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equalsIgnoreCase("Cancelled")) continue;
            if (t.equals(r.checkIn)) arrivals++;
            if (t.equals(r.checkOut)) departures++;
            if (r.status.equals("Checked In")) inHouse++;
            if (!r.approved && r.status.equals("Reserved")) waiting++;
            if (r.paidAt != null && r.paidAt.startsWith(paidToday) && r.payment > 0) {
                paid += r.payment;
                paidCount++;
            }
        }
        int rooms = HotelData.rooms.size();
        int occupied = HotelData.countRooms("Occupied");
        int onDuty = 0, onLeave = 0;
        LocalTime now = LocalTime.now();
        for (StaffData.Staff s : StaffData.TEAM) {
            String st = s.status(now);
            if (st.equals("On duty")) onDuty++;
            if (st.equals("On leave")) onLeave++;
        }
        int pendingOff = 0;
        for (StaffData.Absence a : StaffData.ABSENCES) if (a.status.equals("Pending")) pendingOff++;
        long openNotes = ManagerData.state.notes.stream().filter(n -> !n.done).count();
        List<String[]> lines = new ArrayList<>();
        lines.add(new String[]{"Arrivals today", String.valueOf(arrivals)});
        lines.add(new String[]{"Departures today", String.valueOf(departures)});
        lines.add(new String[]{"Guests in house", String.valueOf(inHouse)});
        lines.add(new String[]{"Rooms occupied", occupied + " of " + rooms + (rooms > 0 ? "  (" + Math.round(occupied * 100.0 / rooms) + "%)" : "")});
        lines.add(new String[]{"Available rooms", String.valueOf(HotelData.countRooms("Available"))});
        lines.add(new String[]{"Online payments today", paidCount + "  ·  " + Ui.money(paid)});
        lines.add(new String[]{"Bookings awaiting approval", String.valueOf(waiting)});
        lines.add(new String[]{"Staff on duty now", onDuty + " of " + StaffData.TEAM.size()});
        lines.add(new String[]{"Staff on leave", String.valueOf(onLeave)});
        lines.add(new String[]{"Time-off requests pending", String.valueOf(pendingOff)});
        lines.add(new String[]{"Open handover notes", String.valueOf(openNotes)});
        return lines;
    }

    private void refreshReport() {
        report.getChildren().clear();
        for (String[] l : reportLines()) {
            Label k = new Label(l[0]);
            k.getStyleClass().add("mg-r-key");
            Label v = new Label(l[1]);
            v.getStyleClass().add("mg-r-value");
            Region g = new Region();
            HBox.setHgrow(g, Priority.ALWAYS);
            HBox row = new HBox(8, k, g, v);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("mg-r-row");
            report.getChildren().add(row);
        }
    }

    private String reportText() {
        StringBuilder sb = new StringBuilder("End-of-day report · " + LocalDate.now().format(LONG) + "\n");
        for (String[] l : reportLines()) sb.append("• ").append(l[0]).append(": ").append(l[1]).append('\n');
        return sb.append("— ").append(me()).toString();
    }

    private void copyReport() {
        ClipboardContent c = new ClipboardContent();
        c.putString(reportText());
        Clipboard.getSystemClipboard().setContent(c);
        Ui.message(this, "The report is copied. Paste it anywhere.");
    }

    private void shareReport() {
        MessageStore.add("gc:office", me(), reportText(), LocalDateTime.now());
        DataStore.save();
        main.refreshMessageBadge();
        Ui.message(this, "Shared the report in the Management group chat.");
    }

    // =================================================================
    // Weekly roster
    // =================================================================

    private void refreshRoster() {
        roster.getChildren().clear();
        roster.getColumnConstraints().clear();
        LocalDate end = weekStart.plusDays(6);
        weekLabel.setText(weekStart.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) + " – "
                + end.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)));
        ColumnConstraints nameCol = new ColumnConstraints(190, 220, Double.MAX_VALUE);
        nameCol.setHgrow(Priority.ALWAYS);
        roster.getColumnConstraints().add(nameCol);
        for (int d = 0; d < 7; d++) {
            ColumnConstraints c = new ColumnConstraints(78, 96, Double.MAX_VALUE);
            c.setHgrow(Priority.ALWAYS);
            roster.getColumnConstraints().add(c);
        }
        LocalDate today = LocalDate.now();
        Label who = new Label("Team member");
        who.getStyleClass().add("mg-roster-head");
        roster.add(who, 0, 0);
        for (int d = 0; d < 7; d++) {
            LocalDate day = weekStart.plusDays(d);
            Label h = new Label(day.format(DAY));
            h.getStyleClass().add("mg-roster-head");
            if (day.equals(today)) h.getStyleClass().add("mg-today");
            h.setMaxWidth(Double.MAX_VALUE);
            h.setAlignment(Pos.CENTER);
            roster.add(h, d + 1, 0);
        }
        String q = rosterSearch.getText() == null ? "" : rosterSearch.getText().trim().toLowerCase(Locale.ROOT);
        int row = 1;
        int[] working = new int[7];
        for (StaffData.Staff s : StaffData.TEAM) {
            if (!q.isEmpty() && !(s.name() + " " + s.job()).toLowerCase(Locale.ROOT).contains(q)) continue;
            Label initials = new Label(s.initials());
            initials.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(s.name().hashCode() % 5));
            initials.setMinSize(30, 30);
            initials.setMaxSize(30, 30);
            initials.setAlignment(Pos.CENTER);
            Label n = new Label(s.name());
            n.getStyleClass().add("mg-roster-name");
            Label j = new Label(s.job());
            j.getStyleClass().add("summary-muted");
            HBox person = new HBox(10, initials, new VBox(0, n, j));
            person.setAlignment(Pos.CENTER_LEFT);
            roster.add(person, 0, row);
            for (int d = 0; d < 7; d++) {
                LocalDate day = weekStart.plusDays(d);
                String shift = ManagerData.shiftOn(s, day);
                if (!shift.equals("Off") && !shift.equals("Leave")) working[d]++;
                roster.add(shiftCell(s, day, shift), d + 1, row);
            }
            row++;
        }
        if (row == 1) {
            Label none = new Label("Nobody matches “" + rosterSearch.getText().trim() + "”.");
            none.getStyleClass().add("summary-muted");
            roster.add(none, 0, 1, 8, 1);
            return;
        }
        Label total = new Label("Working");
        total.getStyleClass().add("mg-roster-head");
        roster.add(total, 0, row);
        for (int d = 0; d < 7; d++) {
            Label c = new Label(working[d] + " people");
            c.getStyleClass().add("mg-roster-count");
            c.setMaxWidth(Double.MAX_VALUE);
            c.setAlignment(Pos.CENTER);
            roster.add(c, d + 1, row);
        }
    }

    private Node shiftCell(StaffData.Staff s, LocalDate day, String shift) {
        if (MessageStore.isAdmin(s.name())) {   // the administrator's shifts can't be changed by a manager
            Label fixed = new Label(shift);
            fixed.getStyleClass().addAll("mg-shift-fixed", "mg-" + shift.toLowerCase(Locale.ROOT));
            fixed.setMaxWidth(Double.MAX_VALUE);
            fixed.setAlignment(Pos.CENTER);
            fixed.setTooltip(new Tooltip("Only the administrator can change the administrator's shifts."));
            return fixed;
        }
        MenuButton cell = new MenuButton(shift + (ManagerData.changed(s, day) ? " •" : ""));
        cell.getStyleClass().addAll("mg-shift", "mg-" + shift.toLowerCase(Locale.ROOT));
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setId("roster-" + s.name().toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + day);
        String when = day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH));
        for (String option : ManagerData.SHIFTS) {
            if (option.equals(shift)) continue;
            MenuItem item = new MenuItem(option.equals("Off") ? "Day off" : option + " shift");
            item.setOnAction(e -> {
                ManagerData.setShift(s, day, option);
                StaffData.logActivity(me(), "Roster: " + s.name() + " on " + when + " → " + (option.equals("Off") ? "day off" : option + " shift"));
                DataStore.save();
                refreshRoster();
                refreshReport();
            });
            cell.getItems().add(item);
        }
        if (ManagerData.changed(s, day)) {
            MenuItem back = new MenuItem("Back to usual");
            back.setOnAction(e -> {
                ManagerData.setShift(s, day, null);
                StaffData.logActivity(me(), "Roster: " + s.name() + " on " + when + " back to the usual shift");
                DataStore.save();
                refreshRoster();
            });
            cell.getItems().addAll(new SeparatorMenuItem(), back);
        }
        cell.setTooltip(new Tooltip(s.name() + " · " + when + ": " + shift));
        return cell;
    }

    private static Node legendDot(String text, String style) {
        Region dot = new Region();
        dot.getStyleClass().addAll("mg-dot", style);
        dot.setMinSize(10, 10);
        dot.setMaxSize(10, 10);
        Label l = new Label(text);
        l.getStyleClass().add("summary-muted");
        HBox box = new HBox(6, dot, l);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    // =================================================================
    // Handover notes
    // =================================================================

    private void postNote() {
        String text = noteText.getText() == null ? "" : noteText.getText().trim();
        if (text.isEmpty()) {
            Ui.message(this, "Write the note first.");
            return;
        }
        ManagerData.addNote(me(), notePriority.getValue(), text);
        noteText.clear();
        notePriority.setValue("Normal");
        DataStore.save();
        refreshNotes();
        refreshReport();
    }

    private void refreshNotes() {
        notes.getChildren().clear();
        int shown = 0;
        for (ManagerData.Note n : ManagerData.state.notes) {
            if (n.done != showDone) continue;
            Label tag = new Label(n.priority);
            tag.getStyleClass().addAll("mg-tag", "mg-p-" + n.priority.toLowerCase(Locale.ROOT));
            Label meta = new Label(n.by + "  ·  " + n.at + (n.done ? "  ·  done by " + n.doneBy : ""));
            meta.getStyleClass().add("summary-muted");
            Region g = new Region();
            HBox.setHgrow(g, Priority.ALWAYS);
            Button toggle = new Button(n.done ? "Reopen" : "Mark done");
            toggle.getStyleClass().add(n.done ? "mg-btn" : "mg-btn-done");
            toggle.setMinWidth(Region.USE_PREF_SIZE);
            toggle.setOnAction(e -> {
                n.done = !n.done;
                n.doneBy = n.done ? me() : "";
                DataStore.save();
                refreshNotes();
                refreshReport();
            });
            HBox top = new HBox(8, tag, meta, g, toggle);
            top.setAlignment(Pos.CENTER_LEFT);
            Label text = new Label(n.text);
            text.setWrapText(true);
            text.getStyleClass().add("mg-note-text");
            VBox box = new VBox(6, top, text);
            box.getStyleClass().addAll("mg-note", "mg-note-" + n.priority.toLowerCase(Locale.ROOT));
            if (n.done) box.getStyleClass().add("mg-note-done");
            notes.getChildren().add(box);
            shown++;
        }
        if (shown == 0) {
            Label none = new Label(showDone ? "No finished notes yet." : "No open notes. The next shift is all set.");
            none.getStyleClass().add("summary-muted");
            none.setPadding(new Insets(6, 0, 0, 0));
            notes.getChildren().add(none);
        }
    }

    // =================================================================
    // Leave and day-off requests
    // =================================================================

    /** "Leave" for sick days, vacation and medical reasons; everything else is a day off. */
    private static String kindOf(StaffData.Absence a) {
        String r = a.reason == null ? "" : a.reason.toLowerCase(Locale.ROOT);
        return r.contains("leave") || r.contains("sick") || r.contains("medical") || r.contains("vacation") ? "Leave" : "Day off";
    }

    private void refreshRequests() {
        requests.getChildren().clear();
        filterChips.forEach((f, t) -> t.setSelected(f.equals(requestFilter)));
        LocalDate today = LocalDate.now();
        String todayText = today.toString();
        List<StaffData.Absence> list = new ArrayList<>(StaffData.ABSENCES);
        int waiting = 0, upcoming = 0;
        StaffData.Absence next = null;
        for (StaffData.Absence a : list) {
            if (a.status.equals("Pending")) waiting++;
            if (!a.status.equals("Declined") && a.date.compareTo(todayText) >= 0) {
                upcoming++;
                if (a.status.equals("Approved") && (next == null || a.date.compareTo(next.date) < 0)) next = a;
            }
        }
        requestsTitle.setText("Leave & day-off requests");
        waitingPill.setText(waiting == 0 ? "No requests waiting" : waiting + (waiting == 1 ? " request waiting" : " requests waiting"));
        waitingPill.getStyleClass().removeAll("mg-waiting-on");
        if (waiting > 0) waitingPill.getStyleClass().add("mg-waiting-on");
        upcomingPill.setText(upcoming == 0 ? "No upcoming days off"
                : upcoming + (upcoming == 1 ? " upcoming day off" : " upcoming days off")
                  + (next == null ? "" : "  \u00b7  next: " + next.staff.split(" ")[0] + ", " + shortDay(next.date)));

        // Upcoming: every request from today on (soonest first, any status except declined).
        // Waiting: soonest first. Approved / Declined / All: newest date first.
        boolean byDateAsc = requestFilter.equals("Upcoming") || requestFilter.equals("Waiting");
        list.sort((x, y) -> byDateAsc ? x.date.compareTo(y.date) : y.date.compareTo(x.date));
        int shown = 0, total = 0;
        String lastDay = null;
        List<StaffData.Absence> shownList = new ArrayList<>();
        for (StaffData.Absence a : list) {
            boolean match = switch (requestFilter) {
                case "Upcoming" -> !a.status.equals("Declined") && a.date.compareTo(todayText) >= 0;
                case "Waiting" -> a.status.equals("Pending");
                case "Approved" -> a.status.equals("Approved");
                case "Declined" -> a.status.equals("Declined");
                default -> true;
            };
            if (!match) continue;
            total++;
            if (shown >= 5) continue;   // the list shows 5; the rest are in History
            if (byDateAsc && !a.date.equals(lastDay)) {   // a heading for each day: Today, Tomorrow, Wed 9 Dec...
                lastDay = a.date;
                Label h = new Label(dayHeading(a.date));
                h.getStyleClass().add("mg-day-heading");
                requests.getChildren().add(h);
            }
            requests.getChildren().add(requestRow(a));
            shownList.add(a);
            shown++;
        }
        // History: every other request (past days, older decisions, and anything beyond the first 5).
        List<StaffData.Absence> history = new ArrayList<>(StaffData.ABSENCES);
        history.removeAll(shownList);
        history.sort((x, y) -> y.date.compareTo(x.date));
        if (!history.isEmpty()) {
            Button hist = button("History (" + history.size() + ")", "record-history", () -> showRequestHistory(history));
            hist.setId("manager-requests-history");
            HBox bar = new HBox(hist);
            bar.setAlignment(Pos.CENTER);
            bar.setPadding(new Insets(4, 0, 0, 0));
            requests.getChildren().add(bar);
        }
        if (shown == 0) {
            Label none = new Label(switch (requestFilter) {
                case "Upcoming" -> "Nobody has asked for time off from today on.";
                case "Waiting" -> "Nothing to decide. All requests are answered.";
                default -> "No " + requestFilter.toLowerCase(Locale.ROOT) + " requests.";
            });
            none.getStyleClass().add("summary-muted");
            none.setPadding(new Insets(4, 0, 0, 0));
            requests.getChildren().add(none);
        }
    }

    /** All other leave and day-off requests, newest date first, with search and status chips. */
    private void showRequestHistory(List<StaffData.Absence> history) {
        VBox rows = new VBox(8);
        TextField search = new TextField();
        search.setPromptText("Search name, reason or date");
        String[] status = {"All"};
        HBox chips = new HBox(6);
        ToggleGroup tg = new ToggleGroup();
        Runnable[] fill = new Runnable[1];
        for (String f : new String[]{"All", "Pending", "Approved", "Declined"}) {
            ToggleButton t = new ToggleButton(f.equals("Pending") ? "Waiting" : f);
            t.setToggleGroup(tg);
            t.getStyleClass().add("mg-chip");
            t.setMinWidth(Region.USE_PREF_SIZE);
            t.setSelected(f.equals("All"));
            t.setOnAction(e -> { t.setSelected(true); status[0] = f; fill[0].run(); });
            chips.getChildren().add(t);
        }
        fill[0] = () -> {
            rows.getChildren().clear();
            String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
            for (StaffData.Absence a : history) {
                if (!status[0].equals("All") && !a.status.equals(status[0])) continue;
                String hay = (a.staff + " " + a.reason + " " + a.date + " " + shortDay(a.date) + " " + a.substitute).toLowerCase(Locale.ROOT);
                if (!q.isEmpty() && !hay.contains(q)) continue;
                rows.getChildren().add(requestRow(a));
            }
            if (rows.getChildren().isEmpty()) {
                Label none = new Label("Nothing here.");
                none.getStyleClass().add("summary-muted");
                rows.getChildren().add(none);
            }
        };
        search.textProperty().addListener((o, a, b) -> fill[0].run());
        fill[0].run();
        ScrollPane scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(460);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-scroll");
        Label hint = new Label(history.size() + " requests: past days, older decisions and anything beyond the 5 in the list.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        HBox tools = new HBox(10, chips, search);
        HBox.setHgrow(search, Priority.ALWAYS);
        tools.setAlignment(Pos.CENTER_LEFT);
        VBox content = new VBox(12, hint, tools, scroll);
        content.setPrefWidth(860);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Leave & day-off history");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
        refreshRequests();
    }

    private static String shortDay(String date) {
        try {
            return LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH));
        } catch (Exception ex) {
            return date;
        }
    }

    private static String dayHeading(String date) {
        try {
            LocalDate d = LocalDate.parse(date);
            long days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), d);
            String when = d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH));
            if (days == 0) return "TODAY  \u00b7  " + when.toUpperCase(Locale.ROOT);
            if (days == 1) return "TOMORROW  \u00b7  " + when.toUpperCase(Locale.ROOT);
            if (days > 1 && days < 7) return "IN " + days + " DAYS  \u00b7  " + when.toUpperCase(Locale.ROOT);
            return when.toUpperCase(Locale.ROOT);
        } catch (Exception ex) {
            return date;
        }
    }

    private Node requestRow(StaffData.Absence a) {
        StaffData.Staff s = StaffData.find(a.staff);
        String[] parts = a.staff.split(" ");
        Label avatar = new Label(s != null ? s.initials()
                : (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        avatar.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(a.staff.hashCode() % 5));
        avatar.setMinSize(38, 38);
        avatar.setMaxSize(38, 38);
        avatar.setAlignment(Pos.CENTER);
        Label name = new Label(a.staff);
        name.getStyleClass().add("mg-roster-name");
        Label job = new Label(s != null ? s.job() + "  \u00b7  " + s.shift().label + " shift" : "");
        job.getStyleClass().add("summary-muted");
        VBox who = new VBox(1, name, job);
        who.setMinWidth(180);
        who.setPrefWidth(200);

        LocalDate day;
        try {
            day = LocalDate.parse(a.date);
        } catch (Exception ex) {
            day = null;
        }
        Label mon = new Label(day == null ? "" : day.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)).toUpperCase());
        mon.getStyleClass().add("mg-cal-month");
        Label dnum = new Label(day == null ? a.date : String.valueOf(day.getDayOfMonth()));
        dnum.getStyleClass().add("mg-cal-day");
        Label dow = new Label(day == null ? "" : day.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)));
        dow.getStyleClass().add("mg-cal-dow");
        VBox cal = new VBox(0, mon, dnum, dow);
        cal.setAlignment(Pos.CENTER);
        cal.getStyleClass().add("mg-cal");
        cal.setMinWidth(54);

        String kind = kindOf(a);
        Label kindTag = new Label(kind);
        kindTag.getStyleClass().addAll("mg-tag", kind.equals("Leave") ? "mg-kind-leave" : "mg-kind-off");
        Label reason = new Label(a.reason);
        reason.getStyleClass().add("mg-note-text");
        HBox top = new HBox(8, kindTag, reason);
        top.setAlignment(Pos.CENTER_LEFT);
        String when = "";
        if (day != null) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), day);
            when = days == 0 ? "today" : days == 1 ? "tomorrow" : days > 1 ? "in " + days + " days"
                    : days == -1 ? "yesterday" : -days + " days ago";
        }
        Label cover = new Label((a.substitute.isBlank() ? "No substitute yet" : "Covered by " + a.substitute)
                + (when.isEmpty() ? "" : "  \u00b7  " + when));
        cover.getStyleClass().add("summary-muted");
        VBox detail = new VBox(4, top, cover);
        HBox.setHgrow(detail, Priority.ALWAYS);
        detail.setMaxWidth(Double.MAX_VALUE);

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMinWidth(Region.USE_PREF_SIZE);
        if (a.staff.equalsIgnoreCase(me()) || MessageStore.isAdmin(a.staff)) {
            // Your own request (or the admin's): only the administrator decides it.
            Label own = new Label(a.status.equals("Pending") ? "Waiting for admin" : a.status);
            own.getStyleClass().addAll("mg-tag", a.status.equals("Pending") ? "mg-p-important"
                    : a.status.equals("Approved") ? "mg-tag-good" : "mg-tag-bad");
            own.setTooltip(new Tooltip("Only the administrator can decide this request."));
            own.setMinWidth(Region.USE_PREF_SIZE);
            actions.getChildren().add(own);
        } else if (a.status.equals("Pending")) {
            Button decline = button("Decline", "mg-btn-decline", () -> decide(a, "Declined"));
            Button approve = button("Approve", "mg-btn-primary", () -> decide(a, "Approved"));
            decline.setId("manager-decline-" + a.staff.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + a.date);
            approve.setId("manager-approve-" + a.staff.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + a.date);
            actions.getChildren().addAll(decline, approve);
        } else {
            MenuButton status = new MenuButton(a.status);
            status.getStyleClass().addAll("status-badge", "status-menu", a.status.equals("Approved") ? "status-green" : "status-red");
            status.setTooltip(new Tooltip("Click to change this decision"));
            for (String option : new String[]{"Approved", "Declined", "Pending"}) {
                if (option.equals(a.status)) continue;
                MenuItem item = new MenuItem(option.equals("Approved") ? "Approve" : option.equals("Declined") ? "Decline" : "Back to pending");
                item.setOnAction(e -> decide(a, option));
                status.getItems().add(item);
            }
            status.setMinWidth(Region.USE_PREF_SIZE);
            actions.getChildren().add(status);
        }
        HBox row = new HBox(14, cal, avatar, who, detail, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().addAll("mg-request", a.status.equals("Pending") ? "mg-request-waiting" : "mg-request-done");
        return row;
    }

    /** Approve, decline or reopen a request. The staff member gets a message, and it goes in the record. */
    private void decide(StaffData.Absence a, String status) {
        String from = me();
        a.changeStatus(status, from);   // also adds a line to the request's permanent record
        String day;
        try {
            day = LocalDate.parse(a.date).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH));
        } catch (Exception ex) {
            day = a.date;
        }
        String what = kindOf(a).equals("Leave") ? "leave" : "day off";
        if (!status.equals("Pending")) {
            MessageStore.add(MessageStore.dm(from, a.staff), from, status.equals("Approved")
                    ? "Your " + what + " on " + day + " is approved." + (a.substitute.isBlank() ? "" : " " + a.substitute + " will cover your shift.")
                    : "Sorry, your " + what + " on " + day + " was declined. Please talk to me if you need to.", LocalDateTime.now());
        }
        StaffData.logActivity(from, (status.equals("Approved") ? "Approved " : status.equals("Declined") ? "Declined " : "Put back to pending: ")
                + a.staff + "'s " + what + " on " + day);
        DataStore.save();
        main.refreshMessageBadge();
        refreshData();
        if (!status.equals("Pending")) {
            Ui.message(this, status.equals("Approved")
                    ? "Approved: " + a.staff + " is off on " + day + ". The roster shows it, and they got a message."
                    : "Declined: " + a.staff + "'s request for " + day + ". They got a message.");
        }
    }

    // =================================================================
    // Pieces
    // =================================================================

    private static VBox card(String title, String sub, Node tools, Node body) {
        Label t = new Label(title);
        t.getStyleClass().add("step-title");
        Label s = new Label(sub);
        s.getStyleClass().add("summary-muted");
        s.setWrapText(true);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox head = new HBox(12, new VBox(2, t, s), g, tools);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(16, head, body);
        card.getStyleClass().addAll("apple-card", "mg-card");
        return card;
    }

    private static Button button(String text, String style, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add(style);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> action.run());
        return b;
    }
}
