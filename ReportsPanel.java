import javafx.animation.*;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Administrator reports: pick a year to see total revenue, bookings, nights sold, average rate,
 * occupancy and cancellations, with charts for monthly revenue, bookings per month, revenue by
 * room type and current room status, plus the top-earning rooms.
 *
 * Revenue here is booking revenue: what each non-cancelled booking is worth (rate x nights +
 * fines), counted in the month the stay starts. The revenue card works like a stock chart:
 * green/red trend, change versus the previous month, and a High / Low / Average verdict.
 */
public class ReportsPanel extends VBox {
    // Original "right now" figures (kept with the same ids and wording)
    private final Label total = reportRow("total-report");
    private final Label available = reportRow("available-report");
    private final Label reserved = reportRow("reserved-report");
    private final Label occupied = reportRow("occupied-report");
    private final Label revenue = reportRow("revenue");

    private int year = LocalDate.now().getYear();
    private final Label yearLabel = new Label();
    private final Label kRevenue = kpiValue("kpi-revenue");
    private final Label kBookings = kpiValue("kpi-bookings");
    private final Label kNights = kpiValue("kpi-nights");
    private final Label kRate = kpiValue("kpi-rate");
    private final Label kOccupancy = kpiValue("kpi-occupancy");
    private final Label kCancel = kpiValue("kpi-cancel");
    private final Label kRevenueNote = new Label();

    // Stock-style booking revenue chart
    private final CategoryAxis monthAxis = new CategoryAxis();
    private final NumberAxis moneyAxis = new NumberAxis();
    private final AreaChart<String, Number> stockChart = new AreaChart<>(monthAxis, moneyAxis);
    private final double[] monthValue = new double[12];
    private final int[] monthCount = new int[12];
    private final List<XYChart.Data<String, Number>> stockPoints = new ArrayList<>();
    private int lastMonth = 11;          // last month shown (this month, for the current year)
    private int selectedMonth = -1;
    private int shownYear = -1;
    private final Label stockMonth = new Label();
    private final Label stockValue = new Label();
    private final Label stockChange = new Label();
    private final Label stockVerdict = new Label();
    private final Label stockStory = new Label();
    private final HBox monthStrip = new HBox(6);
    private final CategoryAxis monthAxis2 = new CategoryAxis();
    private final NumberAxis countAxis = new NumberAxis();
    private final AreaChart<String, Number> bookingsChart = new AreaChart<>(monthAxis2, countAxis);
    private final PieChart typeChart = new PieChart();
    private final PieChart statusChart = new PieChart();
    private final VBox topRooms = new VBox(4);
    private final VBox typeLegend = new VBox(10);
    private final VBox statusLegend = new VBox(10);
    // People: front-desk sales, team performance, returning customers
    private final VBox salesBody = new VBox(6);
    private final VBox teamBody = new VBox(6);
    private final VBox guestBody = new VBox(6);
    private final javafx.scene.control.TextField teamSearch = new javafx.scene.control.TextField();
    private boolean allGuests;
    private static final String[] PALETTE = {"#2bb3a3", "#0a84ff", "#ff9f0a", "#bf5af2", "#ff453a", "#8e8e93"};

    public ReportsPanel(Main main) {
        getStyleClass().addAll("apple-page", "reports");
        setSpacing(22);

        // ---------- Header with year picker ----------
        Text strong = new Text("Reports.");
        strong.getStyleClass().add("headline-strong");
        Text soft = new Text(" How the hotel is doing.");
        soft.getStyleClass().add("headline-soft");
        TextFlow title = new TextFlow(strong, soft);
        HBox.setHgrow(title, Priority.ALWAYS);
        Button prev = new Button("‹");
        Button next = new Button("›");
        prev.getStyleClass().add("year-arrow");
        next.getStyleClass().add("year-arrow");
        prev.setId("year-prev");
        next.setId("year-next");
        yearLabel.getStyleClass().add("year-label");
        yearLabel.setId("report-year");
        prev.setOnAction(e -> { year--; refreshData(); });
        next.setOnAction(e -> { year++; refreshData(); });
        HBox picker = new HBox(6, prev, yearLabel, next);
        picker.setAlignment(Pos.CENTER);
        picker.getStyleClass().add("year-picker");
        HBox header = new HBox(16, title, picker);
        header.setAlignment(Pos.CENTER_LEFT);

        // ---------- KPI tiles ----------
        kRevenueNote.getStyleClass().add("kpi-note");
        VBox revenueTile = kpi("Booking revenue", kRevenue, "tone-accent");
        revenueTile.getChildren().add(kRevenueNote);
        revenueTile.getStyleClass().add("kpi-hero");
        FlowPane kpis = new FlowPane(16, 16,
                revenueTile,
                kpi("Bookings", kBookings, "tone-blue"),
                kpi("Nights sold", kNights, "tone-green"),
                kpi("Average per night", kRate, "tone-neutral"),
                kpi("Occupancy", kOccupancy, "tone-amber"),
                kpi("Cancellations", kCancel, "tone-red"));

        // ---------- Charts ----------
        moneyAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number n) {
                double v = n.doubleValue();
                return v >= 1000 ? "₱" + Math.round(v / 1000) + "k" : "₱" + Math.round(v);
            }
            @Override public Number fromString(String s) { return 0; }
        });
        stockChart.setLegendVisible(false);
        stockChart.setCreateSymbols(true);
        stockChart.setAnimated(false);
        stockChart.setMinHeight(300);
        stockChart.setVerticalGridLinesVisible(false);
        stockChart.setId("chart-revenue");
        stockChart.getStyleClass().add("stock-chart");
        countAxis.setMinorTickVisible(false);
        countAxis.setTickUnit(1);
        bookingsChart.setLegendVisible(false);
        bookingsChart.setCreateSymbols(true);
        bookingsChart.setMinHeight(260);
        bookingsChart.setId("chart-bookings");
        typeChart.setLabelsVisible(false);   // our own legend instead (built-in labels can overlap)
        typeChart.setLegendVisible(false);
        typeChart.setStartAngle(90);
        typeChart.setMinSize(240, 240);
        typeChart.setPrefSize(240, 240);
        typeChart.setMaxSize(240, 240);
        typeChart.setId("chart-types");
        statusChart.setLabelsVisible(false);
        statusChart.setLegendVisible(false);
        statusChart.setStartAngle(90);
        statusChart.setMinSize(240, 240);
        statusChart.setPrefSize(240, 240);
        statusChart.setMaxSize(240, 240);
        statusChart.setId("chart-status");

        Node revenueCard = stockCard();
        Node bookingsCard = card("Bookings by month", "Number of stays that start in each month (not cancelled)", bookingsChart);
        Node typeCard = card("Revenue by room type", "Share of this year's booking revenue",
                new HBox(18, donut(typeChart), typeLegend));
        Node statusCard = card("Rooms right now", "Current status of every room",
                new HBox(18, donut(statusChart), statusLegend));
        typeLegend.setAlignment(Pos.CENTER_LEFT);
        statusLegend.setAlignment(Pos.CENTER_LEFT);
        for (Node n : List.of(bookingsCard, typeCard, statusCard)) HBox.setHgrow(n, Priority.ALWAYS);
        HBox pies = new HBox(18, typeCard, statusCard);
        Node topCard = card("Top rooms", "Highest revenue this year", topRooms);

        // ---------- Original "right now" summary (same wording as before) ----------
        VBox report = new VBox(total, available, reserved, occupied, revenue);
        report.getStyleClass().add("report");
        Node nowCard = card("At a glance", "Current room status and all recorded revenue", report);
        HBox bottom = new HBox(18, topCard, nowCard);
        HBox.setHgrow(topCard, Priority.ALWAYS);
        HBox.setHgrow(nowCard, Priority.ALWAYS);

        // ---------- People ----------
        salesBody.setId("report-front-desk-sales");
        teamBody.setId("report-team-performance");
        guestBody.setId("report-returning-customers");
        teamSearch.setPromptText("Search name, job or department");
        teamSearch.getStyleClass().add("team-search");
        teamSearch.setPrefWidth(240);
        teamSearch.setMaxWidth(240);
        teamSearch.textProperty().addListener((o, a, b) -> PeopleReports.fillTeam(teamBody, year, b));
        Node salesCard = card("Front desk sales", "Bookings each receptionist made or approved, and payments they took at the desk", salesBody);
        Node teamCard = card("Team performance", "Every team member's attendance and work this year. Customers are not included",
                new VBox(12, teamSearch, teamBody));
        Node guestCard = card("Returning customers", "Guests who keep booking: how often, how long and how much", guestBody);
        salesCard.setId("card-front-desk-sales");
        teamCard.setId("card-team-performance");
        guestCard.setId("card-returning-customers");

        getChildren().addAll(header, kpis, revenueCard, bookingsCard, pies, bottom, salesCard, teamCard, guestCard);
        sceneProperty().addListener((obs, o, sc) -> { if (sc != null) Platform.runLater(this::colourCharts); });
        refreshData();

        // Cards rise in one after another the first time.
        int i = 0;
        for (Node n : List.of(kpis, revenueCard, bookingsCard, pies, bottom)) {
            n.setOpacity(0);
            n.setTranslateY(18);
            FadeTransition f = new FadeTransition(Duration.millis(400), n);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(480), n);
            t.setToY(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
            ParallelTransition both = new ParallelTransition(f, t);
            both.setDelay(Duration.millis(80L * i++));
            both.play();
        }
    }

    // =================================================================
    // Data
    // =================================================================

    public void refreshData() {
        // "Right now" (unchanged wording)
        total.setText("Total Rooms: " + HotelData.rooms.size());
        available.setText("Available Rooms: " + HotelData.countRooms("Available"));
        reserved.setText("Reserved Rooms: " + HotelData.countRooms("Reserved"));
        occupied.setText("Occupied Rooms: " + HotelData.countRooms("Occupied"));
        revenue.setText("Recorded Revenue: " + Ui.money(HotelData.getRevenue()));
        if (!revenue.getStyleClass().contains("report-revenue")) revenue.getStyleClass().add("report-revenue");

        yearLabel.setText(String.valueOf(year));
        refreshPeople();

        // KPIs
        double[] y = HotelData.yearSummary(year);
        double rev = y[4];   // booking value
        int bookings = (int) y[1];
        long nights = (long) y[2];
        int cancelled = (int) y[3];
        countUp(kRevenue, rev, true);
        double[] last = HotelData.yearSummary(year - 1);
        if (last[4] > 0) {
            double change = (rev - last[4]) / last[4] * 100;
            kRevenueNote.setText(String.format("%s%.0f%% vs %d", change >= 0 ? "▲ " : "▼ ", Math.abs(change), year - 1));
        } else {
            kRevenueNote.setText("Value of bookings in " + year);
        }
        kBookings.setText(String.valueOf(bookings));
        kNights.setText(String.valueOf(nights));
        kRate.setText(nights > 0 ? Ui.money(rev / nights) : Ui.money(0));
        LocalDate first = LocalDate.of(year, 1, 1);
        LocalDate lastDay = year == LocalDate.now().getYear() ? LocalDate.now() : LocalDate.of(year, 12, 31);
        long days = Math.max(1, ChronoUnit.DAYS.between(first, lastDay) + 1);
        double occupancy = HotelData.rooms.isEmpty() ? 0 : nights * 100.0 / (HotelData.rooms.size() * days);
        kOccupancy.setText(year > LocalDate.now().getYear() ? "—" : String.format("%.1f%%", Math.min(100, occupancy)));
        int allBookings = bookings + cancelled;
        kCancel.setText(allBookings == 0 ? "0%" : String.format("%.0f%%", cancelled * 100.0 / allBookings));

        // Monthly series
        double[] monthRevenue = new double[12];
        int[] monthBookings = new int[12];
        Map<String, Double> byType = new LinkedHashMap<>();
        Map<Integer, double[]> byRoom = new HashMap<>();   // room -> [revenue, nights]
        for (HotelData.Reservation r : HotelData.reservations) {
            LocalDate in;
            try {
                in = LocalDate.parse(r.checkIn);
            } catch (Exception ex) {
                continue;
            }
            if (in.getYear() != year || r.status.equalsIgnoreCase("Cancelled")) continue;
            int m = in.getMonthValue() - 1;
            double value = HotelData.getTotalBill(r.id);   // what the booking is worth
            monthRevenue[m] += value;
            monthBookings[m]++;
            HotelData.Room room = HotelData.findRoom(r.roomNumber);
            String type = room == null ? "Other" : room.type;
            byType.merge(type, value, Double::sum);
            double[] agg = byRoom.computeIfAbsent(r.roomNumber, k -> new double[2]);
            agg[0] += value;
            agg[1] += Receipt.nights(r);
        }

        System.arraycopy(monthRevenue, 0, monthValue, 0, 12);
        System.arraycopy(monthBookings, 0, monthCount, 0, 12);
        updateStock();

        XYChart.Series<String, Number> bookSeries = new XYChart.Series<>();
        for (int m = 0; m < 12; m++) {
            String label = Month.of(m + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            XYChart.Data<String, Number> point = new XYChart.Data<>(label, monthBookings[m]);
            String tip2 = label + " " + year + ": " + monthBookings[m] + " bookings";
            point.nodeProperty().addListener((obs, o, node) -> { if (node != null) Tooltip.install(node, new Tooltip(tip2)); });
            bookSeries.getData().add(point);
        }
        bookingsChart.getData().setAll(List.of(bookSeries));

        // Pies (with our own legends)
        List<PieChart.Data> typeSlices = new ArrayList<>();
        typeLegend.getChildren().clear();
        int ci = 0;
        for (Map.Entry<String, Double> e : byType.entrySet()) {
            if (e.getValue() <= 0) continue;
            String color = PALETTE[ci++ % PALETTE.length];
            typeSlices.add(new PieChart.Data(e.getKey(), e.getValue()));
            double share = rev <= 0 ? 0 : e.getValue() * 100 / rev;
            typeLegend.getChildren().add(legendRow(color, e.getKey(), Ui.money(e.getValue()), Math.round(share) + "%"));
        }
        if (typeSlices.isEmpty()) typeLegend.getChildren().add(mutedLabel("No bookings in " + year + "."));
        typeChart.setData(FXCollections.observableArrayList(typeSlices));

        List<PieChart.Data> statusSlices = new ArrayList<>();
        statusLegend.getChildren().clear();
        int roomCount = Math.max(1, HotelData.rooms.size());
        for (String st : new String[]{"Available", "Reserved", "Occupied", "Maintenance"}) {
            int c = HotelData.countRooms(st);
            if (c == 0) continue;
            statusSlices.add(new PieChart.Data(st, c));
            statusLegend.getChildren().add(legendRow(statusColour(st), st, c + (c == 1 ? " room" : " rooms"),
                    Math.round(c * 100.0 / roomCount) + "%"));
        }
        statusChart.setData(FXCollections.observableArrayList(statusSlices));

        // Top rooms
        topRooms.getChildren().clear();
        List<Map.Entry<Integer, double[]>> ranked = new ArrayList<>(byRoom.entrySet());
        ranked.sort((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0]));
        double best = ranked.isEmpty() ? 1 : Math.max(1, ranked.get(0).getValue()[0]);
        int rank = 1;
        for (Map.Entry<Integer, double[]> e : ranked.subList(0, Math.min(5, ranked.size()))) {
            topRooms.getChildren().add(topRow(rank++, e.getKey(), e.getValue()[0], (long) e.getValue()[1], e.getValue()[0] / best));
        }
        if (ranked.isEmpty()) {
            Label none = new Label("No stays recorded for " + year + ".");
            none.getStyleClass().add("summary-muted");
            topRooms.getChildren().add(none);
        }
        Platform.runLater(this::colourCharts);
    }

    /** Give the donut slices the same colours as their legends. */
    private void colourCharts() {
        int i = 0;
        for (PieChart.Data d : typeChart.getData()) {
            if (d.getNode() != null) d.getNode().setStyle("-fx-pie-color: " + PALETTE[i % PALETTE.length] + ";");
            i++;
        }
        for (PieChart.Data d : statusChart.getData()) {
            if (d.getNode() != null) d.getNode().setStyle("-fx-pie-color: " + statusColour(d.getName()) + ";");
        }
    }

    private static String statusColour(String status) {
        return switch (status) {
            case "Available" -> "#31d158";
            case "Reserved" -> "#ff9f0a";
            case "Occupied" -> "#0a84ff";
            default -> "#8e8e93";
        };
    }

    /** One legend line: colour dot, name, value and percentage. */
    private static Node legendRow(String color, String name, String value, String pct) {
        Region dot = new Region();
        dot.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 6;");
        dot.setMinSize(12, 12);
        dot.setMaxSize(12, 12);
        Label n = new Label(name);
        n.getStyleClass().add("legend-name");
        Label v = new Label(value);
        v.getStyleClass().add("legend-value");
        VBox text = new VBox(1, n, v);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        Label p = new Label(pct);
        p.getStyleClass().add("legend-pct");
        HBox row = new HBox(10, dot, text, g, p);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinWidth(200);
        return row;
    }

    private static Label mutedLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("summary-muted");
        return l;
    }

    // =================================================================
    // Stock-style revenue card
    // =================================================================

    private Node stockCard() {
        Label title = new Label("Booking revenue");
        title.getStyleClass().add("step-title");
        Label sub = new Label("Value of bookings by the month the stay starts. Click a month to see how it did.");
        sub.getStyleClass().add("summary-muted");
        stockVerdict.getStyleClass().add("stock-verdict");
        stockVerdict.setId("stock-verdict");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox top = new HBox(10, new VBox(2, title, sub), g, stockVerdict);
        top.setAlignment(Pos.TOP_LEFT);

        stockMonth.getStyleClass().add("stock-month");
        stockValue.getStyleClass().add("stock-value");
        stockValue.setId("stock-value");
        stockChange.getStyleClass().add("stock-change");
        stockChange.setId("stock-change");
        HBox price = new HBox(14, stockValue, stockChange);
        price.setAlignment(Pos.BASELINE_LEFT);
        stockStory.getStyleClass().add("stock-story");
        stockStory.setWrapText(true);
        stockStory.setMinHeight(USE_PREF_SIZE);
        stockStory.setId("stock-story");

        monthStrip.setAlignment(Pos.CENTER_LEFT);
        monthStrip.setId("month-strip");

        VBox box = new VBox(12, top, stockMonth, price, stockStory, stockChart, monthStrip);
        box.getStyleClass().addAll("apple-card", "chart-card", "stock-card");
        return box;
    }

    /** Rebuild the line and the month strip from monthValue / monthCount. */
    private void updateStock() {
        LocalDate now = LocalDate.now();
        lastMonth = year < now.getYear() ? 11 : year == now.getYear() ? now.getMonthValue() - 1 : -1;
        if (shownYear != year) {
            shownYear = year;
            // Default: last month (e.g. November when it's December); otherwise December of a past year.
            selectedMonth = year == now.getYear() ? Math.max(0, lastMonth - 1) : 11;
        }
        selectedMonth = Math.min(selectedMonth, Math.max(0, lastMonth));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        stockPoints.clear();
        for (int m = 0; m <= lastMonth; m++) {
            String label = Month.of(m + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            XYChart.Data<String, Number> point = new XYChart.Data<>(label, monthValue[m]);
            final int month = m;
            String tip = label + " " + year + ": " + Ui.money(monthValue[m]) + " \u00b7 " + monthCount[m] + " bookings";
            point.nodeProperty().addListener((obs, o, node) -> {
                if (node == null) return;
                Tooltip.install(node, new Tooltip(tip));
                node.setOnMouseClicked(e -> selectMonth(month));
                node.setCursor(javafx.scene.Cursor.HAND);
                if (month == selectedMonth) node.getStyleClass().add("selected-point");
            });
            series.getData().add(point);
            stockPoints.add(point);
        }
        stockChart.getData().setAll(List.of(series));

        // Green when the year is going up, red when it is going down (first vs last month with bookings).
        int firstWith = -1, lastWith = -1;
        for (int m = 0; m <= lastMonth; m++) {
            if (monthValue[m] > 0) {
                if (firstWith < 0) firstWith = m;
                lastWith = m;
            }
        }
        boolean up = firstWith < 0 || monthValue[lastWith] >= monthValue[firstWith];
        stockChart.getStyleClass().removeAll("trend-up", "trend-down");
        stockChart.getStyleClass().add(up ? "trend-up" : "trend-down");

        // Month strip
        monthStrip.getChildren().clear();
        for (int m = 0; m < 12; m++) {
            String label = Month.of(m + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            Label name = new Label(label);
            name.getStyleClass().add("rev-month");
            Label value = new Label(m <= lastMonth ? shortMoney(monthValue[m]) : "\u2014");
            value.getStyleClass().add("rev-value");
            Label change = new Label();
            change.getStyleClass().add("rev-change");
            VBox cell = new VBox(2, name, value, change);
            cell.setAlignment(Pos.CENTER);
            cell.getStyleClass().add("rev-cell");
            cell.setId("strip-" + label.toLowerCase());
            HBox.setHgrow(cell, Priority.ALWAYS);
            cell.setMaxWidth(Double.MAX_VALUE);
            if (m <= lastMonth) {
                double pct = changePct(m);
                if (Double.isNaN(pct)) {
                    change.setText("\u2022");
                    cell.getStyleClass().add("flat");
                } else {
                    change.setText((pct >= 0 ? "\u25b2 " : "\u25bc ") + String.format("%.0f%%", Math.abs(pct)));
                    cell.getStyleClass().add(pct >= 0 ? "up" : "down");
                }
                final int month = m;
                cell.setOnMouseClicked(e -> selectMonth(month));
            } else {
                cell.getStyleClass().add("future");
            }
            monthStrip.getChildren().add(cell);
        }
        selectMonth(selectedMonth);
    }

    /** Front-desk sales, team performance and returning customers for the chosen year. */
    private void refreshPeople() {
        PeopleReports.fillSales(salesBody, year);
        PeopleReports.fillTeam(teamBody, year, teamSearch.getText());
        PeopleReports.fillReturning(guestBody, year, allGuests, () -> { allGuests = !allGuests; refreshPeople(); });
    }

    /** % change versus the month before (NaN when there is nothing to compare). */
    private double changePct(int m) {
        double prev = m == 0 ? previousDecember() : monthValue[m - 1];
        if (prev <= 0) return monthValue[m] > 0 && m > 0 ? 100 : Double.NaN;
        return (monthValue[m] - prev) / prev * 100;
    }

    private double previousDecember() {
        double total = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equalsIgnoreCase("Cancelled")) continue;
            try {
                LocalDate in = LocalDate.parse(r.checkIn);
                if (in.getYear() == year - 1 && in.getMonthValue() == 12) total += HotelData.getTotalBill(r.id);
            } catch (Exception ignored) {
                // skip unreadable dates
            }
        }
        return total;
    }

    /** Show the chosen month: value, change, and whether it was a high or low month. */
    private void selectMonth(int m) {
        if (lastMonth < 0) {
            stockMonth.setText(String.valueOf(year).toUpperCase());
            stockValue.setText(Ui.money(0));
            stockChange.setText("");
            stockVerdict.setText("No data yet");
            stockVerdict.getStyleClass().setAll("stock-verdict", "flat");
            stockStory.setText(year + " hasn't started yet.");
            return;
        }
        selectedMonth = m;
        String monthName = Month.of(m + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        stockMonth.setText((monthName + " " + year).toUpperCase());
        countUp(stockValue, monthValue[m], true);

        // Change vs previous month
        double prevValue = m == 0 ? previousDecember() : monthValue[m - 1];
        String prevName = Month.of(m == 0 ? 12 : m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
        double pct = changePct(m);
        stockChange.getStyleClass().setAll("stock-change");
        if (Double.isNaN(pct)) {
            stockChange.setText("No earlier month to compare");
            stockChange.getStyleClass().add("flat");
        } else {
            double diff = monthValue[m] - prevValue;
            stockChange.setText((diff >= 0 ? "\u25b2 +" : "\u25bc \u2212") + Ui.money(Math.abs(diff))
                    + String.format("  (%s%.1f%%)", diff >= 0 ? "+" : "\u2212", Math.abs(pct)) + "  vs " + prevName);
            stockChange.getStyleClass().add(diff >= 0 ? "up" : "down");
        }

        // High / Low / Average versus the average of months that had bookings
        double sum = 0;
        int months = 0, rankHigh = 1, rankLow = 1;
        for (int i = 0; i <= lastMonth; i++) {
            if (monthValue[i] > 0) {
                sum += monthValue[i];
                months++;
            }
            if (i != m && monthValue[i] > monthValue[m]) rankHigh++;
            if (i != m && monthValue[i] > 0 && monthValue[i] < monthValue[m]) rankLow++;
        }
        double avg = months == 0 ? 0 : sum / months;
        String verdict;
        String tone;
        if (avg <= 0 || monthValue[m] <= 0) {
            verdict = monthValue[m] <= 0 ? "No bookings" : "Average month";
            tone = "flat";
        } else {
            double vsAvg = (monthValue[m] - avg) / avg;
            if (vsAvg >= 0.10) { verdict = "High month  \u25b2"; tone = "up"; }
            else if (vsAvg <= -0.10) { verdict = "Low month  \u25bc"; tone = "down"; }
            else { verdict = "Average month"; tone = "flat"; }
        }
        stockVerdict.setText(verdict);
        stockVerdict.getStyleClass().setAll("stock-verdict", tone);

        StringBuilder story = new StringBuilder();
        story.append(monthName).append(" ").append(year).append(" brought in ").append(Ui.money(monthValue[m]))
                .append(" from ").append(monthCount[m]).append(monthCount[m] == 1 ? " booking" : " bookings");
        if (avg > 0 && monthValue[m] > 0) {
            double vsAvg = (monthValue[m] - avg) / avg * 100;
            story.append(String.format(", %.0f%% %s the monthly average of %s", Math.abs(vsAvg),
                    vsAvg >= 0 ? "above" : "below", Ui.money(avg)));
        }
        story.append('.');
        if (months > 1 && monthValue[m] > 0) {
            if (rankHigh == 1) story.append(" Best month of the year so far.");
            else if (rankLow == 1) story.append(" Lowest month of the year so far.");
            else story.append(" Ranked #").append(rankHigh).append(" of ").append(months).append(" months.");
        }
        if (year == LocalDate.now().getYear() && m == lastMonth) story.append(" (This month isn't over yet.)");
        stockStory.setText(story.toString());

        // Highlight in the strip and on the line
        for (int i = 0; i < monthStrip.getChildren().size(); i++) {
            Node cell = monthStrip.getChildren().get(i);
            cell.getStyleClass().remove("selected");
            if (i == m) cell.getStyleClass().add("selected");
        }
        for (int i = 0; i < stockPoints.size(); i++) {
            Node node = stockPoints.get(i).getNode();
            if (node == null) continue;
            node.getStyleClass().remove("selected-point");
            if (i == m) node.getStyleClass().add("selected-point");
        }
    }

    private static String shortMoney(double v) {
        if (v >= 1_000_000) return String.format("\u20b1%.1fM", v / 1_000_000);
        if (v >= 1000) return String.format("\u20b1%.0fk", v / 1000);
        return "\u20b1" + Math.round(v);
    }

    // =================================================================
    // Building blocks
    // =================================================================

    private static Label reportRow(String id) {
        Label label = new Label();
        label.setId(id);
        label.getStyleClass().add("report-row");
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private static Label kpiValue(String id) {
        Label l = new Label("0");
        l.setId(id);
        l.getStyleClass().add("metric-value");
        return l;
    }

    private static VBox kpi(String heading, Label value, String tone) {
        Region bar = new Region();
        bar.getStyleClass().addAll("kpi-bar", tone);
        bar.setMinSize(28, 4);
        bar.setMaxSize(28, 4);
        Label title = new Label(heading);
        title.getStyleClass().add("metric-heading");
        VBox box = new VBox(8, bar, title, value);
        box.getStyleClass().add("dash-tile");
        box.setPrefWidth(200);
        box.setMinWidth(180);
        return box;
    }

    private static Node card(String title, String subtitle, Node content) {
        Label t = new Label(title);
        t.getStyleClass().add("step-title");
        Label s = new Label(subtitle);
        s.getStyleClass().add("summary-muted");
        VBox box = new VBox(10, new VBox(2, t, s), content);
        box.getStyleClass().addAll("apple-card", "chart-card");
        VBox.setVgrow(content, Priority.ALWAYS);
        return box;
    }

    /** Pie chart with a hole in the middle. */
    private static Node donut(PieChart chart) {
        Region hole = new Region();
        hole.getStyleClass().add("donut-hole");
        hole.setMouseTransparent(true);
        hole.setMaxSize(110, 110);
        hole.setMinSize(110, 110);
        return new StackPane(chart, hole);
    }

    private static Node topRow(int rank, int roomNumber, double money, long nights, double fraction) {
        HotelData.Room room = HotelData.findRoom(roomNumber);
        Label r = new Label(String.valueOf(rank));
        r.getStyleClass().add("top-rank");
        r.setMinSize(26, 26);
        r.setAlignment(Pos.CENTER);
        Label name = new Label("Room " + roomNumber + (room == null ? "" : "  ·  " + room.type));
        name.getStyleClass().add("summary-value");
        Label where = new Label((room == null ? "" : room.location() + "  ·  ") + nights + (nights == 1 ? " night" : " nights"));
        where.getStyleClass().add("summary-muted");
        Region fill = new Region();
        fill.getStyleClass().add("top-bar-fill");
        fill.setMinHeight(6);
        fill.setMaxHeight(6);
        StackPane track = new StackPane(fill);
        track.getStyleClass().add("top-bar-track");
        track.setMinHeight(6);
        track.setMaxHeight(6);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        fill.maxWidthProperty().bind(track.widthProperty().multiply(Math.max(0.03, fraction)));
        VBox text = new VBox(3, name, where, track);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label amount = new Label(Ui.money(money));
        amount.getStyleClass().add("summary-total-label");
        HBox row = new HBox(12, r, text, amount);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8, 0, 8, 0));
        return row;
    }

    /** Revenue counts up for a bit of life. */
    private static void countUp(Label label, double target, boolean money) {
        javafx.beans.property.DoubleProperty v = new javafx.beans.property.SimpleDoubleProperty(0);
        v.addListener((obs, o, n) -> label.setText(money ? Ui.money(n.doubleValue()) : String.valueOf(Math.round(n.doubleValue()))));
        label.setText(money ? Ui.money(0) : "0");
        new Timeline(new KeyFrame(Duration.millis(900), new KeyValue(v, target, Interpolator.SPLINE(0.2, 0.8, 0.2, 1)))).play();
    }
}
