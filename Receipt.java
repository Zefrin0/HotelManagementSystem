import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Booking receipt: an on-screen card, a plain-text version to save, and printing. */
public final class Receipt {
    private Receipt() { }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter ISSUED = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    static long nights(HotelData.Reservation r) {
        try {
            return Math.max(1, ChronoUnit.DAYS.between(LocalDate.parse(r.checkIn), LocalDate.parse(r.checkOut)));
        } catch (Exception ex) {
            return 1;
        }
    }

    static double rate(HotelData.Reservation r) {
        if (r.ratePerNight > 0) return r.ratePerNight;
        HotelData.Room room = HotelData.findRoom(r.roomNumber);
        return room == null ? 0 : room.rate;
    }

    static String day(String isoDate) {
        try {
            return LocalDate.parse(isoDate).format(DAY);
        } catch (Exception ex) {
            return isoDate;
        }
    }

    /** A receipt that rebuilds itself after a payment, so the new balance shows straight away. */
    static StackPane live(HotelData.Reservation r) {
        StackPane holder = new StackPane();
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> holder.getChildren().setAll(view(r, rebuild[0]));
        rebuild[0].run();
        holder.setMaxWidth(560);
        return holder;
    }

    /** The receipt as a card, without the payment options (used for printing). */
    static VBox view(HotelData.Reservation r) {
        return view(r, null);
    }

    static String approvalText(HotelData.Reservation r) {
        if (r.status.equals("Cancelled")) return "Cancelled";
        return r.approved ? r.status + " \u00b7 Approved" : "Pending approval";
    }

    /** The receipt as a card. With {@code onChange}, it also shows the payment options. */
    static VBox view(HotelData.Reservation r, Runnable onChange) {
        HotelData.Room room = HotelData.findRoom(r.roomNumber);
        long nights = nights(r);
        double rate = rate(r);
        double total = HotelData.getTotalBill(r.id);
        double balance = Math.max(0, total - r.payment);

        Label hotel = new Label("Senior Developers Hotel");
        hotel.getStyleClass().add("receipt-hotel");
        Label kind = new Label(r.approved ? "Booking receipt" : "Booking request");
        kind.getStyleClass().add("receipt-kind");
        Label ref = new Label("#" + r.id);
        ref.getStyleClass().add("receipt-ref");
        ref.setId("receipt-ref");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox top = new HBox(new VBox(2, hotel, kind), gap, ref);
        top.setAlignment(Pos.CENTER_LEFT);
        Label issued = new Label("Issued " + LocalDateTime.now().format(ISSUED) + "  ·  Status: " + r.status);
        issued.getStyleClass().add("receipt-muted");

        GridPane guest = grid();
        row(guest, 0, "Guest", r.guest);
        row(guest, 1, "Email", r.email == null || r.email.isBlank() ? "—" : r.email);
        row(guest, 2, "Phone", r.contact == null || r.contact.isBlank() ? "—" : r.contact);

        GridPane stay = grid();
        row(stay, 0, "Room", "Room " + r.roomNumber + (room == null ? "" : " · " + room.type));
        row(stay, 1, "Location", room == null ? "—" : room.location());
        row(stay, 2, "Check-in", day(r.checkIn) + "  (from 2:00 PM)");
        row(stay, 3, "Check-out", day(r.checkOut) + "  (until 12:00 PM)");
        row(stay, 4, "Length", nights + (nights == 1 ? " night" : " nights"));

        GridPane money = grid();
        row(money, 0, Ui.money(rate) + " × " + nights + (nights == 1 ? " night" : " nights"), Ui.money(rate * nights));
        int line = 1;
        if (r.fine > 0) row(money, line++, "Damage charges", Ui.money(r.fine));
        row(money, line++, "Paid", "− " + Ui.money(r.payment));
        Label totalLabel = new Label(balance <= 0 ? "Fully paid" : "Balance due");
        totalLabel.getStyleClass().add("receipt-total-label");
        Label totalValue = new Label(Ui.money(balance));
        totalValue.getStyleClass().add("receipt-total");
        totalValue.setId("receipt-total");
        Region g2 = new Region();
        HBox.setHgrow(g2, Priority.ALWAYS);
        HBox totalRow = new HBox(totalLabel, g2, totalValue);
        totalRow.setAlignment(Pos.BASELINE_LEFT);

        FlowPane perks = new FlowPane(6, 6);
        if (room != null) {
            for (String perk : room.perks()) {
                Label chip = new Label(perk);
                chip.setGraphic(RoomDetailsDrawer.icon(RoomDetailsDrawer.PERK_ICONS.get(perk), "perk-icon", 0.55));
                chip.setGraphicTextGap(4);
                chip.getStyleClass().add("receipt-perk");
                perks.getChildren().add(chip);
            }
        }

        Label thanks = new Label("Thank you for booking with us! Show this receipt or your reservation number at the front desk.");
        thanks.getStyleClass().add("receipt-muted");
        thanks.setWrapText(true);
        thanks.setMinHeight(Region.USE_PREF_SIZE);

        VBox card = new VBox(12, top, issued, dashed(), section("Guest"), guest, dashed(), section("Your stay"), stay,
                section("Included with your room"), perks);
        if (r.requests != null && !r.requests.isBlank()) {
            Label req = new Label(r.requests);
            req.getStyleClass().add("receipt-value");
            req.setWrapText(true);
            req.setMinHeight(Region.USE_PREF_SIZE);
            card.getChildren().addAll(section("Your requests"), req);
        }
        card.getChildren().addAll(dashed(), section("Payment"), money, totalRow);
        if (onChange != null && !r.status.equals("Cancelled")) {
            card.getChildren().add(PaymentOptions.build(r, balance, onChange));
        }
        card.getChildren().addAll(dashed(), thanks);
        card.getStyleClass().add("receipt-card");
        card.setPadding(new Insets(26, 28, 24, 28));
        card.setMaxWidth(560);
        return card;
    }

    /** Animated green tick shown above a fresh receipt. */
    static Node successTick() {
        Circle ring = new Circle(30);
        ring.getStyleClass().add("tick-ring");
        SVGPath tick = new SVGPath();
        tick.setContent("M9,16.2 L4.8,12 3.4,13.4 9,19 21,7 19.6,5.6 Z");
        tick.getStyleClass().add("tick-mark");
        tick.setScaleX(1.6);
        tick.setScaleY(1.6);
        StackPane box = new StackPane(ring, new Group(tick));
        box.setMaxSize(64, 64);
        box.setScaleX(0);
        box.setScaleY(0);
        ScaleTransition pop = new ScaleTransition(Duration.millis(520), box);
        pop.setToX(1);
        pop.setToY(1);
        pop.setInterpolator(Interpolator.SPLINE(0.3, 1.6, 0.5, 1));
        RotateTransition spin = new RotateTransition(Duration.millis(520), box);
        spin.setFromAngle(-90);
        spin.setToAngle(0);
        new ParallelTransition(pop, spin).play();
        return box;
    }

    /** Plain-text receipt for saving. */
    static String text(HotelData.Reservation r) {
        HotelData.Room room = HotelData.findRoom(r.roomNumber);
        long nights = nights(r);
        double rate = rate(r);
        double total = HotelData.getTotalBill(r.id);
        StringBuilder sb = new StringBuilder();
        String bar = "----------------------------------------------\n";
        sb.append("SENIOR DEVELOPERS HOTEL\nBooking receipt #").append(r.id).append('\n');
        sb.append("Issued: ").append(LocalDateTime.now().format(ISSUED)).append('\n');
        sb.append("Status: ").append(approvalText(r)).append('\n').append(bar);
        sb.append("Guest:      ").append(r.guest).append('\n');
        sb.append("Email:      ").append(r.email == null ? "" : r.email).append('\n');
        sb.append("Phone:      ").append(r.contact == null ? "" : r.contact).append('\n').append(bar);
        sb.append("Room:       ").append(r.roomNumber).append(room == null ? "" : " (" + room.type + ")").append('\n');
        if (room != null) sb.append("Location:   ").append(room.location().replace('·', '-')).append('\n');
        sb.append("Check-in:   ").append(day(r.checkIn)).append(" (from 2:00 PM)\n");
        sb.append("Check-out:  ").append(day(r.checkOut)).append(" (until 12:00 PM)\n");
        sb.append("Nights:     ").append(nights).append('\n').append(bar);
        if (r.requests != null && !r.requests.isBlank()) sb.append("Requests:   ").append(r.requests).append('\n').append(bar);
        if (room != null) {
            sb.append("Included:\n");
            for (String perk : room.perks()) sb.append("  - ").append(perk).append('\n');
            sb.append(bar);
        }
        sb.append(String.format("%-30s %s%n", Ui.money(rate) + " x " + nights + " nights", Ui.money(rate * nights)));
        if (r.fine > 0) sb.append(String.format("%-30s %s%n", "Damage charges", Ui.money(r.fine)));
        sb.append(String.format("%-30s %s%n", "Total", Ui.money(total)));
        sb.append(String.format("%-30s %s%n", "Paid", Ui.money(r.payment)));
        if (r.paymentMethod != null && !r.paymentMethod.isBlank()) {
            sb.append(String.format("%-30s %s%n", "Paid with", r.paymentMethod + " " + r.paidAt));
        }
        sb.append(String.format("%-30s %s%n", "Balance due", Ui.money(Math.max(0, total - r.payment))));
        sb.append(bar).append("Thank you for booking with us!\n");
        return sb.toString();
    }

    /** Ask where to save, then write the receipt as a .txt file. */
    static void save(Node owner, HotelData.Reservation r) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save receipt");
        chooser.setInitialFileName("receipt-" + r.id + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text file", "*.txt"));
        File file = chooser.showSaveDialog(owner.getScene() == null ? null : owner.getScene().getWindow());
        if (file == null) return;
        try {
            Files.writeString(file.toPath(), text(r), StandardCharsets.UTF_8);
            Ui.message(owner, "Receipt saved to " + file.getName() + ".");
        } catch (IOException ex) {
            Ui.message(owner, "Could not save the receipt: " + ex.getMessage());
        }
    }

    /** Send the receipt card to a printer (or "Print to PDF"). */
    static void print(Node owner, Node receipt) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            Ui.message(owner, "No printer is available on this computer.");
            return;
        }
        if (job.showPrintDialog(owner.getScene() == null ? null : owner.getScene().getWindow()) && job.printPage(receipt)) {
            job.endJob();
        }
    }

    /** Receipt in a pop-up window with Save and Print buttons (used by History). */
    static void showDialog(Node owner, HotelData.Reservation r) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Receipt #" + r.id);
        Ui.prepareDialog(dialog, owner);
        if (owner.getScene() != null && owner.getScene().getRoot() != null) {
            dialog.getDialogPane().getStyleClass().addAll(owner.getScene().getRoot().getStyleClass());
        }
        dialog.getDialogPane().getStyleClass().add("receipt-dialog");
        StackPane card = live(r);
        Button save = new Button("Save receipt");
        save.getStyleClass().add("pill-primary-small");
        save.setOnAction(e -> save(owner, r));
        Button print = new Button("Print");
        print.getStyleClass().add("pill-outline");
        print.setOnAction(e -> print(owner, card));
        HBox actions = new HBox(10, save, print);
        dialog.setOnHidden(e -> { if (owner instanceof GuestManagePanel history) history.refreshData(); });
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox content = new VBox(14, card, actions);
        ScrollPane scroll = new ScrollPane(content);
        SmoothScroll.apply(scroll);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(560);
        scroll.setPrefViewportWidth(580);
        scroll.getStyleClass().add("drawer-scroll");
        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    // ---------- helpers ----------

    private static GridPane grid() {
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(6);
        ColumnConstraints a = new ColumnConstraints();
        a.setMinWidth(120);
        ColumnConstraints b = new ColumnConstraints();
        b.setHgrow(Priority.ALWAYS);
        b.setHalignment(javafx.geometry.HPos.RIGHT);
        g.getColumnConstraints().addAll(a, b);
        return g;
    }

    private static void row(GridPane g, int index, String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("receipt-label");
        Label v = new Label(value);
        v.getStyleClass().add("receipt-value");
        v.setWrapText(true);
        g.addRow(index, l, v);
    }

    private static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("receipt-section");
        return l;
    }

    private static Region dashed() {
        Region r = new Region();
        r.getStyleClass().add("receipt-dash");
        r.setMinHeight(1);
        r.setPrefHeight(1);
        return r;
    }
}
