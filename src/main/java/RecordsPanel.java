import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Records: the month's money summary, then lists of who cancelled (with what they had paid),
 * every payment, and every booking. The receptionist has it as its own tab; the admin sees it
 * at the bottom of Reports.
 */
public class RecordsPanel extends VBox {
    private static final String[] VIEWS = {"Payments", "Cancelled", "All bookings"};

    private final MonthSummary month = new MonthSummary();
    private final VBox table = new VBox(0);
    private final TextField search = new TextField();
    private final Label caption = new Label();
    private final Map<String, ToggleButton> views = new LinkedHashMap<>();
    private String view = "Payments";

    /** @param ownPage true for the receptionist's Records tab (with a title); false inside Reports. */
    public RecordsPanel(boolean ownPage) {
        getStyleClass().add("records");
        setSpacing(16);
        if (ownPage) {
            getStyleClass().add("apple-page");
            Label title = new Label("Records");
            title.getStyleClass().add("page-title");
            Label sub = new Label("Who booked, who paid, and who cancelled — month by month.");
            sub.getStyleClass().add("summary-muted");
            getChildren().add(new VBox(4, title, sub));
        } else {
            Label title = new Label("Records");
            title.getStyleClass().add("step-title");
            getChildren().add(title);
        }

        HBox bar = new HBox(6);
        bar.getStyleClass().add("team-selector");
        bar.setMaxWidth(Region.USE_PREF_SIZE);
        ToggleGroup group = new ToggleGroup();
        for (String v : VIEWS) {
            ToggleButton b = new ToggleButton(v);
            b.setToggleGroup(group);
            b.getStyleClass().add("team-view");
            b.setId("records-" + v.toLowerCase().replace(' ', '-'));
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setSelected(v.equals(view));
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                view = v;
                refreshTable();
            });
            views.put(v, b);
            bar.getChildren().add(b);
        }
        search.setPromptText("Search guest, room or reservation #");
        search.setId("records-search");
        search.getStyleClass().add("accounts-search");
        search.setPrefWidth(260);
        search.textProperty().addListener((o, a, b) -> refreshTable());
        Button go = new Button("Search");
        go.getStyleClass().add("history-search-btn");
        go.setMinWidth(Region.USE_PREF_SIZE);
        go.setOnAction(e -> refreshTable());
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(10, bar, g, search, go);
        top.setAlignment(Pos.CENTER_LEFT);
        caption.getStyleClass().add("summary-muted");
        table.setId("records-table");
        VBox card = new VBox(12, top, caption, table);
        card.getStyleClass().add("apple-card");

        month.setOnChange(this::refreshTable);   // the lists follow the month picked above
        getChildren().addAll(month, card);
        refreshData();
    }

    public void refreshData() {
        month.refresh();   // also refreshes the table
    }

    // =================================================================

    private static long nights(HotelData.Reservation r) {
        try {
            return Math.max(0, ChronoUnit.DAYS.between(LocalDate.parse(r.checkIn), LocalDate.parse(r.checkOut)));
        } catch (Exception ex) {
            return 0;
        }
    }

    private static boolean inMonth(HotelData.Reservation r, YearMonth m) {
        try {
            return YearMonth.from(LocalDate.parse(r.checkIn)).equals(m);
        } catch (Exception ex) {
            return false;
        }
    }

    private static double value(HotelData.Reservation r) {
        return r.status.equalsIgnoreCase("Cancelled") ? nights(r) * r.ratePerNight : HotelData.getTotalBill(r.id);
    }

    /** The cancelled part of a booking: its value minus what was already paid. */
    private static double cancelledPart(HotelData.Reservation r) {
        return Math.max(0, value(r) - r.payment);
    }

    private void refreshTable() {
        table.getChildren().clear();
        if (views.isEmpty()) return;   // still building
        YearMonth m = month.month();
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        List<HotelData.Reservation> list = new ArrayList<>();
        for (HotelData.Reservation r : HotelData.reservations) {
            if (!inMonth(r, m)) continue;
            boolean cancelled = r.status.equalsIgnoreCase("Cancelled");
            if (view.equals("Cancelled") && !cancelled) continue;
            if (view.equals("Payments") && r.payment <= 0) continue;
            String hay = (r.guest + " " + r.roomNumber + " #" + r.id + " " + r.id + " " + r.account + " " + r.handledBy).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            list.add(r);
        }
        list.sort((a, b) -> b.checkIn.compareTo(a.checkIn));

        double total = 0, paid = 0;
        for (HotelData.Reservation r : list) {
            total += value(r);
            paid += r.payment;
        }
        String monthName = m.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        switch (view) {
            case "Cancelled" -> {
                double cancelledAmount = 0;
                for (HotelData.Reservation r : list) cancelledAmount += cancelledPart(r);
                caption.setText(list.size() + " cancelled in " + monthName + "  \u00b7  cancelled amount "
                        + Ui.money(cancelledAmount) + "  \u00b7  already paid (not included) " + Ui.money(paid));
                table.getChildren().add(head("Guest", "Reservation", "Dates", "Already paid", "Cancelled amount"));
                for (HotelData.Reservation r : list) {
                    table.getChildren().add(row(r.guest, guestLine(r), "#" + r.id + "  \u00b7  Room " + r.roomNumber + byLine(r),
                            dates(r), r.payment > 0 ? Ui.money(r.payment) : "\u2014", Ui.money(cancelledPart(r)), "cancel"));
                }
            }
            case "Payments" -> {
                caption.setText(list.size() + " paid bookings in " + monthName + "  ·  " + Ui.money(paid) + " received");
                table.getChildren().add(head("Guest", "Reservation", "Paid on", "How", "Amount"));
                for (HotelData.Reservation r : list) {
                    String desk = r.collected == null || r.collected.isEmpty() ? "" : String.join(", ", r.collected.keySet());
                    String how = r.paymentMethod == null || r.paymentMethod.isBlank()
                            ? "Front desk" + (desk.isEmpty() ? "" : " \u00b7 " + desk) : r.paymentMethod;
                    String when = r.paidAt == null || r.paidAt.isBlank() ? "—" : r.paidAt;
                    table.getChildren().add(row(r.guest, guestLine(r), "#" + r.id + "  ·  Room " + r.roomNumber + byLine(r),
                            when, how, Ui.money(r.payment), r.status.equalsIgnoreCase("Cancelled") ? "cancel" : "paid"));
                }
            }
            default -> {
                caption.setText(list.size() + " bookings in " + monthName + "  ·  worth " + Ui.money(total)
                        + "  ·  paid " + Ui.money(paid));
                table.getChildren().add(head("Guest", "Reservation", "Dates", "Status", "Amount / paid"));
                for (HotelData.Reservation r : list) {
                    boolean cancelled = r.status.equalsIgnoreCase("Cancelled");
                    table.getChildren().add(row(r.guest, guestLine(r), "#" + r.id + "  ·  Room " + r.roomNumber + byLine(r),
                            dates(r), r.status, Ui.money(value(r)) + " / " + Ui.money(r.payment), cancelled ? "cancel" : "ok"));
                }
            }
        }
        if (list.isEmpty()) {
            Label none = new Label(q.isEmpty() ? "Nothing here for " + monthName + "." : "Nothing matches “" + search.getText().trim() + "”.");
            none.getStyleClass().add("summary-muted");
            none.setPadding(new Insets(14, 8, 8, 8));
            table.getChildren().add(none);
        }
    }

    /** "  ·  by Carla Mendoza": the receptionist who made or approved the booking. */
    private static String byLine(HotelData.Reservation r) {
        return r.handledBy == null || r.handledBy.isBlank() ? "" : "  \u00b7  by " + r.handledBy.split(" ")[0];
    }

    private static String guestLine(HotelData.Reservation r) {
        String contact = r.email != null && !r.email.isBlank() ? r.email : r.contact;
        String acc = r.account != null && !r.account.isBlank() ? "@" + r.account : "Front desk booking";
        return acc + (contact == null || contact.isBlank() ? "" : "  ·  " + contact);
    }

    private static String dates(HotelData.Reservation r) {
        return Receipt.day(r.checkIn) + " → " + Receipt.day(r.checkOut) + "  (" + nights(r) + "n)";
    }

    private static HBox head(String a, String b, String c, String d, String e) {
        HBox row = new HBox(12, cell(a, 2.4, "acc-head-cell"), cell(b, 1.5, "acc-head-cell"), cell(c, 2.2, "acc-head-cell"),
                cell(d, 1.5, "acc-head-cell"), cell(e, 1.5, "acc-head-cell"));
        Label last = (Label) row.getChildren().get(4);
        last.getStyleClass().add("records-amount-head");   // right-aligned, like the amounts below
        last.setAlignment(Pos.CENTER_RIGHT);
        last.setMaxWidth(Double.MAX_VALUE);
        row.getStyleClass().add("acc-head");
        return row;
    }

    private static HBox row(String guest, String guestSub, String reservation, String c, String d, String e, String tone) {
        Label name = new Label(guest);
        name.getStyleClass().add("acc-name");
        Label sub = new Label(guestSub);
        sub.getStyleClass().add("acc-cell");
        VBox who = new VBox(1, name, sub);
        size(who, 2.4);
        Label last = cell(e, 1.5, "acc-cell");
        last.getStyleClass().addAll("records-amount", "records-" + tone);
        last.setAlignment(Pos.CENTER_RIGHT);
        HBox row = new HBox(12, who, cell(reservation, 1.5, "acc-cell"), cell(c, 2.2, "acc-cell"), cell(d, 1.5, "acc-cell"), last);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("acc-row");
        return row;
    }

    private static Label cell(String text, double weight, String style) {
        Label l = new Label(text);
        l.getStyleClass().add(style);
        size(l, weight);
        return l;
    }

    private static void size(Region r, double weight) {
        r.setPrefWidth(weight * 100);
        r.setMinWidth(weight * 55);
        r.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(r, Priority.ALWAYS);
    }

    @SuppressWarnings("unused")
    private static Node spacer() {
        return new Region();
    }
}
