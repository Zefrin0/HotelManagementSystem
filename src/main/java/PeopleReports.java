import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * The people part of Reports (admin and manager):
 *  - Front desk sales: bookings each receptionist made or approved, their value, and payments they collected.
 *  - Team performance: every team member (customers not included): days worked, leave, attendance, rating.
 *  - Returning customers: guests who keep booking, with how often, how many nights and how much.
 */
final class PeopleReports {
    private PeopleReports() { }

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private static boolean cancelled(HotelData.Reservation r) {
        return r.status.equalsIgnoreCase("Cancelled");
    }

    private static int yearOf(HotelData.Reservation r) {
        try {
            return LocalDate.parse(r.checkIn).getYear();
        } catch (Exception ex) {
            return -1;
        }
    }

    private static long nights(HotelData.Reservation r) {
        try {
            return Math.max(1, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(r.checkIn), LocalDate.parse(r.checkOut)));
        } catch (Exception ex) {
            return 1;
        }
    }

    static boolean frontDesk(StaffData.Staff s) {
        return s != null && "gc:frontdesk".equals(MessageStore.groupOf(s)) && !s.job().toLowerCase(Locale.ROOT).contains("concierge");
    }

    // =================================================================
    // Front desk sales
    // =================================================================

    private static final class Sales {
        final String name;
        int bookings;
        double value;
        double collected;
        int payments;
        Sales(String name) { this.name = name; }
    }

    /** Sales per staff member for one year, highest first. Also returns online bookings nobody handled under "". */
    static List<Sales> sales(int year, Sales[] online) {
        Map<String, Sales> map = new LinkedHashMap<>();
        for (StaffData.Staff s : StaffData.TEAM) if (frontDesk(s)) map.put(s.name(), new Sales(s.name()));
        Sales none = new Sales("");
        for (HotelData.Reservation r : HotelData.reservations) {
            if (yearOf(r) != year) continue;
            if (!cancelled(r)) {
                String by = r.handledBy == null ? "" : r.handledBy;
                Sales s = by.isBlank() ? none : map.computeIfAbsent(by, Sales::new);
                s.bookings++;
                s.value += HotelData.getTotalBill(r.id);
            }
            if (r.collected != null) {
                for (Map.Entry<String, Double> e : r.collected.entrySet()) {
                    Sales s = map.computeIfAbsent(e.getKey(), Sales::new);
                    s.collected += e.getValue();
                    s.payments++;
                }
            }
        }
        if (online != null) online[0] = none;
        List<Sales> list = new ArrayList<>(map.values());
        list.sort((a, b) -> Double.compare(b.value + b.collected, a.value + a.collected));
        return list;
    }

    static void fillSales(VBox box, int year) {
        box.getChildren().clear();
        Sales[] online = new Sales[1];
        List<Sales> list = sales(year, online);
        double top = 0, totalValue = 0, totalCollected = 0;
        int totalBookings = 0;
        for (Sales s : list) {
            top = Math.max(top, s.value);
            totalValue += s.value;
            totalCollected += s.collected;
            totalBookings += s.bookings;
        }
        HBox summary = new HBox(10,
                pill(totalBookings + " bookings by the front desk", "pr-pill"),
                pill(Ui.money(totalValue) + " booking value", "pr-pill"),
                pill(Ui.money(totalCollected) + " collected at the desk", "pr-pill"),
                pill(online[0].bookings + " online bookings with no receptionist yet", "pr-pill-muted"));
        summary.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().add(new FlowPane(8, 8, summary.getChildren().toArray(new Node[0])));

        box.getChildren().add(head(new String[]{"Receptionist", "Bookings", "Booking value", "Collected at desk", ""},
                new double[]{2.6, 1, 1.6, 1.6, 2.2}));
        int rank = 0;
        for (Sales s : list) {
            rank++;
            StaffData.Staff st = StaffData.find(s.name);
            Node who = person(s.name, st != null ? st.job() : "No longer on the team", rank == 1 && s.value > 0 ? "Top seller" : null);
            Region fill = new Region();
            fill.getStyleClass().add("pr-bar-fill");
            Region track = new Region();
            track.getStyleClass().add("pr-bar-track");
            double ratio = top > 0 ? s.value / top : 0;
            StackPane bar = new StackPane(track, fill);
            StackPane.setAlignment(fill, Pos.CENTER_LEFT);
            bar.setMaxHeight(8);
            bar.setPrefHeight(8);
            fill.maxWidthProperty().bind(bar.widthProperty().multiply(ratio));
            fill.setMinWidth(ratio > 0 ? 8 : 0);
            Label share = new Label(totalValue > 0 ? Math.round(s.value * 100 / totalValue) + "%" : "0%");
            share.getStyleClass().add("pr-muted");
            share.setMinWidth(36);
            HBox barCell = new HBox(8, bar, share);
            HBox.setHgrow(bar, Priority.ALWAYS);
            barCell.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().add(row(new Node[]{who, text(String.valueOf(s.bookings), true), text(Ui.money(s.value), true),
                    text(s.payments == 0 ? "—" : Ui.money(s.collected) + "  (" + s.payments + ")", false), barCell},
                    new double[]{2.6, 1, 1.6, 1.6, 2.2}));
        }
        if (list.isEmpty()) box.getChildren().add(muted("No front-desk sales in " + year + "."));
        box.getChildren().add(muted("Booking value counts bookings the receptionist made or approved (stays starting in " + year
                + ", not cancelled). Collected = payments they recorded at the desk."));
    }

    // =================================================================
    // Team performance
    // =================================================================

    record Perf(StaffData.Staff s, String dept, int scheduled, int leave, int requests, int bookings, double sales) {
        int worked() { return scheduled - leave; }
        double attendance() { return scheduled == 0 ? 100 : worked() * 100.0 / scheduled; }
        String rating() {
            double a = attendance();
            return a >= 97 ? "Excellent" : a >= 92 ? "Good" : a >= 85 ? "Fair" : "Needs attention";
        }
    }

    static List<Perf> performance(int year) {
        LocalDate first = LocalDate.of(year, 1, 1);
        LocalDate today = LocalDate.now();
        LocalDate last = year == today.getYear() ? today : LocalDate.of(year, 12, 31);
        Sales[] online = new Sales[1];
        Map<String, Sales> sales = new HashMap<>();
        for (Sales s : sales(year, online)) sales.put(s.name, s);
        List<Perf> list = new ArrayList<>();
        if (first.isAfter(today)) return list;
        for (StaffData.Staff s : StaffData.TEAM) {
            int scheduled = 0, leave = 0;
            for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
                String shift = ManagerData.changed(s, d) ? ManagerData.shiftOn(s, d)
                        : StaffData.restDay(s) == d.getDayOfWeek() ? "Off" : s.shift().label;
                if (shift.equals("Off")) continue;
                scheduled++;
                if (StaffData.absentOn(s.name(), d)) leave++;
            }
            int requests = 0;
            for (StaffData.Absence a : StaffData.ABSENCES) {
                if (a.staff.equalsIgnoreCase(s.name()) && a.date.startsWith(String.valueOf(year))) requests++;
            }
            Sales sl = sales.get(s.name());
            String dept = MessageStore.GROUPS.getOrDefault(MessageStore.groupOf(s), "Management");
            list.add(new Perf(s, dept, scheduled, leave, requests, sl == null ? 0 : sl.bookings, sl == null ? 0 : sl.value));
        }
        list.sort(Comparator.comparing(Perf::dept).thenComparing(p -> p.s().name()));
        return list;
    }

    static void fillTeam(VBox box, int year, String query) {
        box.getChildren().clear();
        List<Perf> list = performance(year);
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        double[] w = {2.6, 1.5, 1, 1, 1.9, 1.3, 1.3};
        box.getChildren().add(head(new String[]{"Team member", "Department", "Days worked", "Leave", "Attendance",
                "Front desk sales", "Rating"}, w));
        int shown = 0;
        String dept = null;
        for (Perf p : list) {
            if (!q.isEmpty() && !(p.s().name() + " " + p.s().job() + " " + p.dept()).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (!p.dept().equals(dept)) {
                dept = p.dept();
                Label d = new Label(dept.toUpperCase(Locale.ROOT));
                d.getStyleClass().add("pr-dept");
                box.getChildren().add(d);
            }
            double att = p.attendance();
            Region fill = new Region();
            fill.getStyleClass().addAll("pr-bar-fill", att >= 92 ? "pr-good" : att >= 85 ? "pr-mid" : "pr-low");
            Region track = new Region();
            track.getStyleClass().add("pr-bar-track");
            StackPane bar = new StackPane(track, fill);
            StackPane.setAlignment(fill, Pos.CENTER_LEFT);
            bar.setMaxHeight(8);
            bar.setPrefHeight(8);
            fill.maxWidthProperty().bind(bar.widthProperty().multiply(att / 100));
            Label pct = new Label(String.format("%.0f%%", att));
            pct.getStyleClass().add("pr-strong");
            pct.setMinWidth(40);
            HBox attCell = new HBox(8, bar, pct);
            HBox.setHgrow(bar, Priority.ALWAYS);
            attCell.setAlignment(Pos.CENTER_LEFT);
            Label rating = pill(p.rating(), "pr-rate-" + p.rating().toLowerCase(Locale.ROOT).replace(' ', '-'));
            Label leave = text(p.leave() + (p.leave() == 1 ? " day" : " days"), false);
            Tooltip.install(leave, new Tooltip(p.requests() + " time-off request(s) in " + year));
            box.getChildren().add(row(new Node[]{person(p.s().name(), p.s().job(), null), text(p.dept(), false),
                    text(p.worked() + " of " + p.scheduled(), true), leave, attCell,
                    text(frontDesk(p.s()) || p.bookings() > 0 ? p.bookings() + "  ·  " + Ui.shortMoney(p.sales()) : "—", false),
                    rating}, w));
            shown++;
        }
        if (shown == 0) box.getChildren().add(muted(list.isEmpty() ? "No data for " + year + " yet." : "Nobody matches “" + query.trim() + "”."));
        box.getChildren().add(muted("Days worked = scheduled days (not rest days) in " + year + " minus approved leave and days off. "
                + "Rating: Excellent 97%+, Good 92%+, Fair 85%+. Customers are not included."));
    }

    // =================================================================
    // Returning customers
    // =================================================================

    record Guest(String key, String name, String handle, int bookings, int thisYear, long nights, double value,
                 int cancelled, String lastStay) { }

    static List<Guest> returning(int year) {
        Map<String, List<HotelData.Reservation>> byGuest = new LinkedHashMap<>();
        for (HotelData.Reservation r : HotelData.reservations) {
            String key = r.account != null && !r.account.isBlank() ? "@" + r.account.toLowerCase(Locale.ROOT)
                    : r.email != null && !r.email.isBlank() ? r.email.trim().toLowerCase(Locale.ROOT)
                    : r.guest.trim().toLowerCase(Locale.ROOT);
            byGuest.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        List<Guest> list = new ArrayList<>();
        for (Map.Entry<String, List<HotelData.Reservation>> e : byGuest.entrySet()) {
            int count = 0, inYear = 0, cancelled = 0;
            long n = 0;
            double value = 0;
            String last = "", name = "";
            for (HotelData.Reservation r : e.getValue()) {
                if (cancelled(r)) { cancelled++; continue; }
                count++;
                if (yearOf(r) == year) inYear++;
                n += nights(r);
                value += HotelData.getTotalBill(r.id);
                if (r.checkIn.compareTo(last) > 0) { last = r.checkIn; name = r.guest; }
            }
            if (count < 2) continue;   // "keeps booking" = two or more stays
            HotelData.Reservation any = e.getValue().get(0);
            String handle = e.getKey().startsWith("@") ? e.getKey() + "  ·  customer account"
                    : any.email != null && !any.email.isBlank() ? any.email : "Front desk guest";
            list.add(new Guest(e.getKey(), name, handle, count, inYear, n, value, cancelled, last));
        }
        list.sort((a, b) -> a.bookings() != b.bookings() ? b.bookings() - a.bookings() : Double.compare(b.value(), a.value()));
        return list;
    }

    static void fillReturning(VBox box, int year, boolean showAll, Runnable toggle) {
        box.getChildren().clear();
        List<Guest> list = returning(year);
        int allGuests = 0, allBookings = 0, fromReturning = 0;
        Set<String> keys = new HashSet<>();
        for (HotelData.Reservation r : HotelData.reservations) {
            if (cancelled(r)) continue;
            allBookings++;
            keys.add(r.account != null && !r.account.isBlank() ? "@" + r.account : r.email != null && !r.email.isBlank() ? r.email : r.guest);
        }
        allGuests = keys.size();
        for (Guest g : list) fromReturning += g.bookings();
        box.getChildren().add(new FlowPane(8, 8,
                pill(list.size() + " returning " + (list.size() == 1 ? "customer" : "customers"), "pr-pill"),
                pill((allGuests == 0 ? 0 : Math.round(list.size() * 100.0 / allGuests)) + "% of all guests came back", "pr-pill"),
                pill((allBookings == 0 ? 0 : Math.round(fromReturning * 100.0 / allBookings)) + "% of bookings are from returning guests", "pr-pill")));
        double[] w = {2.8, 1, 1, 1, 1.4, 1.4, 1.3};
        box.getChildren().add(head(new String[]{"Customer", "Stays", "In " + year, "Nights", "Total value", "Last stay", ""}, w));
        int limit = showAll ? list.size() : Math.min(8, list.size());
        for (int i = 0; i < limit; i++) {
            Guest g = list.get(i);
            String badge = g.bookings() >= 3 ? "Loyal guest" : "Returning";
            String last;
            try {
                last = LocalDate.parse(g.lastStay()).format(SHORT);
            } catch (Exception ex) {
                last = g.lastStay();
            }
            box.getChildren().add(row(new Node[]{person(g.name(), g.handle(), i == 0 ? "Most stays" : null),
                    text(String.valueOf(g.bookings()), true), text(String.valueOf(g.thisYear()), false),
                    text(String.valueOf(g.nights()), false), text(Ui.money(g.value()), true), text(last, false),
                    pill(badge, g.bookings() >= 3 ? "pr-loyal" : "pr-returning")}, w));
        }
        if (list.isEmpty()) box.getChildren().add(muted("No customer has booked more than once yet."));
        if (list.size() > 8) {
            Button more = new Button(showAll ? "See less" : "See all " + list.size());
            more.getStyleClass().add("record-history");
            more.setOnAction(e -> toggle.run());
            HBox bar = new HBox(more);
            bar.setAlignment(Pos.CENTER);
            box.getChildren().add(bar);
        }
        box.getChildren().add(muted("Guests are matched by customer account, else by email, else by name. "
                + "Counts every stay ever made (not cancelled); “In " + year + "” counts stays starting that year."));
    }

    // =================================================================
    // Pieces
    // =================================================================

    private static Node person(String name, String sub, String badge) {
        String[] parts = name.trim().split("\\s+");
        Label avatar = new Label((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        avatar.getStyleClass().addAll("staff-avatar", "avatar-" + Math.abs(name.hashCode() % 5));
        avatar.setMinSize(32, 32);
        avatar.setMaxSize(32, 32);
        avatar.setAlignment(Pos.CENTER);
        Label n = new Label(name);
        n.getStyleClass().add("pr-strong");
        HBox top = new HBox(6, n);
        top.setAlignment(Pos.CENTER_LEFT);
        if (badge != null) top.getChildren().add(pill(badge, "pr-badge"));
        Label s = new Label(sub);
        s.getStyleClass().add("pr-muted");
        HBox box = new HBox(10, avatar, new VBox(1, top, s));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Label text(String t, boolean strong) {
        Label l = new Label(t);
        l.getStyleClass().add(strong ? "pr-strong" : "pr-cell");
        return l;
    }

    private static Label pill(String t, String style) {
        Label l = new Label(t);
        l.getStyleClass().addAll("pr-tag", style);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static Label muted(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("pr-muted");
        l.setWrapText(true);
        l.setPadding(new Insets(6, 2, 0, 2));
        return l;
    }

    private static HBox head(String[] titles, double[] w) {
        Node[] cells = new Node[titles.length];
        for (int i = 0; i < titles.length; i++) {
            Label l = new Label(titles[i]);
            l.getStyleClass().add("acc-head-cell");
            cells[i] = l;
        }
        HBox h = row(cells, w);
        h.getStyleClass().setAll("acc-head");
        return h;
    }

    private static HBox row(Node[] cells, double[] w) {
        HBox r = new HBox(12);
        for (int i = 0; i < cells.length; i++) {
            Region holder;
            if (cells[i] instanceof Region reg && !reg.getStyleClass().contains("pr-tag")) {
                holder = reg;
            } else {   // tags keep their own size inside the cell
                HBox wrap = new HBox(cells[i]);
                wrap.setAlignment(Pos.CENTER_LEFT);
                holder = wrap;
            }
            holder.setPrefWidth(w[i] * 100);
            holder.setMinWidth(w[i] * 55);
            holder.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(holder, Priority.ALWAYS);
            r.getChildren().add(holder);
        }
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("pr-row");
        return r;
    }
}
