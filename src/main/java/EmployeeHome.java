import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * "My work" page for an employee (demo login: staff / staff123): today's shift, this week's
 * schedule, pay for the current and past periods, and absences with substitutes. They can
 * ask for time off and suggest who covers their shift; the administrator approves it.
 */
public class EmployeeHome extends VBox {
    private final Main main;
    private final StaffData.Staff me;
    private final VBox week = new VBox(4);
    private final VBox pay = new VBox(8);
    private final VBox absences = new VBox(6);
    private final Label statusBadge = new Label();
    private final Label shiftLine = new Label();
    private final Label nextPay = new Label();
    private final Label absentCount = new Label();
    private final Label workedCount = new Label();
    private final Label pendingCount = new Label();
    private int weekOffset = 0;                 // 0 = this week, 1 = next week, ...
    private final Label weekLabel = new Label();
    private final VBox upcoming = new VBox(6);

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);

    public EmployeeHome(Main main) {
        this.main = main;
        StaffData.Staff found = StaffData.forAccount(main.getSignedInUser());
        me = found != null ? found : StaffData.find("Lea Tan");
        getStyleClass().addAll("apple-page", "employee-home");
        setSpacing(14);
        setMaxWidth(1260);

        // ---------- Banner ----------
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/login-bg-1.jpg");
        Region shade = new Region();
        shade.getStyleClass().add("history-hero-shade");
        shade.setMouseTransparent(true);
        Label date = new Label(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)).toUpperCase());
        date.getStyleClass().add("lobby-eyebrow");
        int hour = LocalTime.now().getHour();
        Label hello = new Label((hour < 12 ? "Good morning, " : hour < 18 ? "Good afternoon, " : "Good evening, ")
                + me.name().split(" ")[0]);
        hello.getStyleClass().add("history-hero-title");
        Label job = new Label(me.job() + "  ·  " + me.shift().label + " shift");
        job.getStyleClass().add("history-hero-sub");
        statusBadge.getStyleClass().add("staff-status");
        shiftLine.getStyleClass().add("history-hero-sub");
        Label rate = new Label("Daily rate " + Ui.money(StaffData.dailyRate(me.job())));
        rate.getStyleClass().add("rate-chip");
        rate.setId("daily-rate");
        HBox statusRow = new HBox(10, statusBadge, shiftLine, rate);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        Button message = new Button("Open messages  ›");
        message.getStyleClass().add("hero-action");
        message.setOnAction(e -> main.showPage("Messages"));
        Button timeOff = new Button("Request time off  ›");
        timeOff.getStyleClass().add("hero-action");
        timeOff.setId("request-time-off");
        timeOff.setOnAction(e -> requestTimeOff());
        VBox overlay = new VBox(7, date, hello, job, statusRow);
        overlay.setPadding(new Insets(18, 24, 16, 24));
        overlay.setAlignment(Pos.CENTER_LEFT);
        StackPane heroImage = new StackPane(lobby, shade, overlay);
        heroImage.getStyleClass().add("history-hero");
        heroImage.setMinHeight(170);
        heroImage.setPrefHeight(170);
        heroImage.setMaxHeight(170);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(44);
        clip.setArcHeight(44);
        clip.widthProperty().bind(heroImage.widthProperty());
        clip.heightProperty().bind(heroImage.heightProperty());
        heroImage.setClip(clip);
        HBox actions = new HBox(10, message, timeOff);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(10, 16, 10, 16));
        actions.getStyleClass().add("dashboard-action-footer");
        VBox hero = new VBox(0, heroImage, actions);

        // ---------- Quick numbers ----------
        HBox tiles = new HBox(0,
                quick("Days worked this period", workedCount),
                quick("Absences this year", absentCount),
                quick("Next pay day", nextPay),
                quick("Requests waiting", pendingCount));
        tiles.getStyleClass().addAll("apple-card", "employee-metrics-strip");

        // ---------- Cards ----------
        Button prevWeek = new Button("\u2039");
        Button nextWeek = new Button("\u203a");
        prevWeek.getStyleClass().add("year-arrow");
        nextWeek.getStyleClass().add("year-arrow");
        prevWeek.setId("week-prev");
        nextWeek.setId("week-next");
        prevWeek.setOnAction(e -> { weekOffset--; refreshData(); });
        nextWeek.setOnAction(e -> { weekOffset++; refreshData(); });
        weekLabel.getStyleClass().add("summary-value");
        HBox weekNav = new HBox(8, prevWeek, weekLabel, nextWeek);
        weekNav.setAlignment(Pos.CENTER_LEFT);
        VBox weekCard = card("Schedule", "Your shifts, days off and approved time off", new VBox(10, weekNav, week));
        VBox payCard = card("Pay", "Sample payslip — rates and deductions are examples", pay);
        HBox.setHgrow(weekCard, Priority.ALWAYS);
        HBox.setHgrow(payCard, Priority.ALWAYS);
        weekCard.setPrefWidth(420);
        payCard.setPrefWidth(420);
        HBox row = new HBox(18, weekCard, payCard);

        Button request = new Button("Request time off");
        request.getStyleClass().add("pill-primary-small");
        request.setOnAction(e -> requestTimeOff());
        VBox absenceCard = card("Absences & substitutes", "Time off you asked for, and who covers your shift", absences);
        absenceCard.getChildren().add(1, request);
        absenceCard.getChildren().add(2, upcoming);

        getChildren().addAll(hero, tiles, row, absenceCard);
        refreshData();

        int i = 0;
        for (Node n : List.of(tiles, row, absenceCard)) {
            n.setOpacity(0);
            n.setTranslateY(16);
            FadeTransition f = new FadeTransition(Duration.millis(380), n);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(460), n);
            t.setToY(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
            ParallelTransition both = new ParallelTransition(f, t);
            both.setDelay(Duration.millis(120 + 80L * i++));
            both.play();
        }
    }

    // =================================================================
    // Data
    // =================================================================

    public void refreshData() {
        LocalTime now = LocalTime.now();
        LocalDate today = LocalDate.now();
        String status = StaffData.absentOn(me.name(), today) ? "Absent today" : me.status(now);
        statusBadge.setText(status);
        statusBadge.getStyleClass().setAll("staff-status",
                status.equals("On duty") ? "on" : status.equals("Off duty") ? "off" : "leave");
        boolean dayOff = today.getDayOfWeek() == StaffData.restDay(me);
        shiftLine.setText(dayOff ? "Today is your day off" : "Today " + me.shift().hours());

        // Week (Monday to Sunday), with arrows to move between weeks
        week.getChildren().clear();
        LocalDate monday = today.with(DayOfWeek.MONDAY).plusWeeks(weekOffset);
        weekLabel.setText((weekOffset == 0 ? "This week" : weekOffset == 1 ? "Next week" : weekOffset == -1 ? "Last week"
                : "Week of " + monday.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)))
                + "  \u00b7  " + monday.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) + " \u2013 "
                + monday.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)));
        for (int d = 0; d < 7; d++) {
            LocalDate day = monday.plusDays(d);
            week.getChildren().add(dayRow(day, day.equals(today)));
        }

        // Pay: current period + the three before it
        pay.getChildren().clear();
        StaffData.Payslip current = StaffData.payslip(me, today);
        pay.getChildren().add(payslipView(current));
        Label history = new Label("Previous pay days");
        history.getStyleClass().add("summary-section");
        pay.getChildren().add(history);
        LocalDate cursor = current.start().minusDays(1);
        for (int i = 0; i < 3; i++) {
            StaffData.Payslip past = StaffData.payslip(me, cursor);
            pay.getChildren().add(pastRow(past));
            cursor = past.start().minusDays(1);
        }
        workedCount.setText(String.valueOf(current.worked()));
        nextPay.setText(current.payDate().format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)));

        // Next approved days off
        upcoming.getChildren().clear();
        List<StaffData.Absence> next = new ArrayList<>();
        for (StaffData.Absence a : StaffData.absencesFor(me.name())) {
            if (a.status.equals("Approved") && !LocalDate.parse(a.date).isBefore(today)) next.add(a);
        }
        next.sort((x, y) -> x.date.compareTo(y.date));
        if (!next.isEmpty()) {
            Label head = new Label("Next time off");
            head.getStyleClass().add("summary-section");
            upcoming.getChildren().add(head);
            for (StaffData.Absence a : next) {
                LocalDate d = LocalDate.parse(a.date);
                long days = java.time.temporal.ChronoUnit.DAYS.between(today, d);
                Label chip = new Label(d.format(DAY) + "  \u00b7  " + (days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days")
                        + (a.substitute.isBlank() ? "" : "  \u00b7  " + a.substitute.split(" ")[0] + " covers"));
                chip.getStyleClass().add("upcoming-chip");
                upcoming.getChildren().add(chip);
            }
        }
        upcoming.setVisible(!next.isEmpty());
        upcoming.setManaged(!next.isEmpty());

        // Absences
        absences.getChildren().clear();
        List<StaffData.Absence> mine = StaffData.absencesFor(me.name());
        int thisYear = 0;
        for (StaffData.Absence a : mine) {
            if (a.date.startsWith(String.valueOf(today.getYear())) && a.status.equals("Approved")) thisYear++;
            absences.getChildren().add(absenceRow(a));
        }
        if (mine.isEmpty()) {
            Label none = new Label("No absences. Nice!");
            none.getStyleClass().add("summary-muted");
            absences.getChildren().add(none);
        }
        // Shifts I cover for others
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (a.substitute.equalsIgnoreCase(me.name()) && !a.status.equals("Declined")) {
                absences.getChildren().add(coverRow(a));
            }
        }
        absentCount.setText(String.valueOf(thisYear));
        int waiting = 0;
        for (StaffData.Absence a : mine) if (a.status.equals("Pending")) waiting++;
        pendingCount.setText(String.valueOf(waiting));
    }

    private Node dayRow(LocalDate day, boolean isToday) {
        Label name = new Label(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
        name.getStyleClass().add("week-day");
        name.setMinWidth(44);
        Label date = new Label(day.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)));
        date.getStyleClass().add("summary-muted");
        date.setMinWidth(56);
        String what;
        String tone;
        if (day.getDayOfWeek() == StaffData.restDay(me)) { what = "Day off"; tone = "off"; }
        else if (StaffData.absentOn(me.name(), day)) { what = "Day off (approved)"; tone = "leave"; }
        else if (requested(day, "Pending")) { what = "Day off requested \u00b7 waiting for approval"; tone = "pending"; }
        else if (requested(day, "Declined")) { what = me.shift().label + " shift  \u00b7  day off declined"; tone = "on"; }
        else { what = me.shift().label + " shift  ·  " + me.shift().hours(); tone = "on"; }
        // Covering for someone?
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (a.substitute.equalsIgnoreCase(me.name()) && a.status.equals("Approved") && a.date.equals(day.toString())) {
                what += "  +  covering for " + a.staff.split(" ")[0];
            }
        }
        Label shift = new Label(what);
        shift.getStyleClass().addAll("week-shift", tone);
        HBox.setHgrow(shift, Priority.ALWAYS);
        HBox row = new HBox(10, name, date, shift);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("week-row");
        if (isToday) row.getStyleClass().add("today");
        return row;
    }

    /** Did I ask for this day off (with this status)? */
    private boolean requested(LocalDate day, String status) {
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (a.staff.equalsIgnoreCase(me.name()) && a.status.equals(status) && a.date.equals(day.toString())) return true;
        }
        return false;
    }

    private Node payslipView(StaffData.Payslip p) {
        Label period = new Label((p.current() ? "This period" : "Period") + ":  " + p.start().format(DAY) + " – " + p.end().format(DAY));
        period.getStyleClass().add("summary-muted");
        Label net = new Label(Ui.money(p.net()));
        net.getStyleClass().add("pay-net");
        net.setId("pay-net");
        Label netCaption = new Label(p.current() ? "take-home so far" : "take-home");
        netCaption.getStyleClass().add("summary-muted");
        HBox netRow = new HBox(8, net, netCaption);
        netRow.setAlignment(Pos.BASELINE_LEFT);
        VBox lines = new VBox(4,
                line(p.worked() + " days × " + Ui.money(p.rate()), Ui.money(p.gross())),
                line("SSS", "− " + Ui.money(p.sss())),
                line("PhilHealth", "− " + Ui.money(p.philhealth())),
                line("Pag-IBIG", "− " + Ui.money(p.pagibig())));
        if (p.absent() > 0) lines.getChildren().add(line("Absent (unpaid)", p.absent() + (p.absent() == 1 ? " day" : " days")));
        Label payDay = new Label("Pay day: " + p.payDate().format(DAY));
        payDay.getStyleClass().add("summary-muted");
        VBox box = new VBox(6, period, netRow, lines, payDay);
        box.getStyleClass().add("payslip");
        return box;
    }

    private Node pastRow(StaffData.Payslip p) {
        Label when = new Label(p.start().format(DateTimeFormatter.ofPattern("d", Locale.ENGLISH)) + "–"
                + p.end().format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)));
        when.getStyleClass().add("summary-value");
        Label days = new Label(p.worked() + " days" + (p.absent() > 0 ? "  ·  " + p.absent() + " absent" : ""));
        days.getStyleClass().add("summary-muted");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        Label amount = new Label(Ui.money(p.net()));
        amount.getStyleClass().add("summary-value");
        Label paid = new Label("Paid");
        paid.getStyleClass().addAll("history-status", "status-paid");
        HBox row = new HBox(10, new VBox(1, when, days), g, amount, paid);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Node absenceRow(StaffData.Absence a) {
        Label date = new Label(LocalDate.parse(a.date).format(DAY));
        date.getStyleClass().add("summary-value");
        Label why = new Label(a.reason + (a.substitute.isBlank() ? "" : "  ·  covered by " + a.substitute));
        why.getStyleClass().add("summary-muted");
        why.setWrapText(true);
        VBox text = new VBox(1, date, why);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label status = new Label(a.status);
        status.getStyleClass().addAll("history-status",
                a.status.equals("Approved") ? "status-paid" : a.status.equals("Declined") ? "status-cancelled" : "status-pending");
        HBox row = new HBox(10, text, status);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("absence-row");
        return row;
    }

    private Node coverRow(StaffData.Absence a) {
        Label date = new Label(LocalDate.parse(a.date).format(DAY));
        date.getStyleClass().add("summary-value");
        Label why = new Label("You cover " + a.staff + "'s shift");
        why.getStyleClass().add("summary-muted");
        VBox text = new VBox(1, date, why);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label status = new Label("Substitute");
        status.getStyleClass().addAll("history-status", "status-checked-in");
        HBox row = new HBox(10, text, status);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("absence-row");
        return row;
    }

    // =================================================================
    // Request time off (with a substitute)
    // =================================================================

    private void requestTimeOff() {
        if (requestTimeOff(this, me)) refreshData();
    }

    /**
     * The "Request time off" form. Anyone on the team can use it (staff, receptionists, managers),
     * for any day from today on. Returns true when a request was sent.
     */
    static boolean requestTimeOff(Node owner, StaffData.Staff me) {
        if (me == null) return false;
        DatePicker date = new DatePicker(LocalDate.now().plusDays(1));
        date.setId("absence-date");
        date.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate d, boolean empty) {
                super.updateItem(d, empty);
                setDisable(empty || d.isBefore(LocalDate.now()));
            }
        });
        ComboBox<String> reason = new ComboBox<>();
        reason.getItems().addAll("Sick", "Family matter", "Personal errand", "Medical appointment", "Vacation leave", "Other");
        reason.setValue("Sick");
        reason.setId("absence-reason");
        ComboBox<String> sub = new ComboBox<>();
        List<String> coworkers = new ArrayList<>();
        for (StaffData.Staff s : StaffData.TEAM) {
            boolean sameKind = s.job().split(" ")[0].equalsIgnoreCase(me.job().split(" ")[0]);
            if (!s.name().equals(me.name()) && sameKind && !s.onLeave()) coworkers.add(s.name() + " — " + s.job());
        }
        sub.getItems().add("No one yet (let the admin choose)");
        sub.getItems().addAll(coworkers);
        sub.setValue(coworkers.isEmpty() ? sub.getItems().get(0) : coworkers.get(0));
        sub.setId("absence-substitute");
        for (Region r : List.of(date, reason, sub)) r.setMaxWidth(Double.MAX_VALUE);
        Label hint = new Label("Your manager approves the request. The substitute sees it on their own page.");
        hint.getStyleClass().add("sheet-sub");
        hint.setWrapText(true);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Request time off");
        Ui.prepareDialog(dialog, owner);
        Label title = new Label("Request time off");
        title.getStyleClass().add("sheet-title");
        VBox content = new VBox(12, title, labelled("Date", date), labelled("Reason", reason),
                labelled("Who can cover your shift?", sub), hint);
        content.setPrefWidth(440);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        ButtonType send = new ButtonType("Send request", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Not now", ButtonBar.ButtonData.CANCEL_CLOSE), send);
        if (dialog.showAndWait().filter(b -> b == send).isEmpty() || date.getValue() == null) return false;

        // Don't add the same day twice (unless the earlier request was declined).
        for (StaffData.Absence a : StaffData.ABSENCES) {
            if (a.staff.equalsIgnoreCase(me.name()) && a.date.equals(date.getValue().toString()) && !a.status.equals("Declined")) {
                Ui.message(owner, "You already asked for " + date.getValue().format(DAY) + " off (" + a.status.toLowerCase() + ").");
                return false;
            }
        }
        String substitute = sub.getValue() == null || sub.getValue().startsWith("No one") ? "" : sub.getValue().split(" — ")[0];
        StaffData.Absence request = new StaffData.Absence(me.name(), date.getValue().toString(), reason.getValue(), substitute, "Pending");
        request.addRecord(me.name(), "Requested" + (substitute.isBlank() ? "" : " (substitute: " + substitute + ")"));
        StaffData.ABSENCES.add(request);
        if (!substitute.isBlank()) {
            MessageStore.add(MessageStore.dm(me.name(), substitute), me.name(),
                    "Hi! Could you cover my " + me.shift().label.toLowerCase() + " shift on " + date.getValue().format(DAY)
                            + "? I've asked the manager for time off (" + reason.getValue().toLowerCase() + ").",
                    java.time.LocalDateTime.now());
        }
        DataStore.save();
        Ui.message(owner, "Request sent for " + date.getValue().format(DAY) + ". Your manager (or the admin) will approve or decline it, "
                + "and you'll get a message.");
        return true;
    }

    // ---------- helpers ----------

    private static VBox card(String title, String subtitle, Node content) {
        Label t = new Label(title);
        t.getStyleClass().add("step-title");
        Label s = new Label(subtitle);
        s.getStyleClass().add("summary-muted");
        VBox box = new VBox(12, new VBox(2, t, s), content);
        box.getStyleClass().add("apple-card");
        return box;
    }

    private static VBox quick(String caption, Label value) {
        value.getStyleClass().add("metric-value");
        value.setMinWidth(Region.USE_PREF_SIZE);
        Label c = new Label(caption);
        c.getStyleClass().add("metric-heading");
        VBox box = new VBox(0, value, c);
        box.getStyleClass().add("employee-metric");
        box.setMinWidth(180);
        return box;
    }

    private static HBox line(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("summary-label");
        Label v = new Label(value);
        v.getStyleClass().add("summary-value");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox row = new HBox(8, l, g, v);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static VBox labelled(String caption, Node control) {
        Label l = new Label(caption);
        l.getStyleClass().add("field-label");
        return new VBox(4, l, control);
    }
}
