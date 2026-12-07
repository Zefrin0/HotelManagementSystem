import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDate;

public class ReservationsPanel extends VBox {
    private final TableView<HotelData.Reservation> table = Ui.table("reservations-table");

    private final MonthSummary monthSummary = new MonthSummary();

    private final TextField search = new TextField();
    private final Label countLabel = new Label();
    private String filter = "All";
    private static final String[] FILTERS = {"All", "Pending approval", "Reserved", "Checked In", "Checked Out", "Cancelled"};
    private final java.util.Map<String, ToggleButton> filterChips = new java.util.LinkedHashMap<>();

    public ReservationsPanel(Main main) {
        getStyleClass().addAll("apple-page", "reservations-page");
        setSpacing(18);

        // ---- 1. Header: title, short line, main action
        Label title = new Label("Reservations");
        title.getStyleClass().add("page-title");
        Label sub = new Label("Create, review, update and cancel guest reservations.");
        sub.getStyleClass().add("summary-muted");
        Button book = Ui.button("+  Book reservation", "book-reservation", true, this::bookReservation);
        book.getStyleClass().add("pill-primary-small");
        book.setMinWidth(Region.USE_PREF_SIZE);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox header = new HBox(12, new VBox(4, title, sub), g, book);
        header.setAlignment(Pos.CENTER_LEFT);

        // ---- 2. This month's money
        // (monthSummary)

        // ---- 3. The list: filters + search, actions for the selected booking, then the table
        HBox chips = new HBox(6);
        ToggleGroup group = new ToggleGroup();
        for (String f : FILTERS) {
            ToggleButton chip = new ToggleButton(f);
            chip.getStyleClass().add("filter-chip");
            chip.setToggleGroup(group);
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setId("res-filter-" + f.toLowerCase().replace(' ', '-'));
            chip.setSelected(f.equals(filter));
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                filter = f;
                refreshTable();
            });
            filterChips.put(f, chip);
            chips.getChildren().add(chip);
        }
        search.setPromptText("Search guest, room or #");
        search.setId("reservations-search");
        search.getStyleClass().add("accounts-search");
        search.setPrefWidth(220);
        search.textProperty().addListener((o, a, b) -> refreshTable());
        Region g2 = new Region();
        HBox.setHgrow(g2, Priority.ALWAYS);
        HBox filterRow = new HBox(10, chips, g2, search);
        filterRow.setAlignment(Pos.CENTER_LEFT);

        countLabel.getStyleClass().add("summary-muted");
        HBox actions = new HBox(countLabel);
        actions.setAlignment(Pos.CENTER_LEFT);

        table.getColumns().add(Ui.column("ID", 70, r -> r.id));
        table.getColumns().add(Ui.column("Guest", 160, r -> r.guest));
        table.getColumns().add(Ui.column("Contact", 140, r -> r.contact));
        table.getColumns().add(Ui.column("Room", 70, r -> r.roomNumber));
        table.getColumns().add(Ui.column("Check-in", 110, r -> r.checkIn));
        table.getColumns().add(Ui.column("Check-out", 110, r -> r.checkOut));
        table.getColumns().add(Ui.statusColumn("Status", 120, r -> r.status));
        table.getColumns().add(Ui.column("Approval", 130, r -> r.approved ? "Approved" : "Pending approval"));
        table.getColumns().add(Ui.column("Handled by", 140, r -> r.handledBy == null || r.handledBy.isBlank()
                ? (r.account != null && !r.account.isBlank() ? "Online" : "\u2014") : r.handledBy));
        table.getColumns().add(Ui.column("Requests", 200, r -> r.requests == null || r.requests.isBlank() ? "\u2014" : r.requests));
        TableColumn<HotelData.Reservation, String> actionColumn = new TableColumn<>("Action");
        actionColumn.setPrefWidth(125);
        actionColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(""));
        actionColumn.setCellFactory(col -> new TableCell<>() {
            private final MenuButton menu = new MenuButton("Action");
            {
                MenuItem approve = new MenuItem("Approve");
                approve.setOnAction(e -> { table.getSelectionModel().select(getTableRow().getItem()); approveReservation(); });
                MenuItem edit = new MenuItem("Update / extend");
                edit.setOnAction(e -> { table.getSelectionModel().select(getTableRow().getItem()); editReservation(); });
                MenuItem cancel = new MenuItem("Cancel");
                cancel.setOnAction(e -> { table.getSelectionModel().select(getTableRow().getItem()); cancelReservation(); });
                menu.getItems().addAll(approve, edit, cancel);
            }
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                HotelData.Reservation r = empty ? null : getTableRow().getItem();
                setGraphic(r == null ? null : menu);
                if (r != null) {
                    boolean closed = isClosed(r);
                    menu.getItems().get(0).setDisable(r.approved || closed);
                    menu.getItems().get(1).setDisable(closed);
                    menu.getItems().get(2).setDisable(closed);
                }
            }
        });
        table.getColumns().add(actionColumn);
        table.setPrefHeight(460);
        table.setMinHeight(380);
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox listCard = new VBox(12, filterRow, actions, table);
        listCard.getStyleClass().addAll("apple-card", "reservations-card");
        VBox.setVgrow(listCard, Priority.ALWAYS);

        getChildren().addAll(header, monthSummary, listCard);
        refreshTable();
    }

    public void refreshTable() {
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        java.util.List<HotelData.Reservation> shown = new java.util.ArrayList<>();
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        for (HotelData.Reservation r : HotelData.reservations) {
            String kind = !r.approved && !r.status.equalsIgnoreCase("Cancelled") ? "Pending approval" : r.status;
            counts.merge(kind, 1, Integer::sum);
            boolean match = filter.equals("All") || filter.equals(kind)
                    || filter.equals(r.status) && !filter.equals("Pending approval");
            if (!match) continue;
            if (!q.isEmpty() && !(r.guest + " " + r.roomNumber + " #" + r.id + " " + r.contact).toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
            shown.add(r);
        }
        Ui.refresh(table, shown);
        filterChips.forEach((f, chip) -> chip.setText(f.equals("All") ? "All (" + HotelData.reservations.size() + ")"
                : f + (counts.getOrDefault(f, 0) > 0 ? " (" + counts.get(f) + ")" : "")));
        countLabel.setText(shown.size() + (shown.size() == 1 ? " booking" : " bookings"));
        monthSummary.refresh();
    }

    /** Approve a customer's booking request; the guest can then pay from their receipt. */
    private void approveReservation() {
        HotelData.Reservation r = table.getSelectionModel().getSelectedItem();
        if (r == null) {
            Ui.message(this, "Select a reservation first.");
            return;
        }
        if (r.approved) {
            Ui.message(this, "Reservation #" + r.id + " is already approved.");
            return;
        }
        if (r.status.equals("Cancelled")) {
            Ui.message(this, "Reservation #" + r.id + " was cancelled.");
            return;
        }
        r.approved = true;
        if (r.handledBy == null || r.handledBy.isBlank()) r.handledBy = HotelData.deskUser;   // the receptionist who approved it
        DataStore.save();
        refreshTable();
        Ui.message(this, "Reservation #" + r.id + " approved. The guest can now pay online from their receipt.");
    }

    private void bookReservation() {
        TextField guest = new TextField();
        TextField contact = new TextField();
        TextField email = new TextField();
        TextField room = new TextField();
        TextField checkIn = new TextField();
        TextField checkOut = new TextField();
        guest.setId("guest-name");
        contact.setId("guest-contact");
        room.setId("reservation-room");
        checkIn.setId("check-in-date");
        checkOut.setId("check-out-date");

        javafx.scene.layout.GridPane form = Ui.form();
        Ui.field(form, 0, "Guest name", guest, "guest-name");
        Ui.field(form, 1, "Contact number", contact, "guest-contact");
        Ui.field(form, 2, "Email (optional)", email, "guest-email");
        Ui.field(form, 3, "Room number", room, "reservation-room");
        Ui.field(form, 4, "Check-in (YYYY-MM-DD)", checkIn, "check-in-date");
        Ui.field(form, 5, "Check-out (YYYY-MM-DD)", checkOut, "check-out-date");
        if (!Ui.showForm(this, "New Reservation", form)) return;

        try {
            int roomNumber = Integer.parseInt(room.getText().trim());
            LocalDate in = LocalDate.parse(checkIn.getText().trim());
            LocalDate out = LocalDate.parse(checkOut.getText().trim());
            HotelData.Reservation reservation = HotelData.createReservation(
                    guest.getText().trim(), contact.getText().trim(), email.getText().trim(),
                    roomNumber, in.toString(), out.toString());
            if (reservation == null) {
                Ui.message(this, "Please check the details and make sure the room is available for those dates.");
                return;
            }
            refreshTable();
            Ui.message(this, "Reservation created. ID: " + reservation.id);
        } catch (RuntimeException ex) {
            Ui.message(this, "Enter valid details. Dates must use YYYY-MM-DD.");
        }
    }

    /** Checked out or cancelled bookings are closed: no more changes. */
    private static boolean isClosed(HotelData.Reservation r) {
        return r.status.equalsIgnoreCase("Checked Out") || r.status.equalsIgnoreCase("Cancelled");
    }

    private void editReservation() {
        HotelData.Reservation selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.message(this, "Select a reservation first.");
            return;
        }
        if (isClosed(selected)) {
            Ui.message(this, "Reservation #" + selected.id + " is " + selected.status.toLowerCase()
                    + ", so it can't be changed anymore.");
            return;
        }
        PreviewForms.open(this, "Update reservation", selected, false, this::refreshTable);
    }

    private void cancelReservation() {
        HotelData.Reservation selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.message(this, "Select a reservation first.");
            return;
        }
        if (isClosed(selected)) {
            Ui.message(this, "Reservation #" + selected.id + " is " + selected.status.toLowerCase()
                    + ", so it can't be changed anymore.");
            return;
        }
        java.util.Map<String, String> info = new java.util.LinkedHashMap<>();
        info.put("Guest", selected.guest);
        info.put("Room", String.valueOf(selected.roomNumber));
        java.time.format.DateTimeFormatter shortDay = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH);
        String dates;
        try {
            java.time.LocalDate in = java.time.LocalDate.parse(selected.checkIn), out = java.time.LocalDate.parse(selected.checkOut);
            long n = java.time.temporal.ChronoUnit.DAYS.between(in, out);
            dates = in.format(shortDay) + "  \u2192  " + out.format(shortDay) + "  (" + n + (n == 1 ? " night)" : " nights)");
        } catch (Exception ex) {
            dates = selected.checkIn + " \u2192 " + selected.checkOut;
        }
        info.put("Dates", dates);
        info.put("Booking total", Ui.money(HotelData.getTotalBill(selected.id)));
        if (selected.payment > 0) info.put("Already paid", Ui.money(selected.payment) + "  \u00b7  kept in Records");
        if (!Ui.confirm(this, "Cancel reservation #" + selected.id,
                "Room " + selected.roomNumber + " will be released for these dates. This action can't be undone.", info)) return;
        if (!HotelData.updateReservationStatus(selected.id, "Cancelled")) {
            Ui.message(this, "Could not cancel the reservation.");
            return;
        }
        refreshTable();
        Ui.message(this, "Reservation cancelled.");
    }
}
