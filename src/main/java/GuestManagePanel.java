import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.net.URL;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * History: every booking made by the signed-in customer, newest first, each with its room,
 * dates, price, status and receipt. Select a booking to change dates, add nights or cancel.
 * Bookings made at the front desk can be added with the reservation number and email.
 */
public class GuestManagePanel extends VBox {
    private final Main main;
    private HotelData.Reservation current;
    private final VBox list = new VBox(14);
    private final Label feedback = new Label();
    private final Label selectedLabel = new Label("Select a booking above to change it.");
    private final Button edit;
    private final Button extend;
    private final Button cancel;
    private final Button receipt;
    private final Label statBookings = new Label("0");
    private final Label statUpcoming = new Label("0");
    private final Label statNights = new Label("0");
    private final Label statSpent = new Label(Ui.money(0));
    /** Front-desk bookings the customer looked up during this session. */
    private final Set<Integer> linked = new LinkedHashSet<>();

    public GuestManagePanel(Main main) {
        this.main = main;
        getStyleClass().add("apple-page");
        setSpacing(22);

        Node header = buildHero();

        list.setId("history-list");

        // ---------- Actions for the selected booking ----------
        selectedLabel.getStyleClass().add("summary-muted");
        edit = Ui.button("Update dates", "guest-edit", false, this::updateDates);
        extend = Ui.button("Request extra nights", "guest-extend", false, this::extendStay);
        cancel = Ui.button("Cancel booking", "guest-cancel", false, this::cancelBooking);
        receipt = Ui.button("View receipt", "guest-receipt", false, () -> {
            if (current != null) Receipt.showDialog(this, current);
        });
        for (Button b : List.of(edit, extend, receipt)) b.getStyleClass().add("pill-outline");
        cancel.getStyleClass().add("pill-danger");
        HBox actions = new HBox(10, edit, extend, receipt, cancel);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox actionCard = new VBox(10, sectionTitle("Change a booking"), selectedLabel, actions);
        actionCard.getStyleClass().add("apple-card");

        // ---------- Find a front-desk booking ----------
        TextField reference = new TextField();
        TextField email = new TextField();
        reference.setId("lookup-reference");
        email.setId("lookup-email");
        reference.setPromptText("e.g. 1001");
        email.setPromptText("Email used for the booking");
        VBox refBox = labelled("Reservation number", reference);
        VBox mailBox = labelled("Email address", email);
        HBox.setHgrow(mailBox, Priority.ALWAYS);
        refBox.setPrefWidth(180);
        Button find = Ui.button("Add to history", "find-booking", false, () -> findBooking(reference, email));
        find.getStyleClass().add("pill-primary-small");
        VBox findButtonBox = new VBox(find);
        findButtonBox.setAlignment(Pos.BOTTOM_LEFT);
        HBox findRow = new HBox(12, refBox, mailBox, findButtonBox);
        findRow.setAlignment(Pos.BOTTOM_LEFT);
        feedback.setId("lookup-feedback");
        feedback.setWrapText(true);
        feedback.setMinHeight(USE_PREF_SIZE);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        Label findHint = new Label("Booked at the front desk? Add it here with your reservation number and email.");
        findHint.getStyleClass().add("summary-muted");
        findHint.setWrapText(true);
        VBox findCard = new VBox(10, sectionTitle("Missing a booking?"), findHint, findRow, feedback);
        findCard.getStyleClass().add("apple-card");

        getChildren().addAll(header, list, actionCard, findCard);
        refreshData();
    }

    // =================================================================
    // Banner with moving lobby and stats
    // =================================================================

    private Node buildHero() {
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/login-bg-1.jpg");
        Region shade = new Region();
        shade.getStyleClass().add("history-hero-shade");
        shade.setMouseTransparent(true);

        Label eyebrow = new Label("HISTORY");
        eyebrow.getStyleClass().add("lobby-eyebrow");
        Label title = new Label("Your stays");
        title.getStyleClass().add("history-hero-title");
        Label sub = new Label("Every booking you've made, with its receipt. Select one to change or cancel it.");
        sub.getStyleClass().add("history-hero-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(460);
        VBox text = new VBox(6, eyebrow, title, sub);

        HBox stats = new HBox(8,
                stat(statBookings, "Bookings", "stat-bookings"),
                stat(statUpcoming, "Upcoming", "stat-upcoming"),
                stat(statNights, "Nights booked", "stat-nights"),
                stat(statSpent, "Total", "stat-total"));
        stats.setAlignment(Pos.CENTER_LEFT);

        VBox overlay = new VBox(18, text, stats);
        overlay.setPadding(new Insets(28, 30, 26, 30));
        overlay.setAlignment(Pos.BOTTOM_LEFT);

        StackPane hero = new StackPane(lobby, shade, overlay);
        hero.getStyleClass().add("history-hero");
        hero.setMinHeight(270);
        hero.setPrefHeight(270);
        hero.setMaxHeight(270);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(44);
        clip.setArcHeight(44);
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        hero.setClip(clip);
        return hero;
    }

    private static VBox stat(Label value, String caption, String id) {
        value.getStyleClass().add("stat-value");
        value.setId(id);
        Label label = new Label(caption);
        label.getStyleClass().add("stat-label");
        VBox box = new VBox(2, value, label);
        box.getStyleClass().add("stat-tile");
        box.setMinWidth(130);
        return box;
    }

    /** Numbers count up from zero for a little life. */
    private static void countUp(Label label, double target, boolean money) {
        javafx.beans.property.DoubleProperty v = new javafx.beans.property.SimpleDoubleProperty(0);
        v.addListener((obs, o, n) -> label.setText(money ? Ui.money(n.doubleValue()) : String.valueOf(Math.round(n.doubleValue()))));
        new Timeline(new KeyFrame(Duration.millis(900), new KeyValue(v, target, Interpolator.SPLINE(0.2, 0.8, 0.2, 1)))).play();
        label.setText(money ? Ui.money(0) : "0");
        if (target == 0) label.setText(money ? Ui.money(0) : "0");
    }

    private void updateStats(List<HotelData.Reservation> bookings) {
        int count = 0, upcoming = 0;
        long nights = 0;
        double spent = 0;
        LocalDate today = LocalDate.now();
        for (HotelData.Reservation r : bookings) {
            if (r.status.equals("Cancelled")) continue;
            count++;
            nights += Receipt.nights(r);
            spent += HotelData.getTotalBill(r.id);
            try {
                if (r.status.equals("Reserved") && !LocalDate.parse(r.checkIn).isBefore(today)) upcoming++;
            } catch (Exception ignored) {
                // unreadable date: not counted as upcoming
            }
        }
        countUp(statBookings, count, false);
        countUp(statUpcoming, upcoming, false);
        countUp(statNights, nights, false);
        countUp(statSpent, spent, true);
    }

    // =================================================================
    // List
    // =================================================================

    public void refreshData() {
        List<HotelData.Reservation> bookings = new ArrayList<>(HotelData.bookingsForAccount(main.getSignedInUser()));
        for (int id : linked) {
            HotelData.Reservation r = HotelData.findReservation(id);
            if (r != null && !bookings.contains(r)) bookings.add(r);
        }
        if (current != null) current = HotelData.findReservation(current.id);
        updateStats(bookings);
        list.getChildren().clear();

        if (bookings.isEmpty()) {
            Label title = new Label("No bookings yet");
            title.getStyleClass().add("summary-room");
            Label text = new Label("When you book a room, it shows up here with its receipt.");
            text.getStyleClass().add("summary-muted");
            Button go = new Button("Book a room ›");
            go.getStyleClass().add("pill-link");
            go.setOnAction(e -> main.showPage("Book"));
            VBox empty = new VBox(6, title, text, go);
            empty.setAlignment(Pos.CENTER);
            empty.getStyleClass().addAll("apple-card", "history-empty");
            list.getChildren().add(empty);
        } else {
            int i = 0;
            for (HotelData.Reservation r : bookings) {
                Node card = bookingCard(r);
                list.getChildren().add(card);
                card.setOpacity(0);
                card.setTranslateY(18);
                FadeTransition f = new FadeTransition(Duration.millis(350), card);
                f.setToValue(1);
                TranslateTransition t = new TranslateTransition(Duration.millis(450), card);
                t.setToY(0);
                t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
                ParallelTransition both = new ParallelTransition(f, t);
                both.setDelay(Duration.millis(60L * Math.min(i++, 8)));
                both.play();
            }
        }
        updateActions();
    }

    private Node bookingCard(HotelData.Reservation r) {
        HotelData.Room room = HotelData.findRoom(r.roomNumber);

        Region pic = new Region();
        URL url = room == null ? null : RoomDetailsDrawer.photoFor(room);
        if (url != null) {
            pic.setStyle("-fx-background-image: url('" + url.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center; -fx-background-repeat: no-repeat;");
        }
        pic.getStyleClass().add("drawer-photo");
        StackPane photo = new StackPane(pic);
        photo.setMinSize(150, 110);
        photo.setPrefSize(150, 110);
        photo.setMaxSize(150, 110);
        Rectangle clip = new Rectangle(150, 110);
        clip.setArcWidth(24);
        clip.setArcHeight(24);
        photo.setClip(clip);

        boolean pending = !r.approved && !r.status.equals("Cancelled");
        Label status = new Label(pending ? "Pending approval" : r.status);
        status.getStyleClass().addAll("history-status", pending ? "status-pending" : "status-" + r.status.toLowerCase().replace(' ', '-'));
        double balance = HotelData.getTotalBill(r.id) - r.payment;
        Label paid = new Label(balance <= 0 && r.payment > 0 ? "Paid" : "");
        paid.getStyleClass().addAll("history-status", "status-paid");
        paid.setVisible(!paid.getText().isEmpty());
        paid.setManaged(!paid.getText().isEmpty());
        Label ref = new Label("#" + r.id);
        ref.getStyleClass().add("summary-muted");
        HBox top = new HBox(8, status, paid, ref);
        top.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Room " + r.roomNumber + (room == null ? "" : "  ·  " + room.type));
        title.getStyleClass().add("summary-room");
        Label where = new Label(room == null ? "" : room.location());
        where.setGraphic(RoomDetailsDrawer.icon(RoomDetailsDrawer.ICON_BUILDING, "location-icon", 0.6));
        where.setGraphicTextGap(6);
        where.getStyleClass().add("room-location");
        long nights = Receipt.nights(r);
        Label dates = new Label(Receipt.day(r.checkIn) + "  →  " + Receipt.day(r.checkOut) + "   ·   "
                + nights + (nights == 1 ? " night" : " nights"));
        dates.getStyleClass().add("room-detail");
        VBox info = new VBox(4, top, title, where, dates);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label total = new Label(Ui.money(HotelData.getTotalBill(r.id)));
        total.getStyleClass().add("room-price");
        Label totalCaption = new Label("total");
        totalCaption.getStyleClass().add("room-per");
        Button receiptButton = new Button("Receipt");
        receiptButton.getStyleClass().add("pill-outline");
        receiptButton.setId("history-receipt-" + r.id);
        receiptButton.setText(r.approved && balance > 0 && !r.status.equals("Cancelled") ? "Receipt \u00b7 Pay" : "Receipt");
        receiptButton.setOnAction(e -> Receipt.showDialog(this, r));
        VBox right = new VBox(2, total, totalCaption, receiptButton);
        VBox.setMargin(receiptButton, new Insets(8, 0, 0, 0));
        right.setAlignment(Pos.CENTER_RIGHT);

        HBox card = new HBox(18, photo, info, right);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().addAll("apple-card", "history-card");
        if (current != null && current.id == r.id) card.getStyleClass().add("selected");
        card.setId("history-" + r.id);
        card.setOnMouseClicked(e -> {
            current = r;
            for (Node n : list.getChildren()) n.getStyleClass().remove("selected");
            card.getStyleClass().add("selected");
            updateActions();
        });
        ScaleTransition lift = new ScaleTransition(Duration.millis(200), card);
        card.setOnMouseEntered(e -> { lift.stop(); lift.setToX(1.01); lift.setToY(1.01); lift.playFromStart(); });
        card.setOnMouseExited(e -> { lift.stop(); lift.setToX(1); lift.setToY(1); lift.playFromStart(); });
        return card;
    }

    private void updateActions() {
        edit.setDisable(true);
        extend.setDisable(true);
        cancel.setDisable(true);
        receipt.setDisable(current == null);
        if (current == null) {
            selectedLabel.setText("Select a booking above to change it.");
            return;
        }
        selectedLabel.setText("Selected: reservation #" + current.id + " · Room " + current.roomNumber
                + " · " + current.status);
        boolean reserved = current.status.equals("Reserved");
        boolean checkedIn = current.status.equals("Checked In");
        edit.setDisable(!reserved);              // guests change dates only before arrival
        extend.setDisable(!(reserved || checkedIn));
        cancel.setDisable(!reserved);            // a guest already checked in goes through reception
    }

    // =================================================================
    // Find a front-desk booking
    // =================================================================

    private void findBooking(TextField reference, TextField email) {
        feedback.getStyleClass().setAll("form-error");
        String ref = reference.getText().trim();
        String mail = email.getText().trim();
        if (ref.isEmpty() || mail.isEmpty()) {
            feedback.setText("Enter both your reservation number and your email address.");
            return;
        }
        int id;
        try {
            id = Integer.parseInt(ref);
        } catch (NumberFormatException ex) {
            feedback.setText("The reservation number is a number, such as 1001.");
            return;
        }
        // One message for both mistakes, so nobody can guess which part was wrong
        HotelData.Reservation found = HotelData.lookupBooking(id, mail);
        if (found == null) {
            feedback.setText("No booking found for that reservation number and email.");
            return;
        }
        linked.add(found.id);
        current = found;
        feedback.getStyleClass().setAll("success-note");
        feedback.setText("Booking #" + found.id + " added to your history.");
        reference.clear();
        email.clear();
        refreshData();
        main.sideNote("Found it! Booking #" + found.id + " is now in your history.");
    }

    // =================================================================
    // Changes (same rules as before)
    // =================================================================

    private void updateDates() {
        if (current == null) return;
        HotelData.Reservation r = current;
        LocalDate oldIn = LocalDate.parse(r.checkIn);
        LocalDate oldOut = LocalDate.parse(r.checkOut);
        double rate = Receipt.rate(r);

        DatePicker in = new DatePicker(oldIn);
        in.setId("guest-edit-arrival");
        DatePicker out = new DatePicker(oldOut);
        out.setId("guest-edit-departure");
        for (DatePicker p : List.of(in, out)) p.setMaxWidth(Double.MAX_VALUE);
        in.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate d, boolean empty) {
                super.updateItem(d, empty);
                setDisable(empty || d.isBefore(LocalDate.now()));
            }
        });
        out.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate d, boolean empty) {
                super.updateItem(d, empty);
                LocalDate base = in.getValue() == null ? LocalDate.now() : in.getValue();
                setDisable(empty || !d.isAfter(base));
            }
        });
        VBox inBox = labelled("Check-in", in);
        VBox outBox = labelled("Check-out", out);
        HBox.setHgrow(inBox, Priority.ALWAYS);
        HBox.setHgrow(outBox, Priority.ALWAYS);
        HBox dates = new HBox(12, inBox, outBox);

        Label preview = new Label();
        preview.getStyleClass().add("sheet-preview");
        preview.setWrapText(true);
        Runnable updatePreview = () -> {
            LocalDate a = in.getValue(), b = out.getValue();
            if (a == null || b == null || !b.isAfter(a)) {
                preview.setText("Choose a check-out after your check-in.");
                return;
            }
            long nights = java.time.temporal.ChronoUnit.DAYS.between(a, b);
            long oldNights = Receipt.nights(r);
            preview.setText(nights + (nights == 1 ? " night" : " nights") + "  \u00b7  " + Ui.money(rate * nights)
                    + "   (was " + oldNights + (oldNights == 1 ? " night" : " nights") + ", " + Ui.money(rate * oldNights) + ")");
        };
        in.valueProperty().addListener((obs, o, n) -> updatePreview.run());
        out.valueProperty().addListener((obs, o, n) -> updatePreview.run());
        updatePreview.run();
        Label error = sheetError();

        Dialog<ButtonType> sheet = sheet("Change your dates",
                "Reservation #" + r.id + "  \u00b7  Room " + r.roomNumber, new VBox(14, dates, preview, error), "Save new dates");
        guard(sheet, error, () -> {
            LocalDate newIn = in.getValue(), newOut = out.getValue();
            if (newIn == null || newOut == null) return "Please choose both dates.";
            if (newIn.equals(oldIn) && newOut.equals(oldOut)) return "Those are your current dates.";
            return HotelData.changeDates(r.id, newIn, newOut);   // null when it worked
        });
        if (sheet.showAndWait().filter(bt -> bt.getButtonData() == ButtonBar.ButtonData.OK_DONE).isEmpty()) return;
        DataStore.save();
        refreshData();
        Ui.message(this, "Your new dates are saved.");
    }

    private void extendStay() {
        if (current == null) return;
        HotelData.Reservation r = current;
        LocalDate oldOut = LocalDate.parse(r.checkOut);
        double rate = Receipt.rate(r);
        int[] extra = {1};

        // Dates: current check-out  ->  new check-out, as two little calendar cards
        VBox newDate = new VBox();
        HBox dates = new HBox(14);
        dates.setAlignment(Pos.CENTER);
        dates.getStyleClass().add("extend-dates");
        Label arrow = new Label("\u2192");
        arrow.getStyleClass().add("extend-arrow");

        // Stepper: big number in the middle, round - and + buttons
        Button minus = new Button("\u2212");
        Button plus = new Button("+");
        minus.getStyleClass().addAll("stepper-button", "extend-step");
        plus.getStyleClass().addAll("stepper-button", "extend-step");
        minus.setId("extend-minus");
        plus.setId("extend-plus");
        Label number = new Label();
        number.getStyleClass().add("extend-number");
        Label unit = new Label();
        unit.getStyleClass().add("extend-unit");
        VBox middle = new VBox(0, number, unit);
        middle.setAlignment(Pos.CENTER);
        middle.setMinWidth(110);
        HBox stepper = new HBox(22, minus, middle, plus);
        stepper.setAlignment(Pos.CENTER);

        // Quick picks
        HBox quick = new HBox(8);
        quick.setAlignment(Pos.CENTER);
        List<ToggleButton> picks = new ArrayList<>();
        for (int n : new int[]{1, 2, 3, 5, 7}) {
            ToggleButton chip = new ToggleButton(n + (n == 1 ? " night" : " nights"));
            chip.getStyleClass().add("extend-chip");
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setUserData(n);
            picks.add(chip);
            quick.getChildren().add(chip);
        }

        // Price: rate x nights = extra cost
        Label calc = new Label();
        calc.getStyleClass().add("extend-calc");
        Label cost = new Label();
        cost.getStyleClass().add("extend-cost");
        Label costCaption = new Label("Extra cost");
        costCaption.getStyleClass().add("extend-cost-caption");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox totalRow = new HBox(8, new VBox(2, costCaption, calc), gap, cost);
        totalRow.setAlignment(Pos.CENTER_LEFT);
        totalRow.getStyleClass().add("extend-total");
        Label note = new Label("Paid the same way as your booking. The front desk is told right away.");
        note.getStyleClass().add("sheet-sub");
        note.setWrapText(true);

        Label error = sheetError();
        Dialog<ButtonType> sheet = sheet("Stay a little longer",
                "Reservation #" + r.id + "  \u00b7  Room " + r.roomNumber,
                new VBox(16, dates, new VBox(12, stepper, quick), totalRow, note, error), "Add nights");
        Button ok = (Button) sheet.getDialogPane().lookupButton(sheet.getDialogPane().getButtonTypes().get(1));

        Runnable refresh = () -> {
            int n = extra[0];
            LocalDate out = oldOut.plusDays(n);
            dates.getChildren().setAll(calendarCard("Check-out now", oldOut, false), arrow, calendarCard("New check-out", out, true));
            number.setText(String.valueOf(n));
            unit.setText(n == 1 ? "extra night" : "extra nights");
            minus.setDisable(n <= 1);
            plus.setDisable(n >= 14);
            for (ToggleButton chip : picks) chip.setSelected((int) chip.getUserData() == n);
            calc.setText(Ui.money(rate) + " \u00d7 " + n + (n == 1 ? " night" : " nights"));
            cost.setText("+" + Ui.money(rate * n));
            ok.setText("Add " + n + (n == 1 ? " night" : " nights") + "  \u00b7  " + Ui.money(rate * n));
            ScaleTransition pop = new ScaleTransition(Duration.millis(140), number);
            pop.setFromX(0.85);
            pop.setFromY(0.85);
            pop.setToX(1);
            pop.setToY(1);
            pop.play();
        };
        minus.setOnAction(e -> { extra[0]--; refresh.run(); });
        plus.setOnAction(e -> { extra[0]++; refresh.run(); });
        for (ToggleButton chip : picks) chip.setOnAction(e -> { extra[0] = (int) chip.getUserData(); refresh.run(); });
        refresh.run();

        guard(sheet, error, () -> HotelData.extendStay(r.id, oldOut.plusDays(extra[0])));
        if (sheet.showAndWait().filter(bt -> bt.getButtonData() == ButtonBar.ButtonData.OK_DONE).isEmpty()) return;
        DataStore.save();
        refreshData();
        Ui.message(this, "Done! " + extra[0] + (extra[0] == 1 ? " night was" : " nights were") + " added to your stay.");
    }

    /** A small calendar card: caption, month, big day number, weekday. */
    private static VBox calendarCard(String caption, LocalDate date, boolean highlight) {
        java.time.format.DateTimeFormatter month = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.ENGLISH);
        java.time.format.DateTimeFormatter weekday = java.time.format.DateTimeFormatter.ofPattern("EEEE", java.util.Locale.ENGLISH);
        Label cap = new Label(caption);
        cap.getStyleClass().add("cal-caption");
        Label m = new Label(date.format(month).toUpperCase());
        m.getStyleClass().add("cal-month");
        Label d = new Label(String.valueOf(date.getDayOfMonth()));
        d.getStyleClass().add("cal-day");
        Label w = new Label(date.format(weekday));
        w.getStyleClass().add("cal-weekday");
        VBox face = new VBox(0, m, d, w);
        face.setAlignment(Pos.CENTER);
        face.getStyleClass().addAll("cal-card", highlight ? "cal-new" : "cal-old");
        VBox box = new VBox(6, cap, face);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private void cancelBooking() {
        if (current == null) return;
        HotelData.Reservation r = current;
        Label what = new Label("Room " + r.roomNumber + "  \u00b7  " + Receipt.day(r.checkIn) + "  \u2192  " + Receipt.day(r.checkOut));
        what.getStyleClass().add("sheet-line");
        Label warn = new Label("This can't be undone. No refund is processed online \u2014 talk to the front desk about any payment.");
        warn.getStyleClass().add("sheet-sub");
        warn.setWrapText(true);
        Label error = sheetError();
        Dialog<ButtonType> sheet = sheet("Cancel this booking?", "Reservation #" + r.id, new VBox(12, what, warn, error),
                "Cancel booking");
        Node ok = sheet.getDialogPane().lookupButton(sheet.getDialogPane().getButtonTypes().get(1));
        if (ok != null) ok.getStyleClass().add("danger");
        guard(sheet, error, () -> HotelData.updateReservationStatus(r.id, "Cancelled")
                ? null : "Could not cancel the booking. Please contact reception.");
        if (sheet.showAndWait().filter(bt -> bt.getButtonData() == ButtonBar.ButtonData.OK_DONE).isEmpty()) return;
        DataStore.save();
        refreshData();
        Ui.message(this, "Your booking has been cancelled.");
    }

    // ---------- Apple-style "sheet" dialogs ----------

    private Dialog<ButtonType> sheet(String title, String subtitle, Node body, String okText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("sheet");
        Label heading = new Label(title);
        heading.getStyleClass().add("sheet-title");
        Label sub = new Label(subtitle);
        sub.getStyleClass().add("sheet-sub");
        VBox content = new VBox(18, new VBox(4, heading, sub), body);
        content.setPrefWidth(460);
        dialog.getDialogPane().setContent(content);
        ButtonType keep = new ButtonType("Not now", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(keep, ok);
        return dialog;
    }

    /** Runs {@code action} when OK is pressed; if it returns an error message, show it and keep the sheet open. */
    private static void guard(Dialog<ButtonType> dialog, Label error, java.util.function.Supplier<String> action) {
        ButtonType ok = dialog.getDialogPane().getButtonTypes().get(1);
        Node button = dialog.getDialogPane().lookupButton(ok);
        button.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String problem = action.get();
            if (problem != null) {
                error.setText(problem);
                ev.consume();
                TranslateTransition shake = new TranslateTransition(Duration.millis(55), error);
                shake.setFromX(0);
                shake.setByX(6);
                shake.setAutoReverse(true);
                shake.setCycleCount(6);
                shake.play();
            }
        });
    }

    private static Label sheetError() {
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());
        return error;
    }

    // ---------- helpers ----------

    private static Label sectionTitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("step-title");
        return l;
    }

    private static VBox labelled(String caption, Node control) {
        Label label = new Label(caption);
        label.getStyleClass().add("field-label");
        return new VBox(6, label, control);
    }
}
