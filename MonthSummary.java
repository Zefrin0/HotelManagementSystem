import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Money for one month (by check-in date): how many bookings, what they are worth, what has been
 * paid, and what was cancelled. ‹ › change the month. Used by the receptionist and the admin.
 */
public class MonthSummary extends VBox {
    private YearMonth month = YearMonth.now();
    private Runnable onChange;

    /** Called after the month changes (Records uses it to show the same month). */
    public void setOnChange(Runnable r) {
        onChange = r;
    }

    public YearMonth month() {
        return month;
    }
    private final Label title = new Label();
    private final HBox tiles = new HBox(12);

    public MonthSummary() {
        getStyleClass().addAll("apple-card", "month-summary");
        setSpacing(12);
        setId("month-summary");
        Button prev = new Button("‹");
        Button next = new Button("›");
        for (Button b : new Button[]{prev, next}) {
            b.getStyleClass().add("month-arrow");
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        prev.setId("month-prev");
        next.setId("month-next");
        prev.setOnAction(e -> { month = month.minusMonths(1); refresh(); });
        next.setOnAction(e -> { month = month.plusMonths(1); refresh(); });
        Button now = new Button("This month");
        now.getStyleClass().add("pill-link");
        now.setOnAction(e -> { month = YearMonth.now(); refresh(); });
        title.getStyleClass().add("step-title");
        title.setMinWidth(Region.USE_PREF_SIZE);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox head = new HBox(8, prev, title, next, g, now);
        head.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(head, tiles);
        refresh();
    }

    public void refresh() {
        title.setText(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)));
        int bookings = 0, cancelled = 0;
        double booked = 0, paid = 0, cancelledValue = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            LocalDate in, out;
            try {
                in = LocalDate.parse(r.checkIn);
                out = LocalDate.parse(r.checkOut);
            } catch (Exception ex) {
                continue;
            }
            if (!YearMonth.from(in).equals(month)) continue;
            if (r.status.equalsIgnoreCase("Cancelled")) {
                cancelled++;
                // Only what was cancelled: the booking's value minus anything already paid.
                double worth = Math.max(0, ChronoUnit.DAYS.between(in, out)) * r.ratePerNight;
                cancelledValue += Math.max(0, worth - r.payment);
            } else {
                bookings++;
                booked += HotelData.getTotalBill(r.id);
                paid += r.payment;
            }
        }
        tiles.getChildren().setAll(
                tile("Bookings", String.valueOf(bookings), "tone-neutral", "month-bookings"),
                tile("Total amount", Ui.money(booked), "tone-accent", "month-total"),
                tile("Paid so far", Ui.money(paid), "tone-green", "month-paid"),
                tile("Still to pay", Ui.money(Math.max(0, booked - paid)), "tone-amber", "month-due"),
                tile("Cancelled", cancelled + "  ·  " + Ui.money(cancelledValue), "tone-red", "month-cancelled"));
        if (onChange != null) onChange.run();
    }

    private static VBox tile(String label, String value, String tone, String id) {
        Label v = new Label(value);
        v.getStyleClass().add("month-value");
        v.setId(id);
        v.setMinWidth(Region.USE_PREF_SIZE);
        Label l = new Label(label);
        l.getStyleClass().add("month-label");
        VBox box = new VBox(2, v, l);
        box.getStyleClass().addAll("month-tile", tone);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }
}
