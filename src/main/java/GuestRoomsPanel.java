import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.util.ArrayList;

public class GuestRoomsPanel extends VBox {
    private final TableView<HotelData.Room> table = Ui.table("guest-rooms-table");
    private final DatePicker arrival = new DatePicker();
    private final DatePicker departure = new DatePicker();
    private final Label feedback = new Label();
    private TableColumn<HotelData.Room, String> statusColumn;
    private final Role role;
    private String roomTypeFilter = "All types";
    private String availabilityFilter = "All availability";

    public GuestRoomsPanel(Main main) {
        role = main.getRole();
        Ui.page(this, main.getRole() == Role.CUSTOMER ? "Find your next stay" : "Room Availability");
        Label note = new Label(main.getRole() == Role.CUSTOMER
                ? "Explore room types and nightly rates. Choose check-in and check-out dates "
                + "to see only the rooms that are free for your stay."
                : "Choose dates to see which rooms are free. Filter by room type or availability; sort from the table headings.");
        note.setWrapText(true); note.getStyleClass().add("subtitle");

        arrival.setPromptText("Check-in date"); arrival.setId("browse-arrival");
        departure.setPromptText("Check-out date"); departure.setId("browse-departure");
        arrival.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isBefore(LocalDate.now()));
            }
        });
        departure.setDayCellFactory(p -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                LocalDate first = arrival.getValue() == null ? LocalDate.now().plusDays(1) : arrival.getValue().plusDays(1);
                setDisable(empty || date.isBefore(first));
            }
        });
        arrival.valueProperty().addListener((obs, o, n) -> refreshData());
        departure.valueProperty().addListener((obs, o, n) -> refreshData());

        feedback.setWrapText(true); feedback.setMinHeight(USE_PREF_SIZE); feedback.setId("browse-feedback");

        table.getColumns().add(Ui.column("Room", 100, r -> r.number));
        table.getColumns().add(Ui.column("Room type", 150, r -> r.type));
        table.getColumns().add(Ui.column("Building", 130, r -> r.building()));
        table.getColumns().add(Ui.column("Floor", 80, r -> r.floor()));
        table.getColumns().add(Ui.moneyColumn("Per night", 160, r -> r.rate));
        boolean staff = main.getRole() != Role.CUSTOMER;
        statusColumn = staff && role == Role.RECEPTIONIST
                ? Ui.editableStatusColumn("Current status", 160, r -> r.status, Ui.ROOM_STATUSES,
                        (r, status) -> changeStatus(r.number, status))
                : Ui.statusColumn("Current status", 150, r -> r.status);
        table.getColumns().add(statusColumn);

        VBox filters = new VBox();
        if (role == Role.RECEPTIONIST) filters.getChildren().add(roomFilterMenu());
        getChildren().addAll(note, new HBox(12, arrival, departure), filters, feedback, table);
        getChildren().add(Ui.button(main.getRole() == Role.CUSTOMER ? "Book a Room" : "Create Reservation",
                "room-book", true, () -> main.showPage(main.getRole() == Role.CUSTOMER ? "Book" : "Reservations")));
        refreshData();
    }

    private MenuButton roomFilterMenu() {
        MenuButton filter = new MenuButton("Filter rooms");
        filter.setId("room-filter-menu");
        Menu type = new Menu("Room type");
        for (String option : new String[]{"All types", "Single", "Double", "Deluxe", "Suite"}) {
            MenuItem item = new MenuItem(option);
            item.setOnAction(e -> { roomTypeFilter = option; refreshData(); });
            type.getItems().add(item);
        }
        Menu availability = new Menu("Availability");
        for (String option : new String[]{"All availability", "Available", "Reserved", "Occupied", "Maintenance"}) {
            MenuItem item = new MenuItem(option);
            item.setOnAction(e -> { availabilityFilter = option; refreshData(); });
            availability.getItems().add(item);
        }
        filter.getItems().addAll(type, availability);
        return filter;
    }

    /** All rooms, where an Available room booked for tonight shows as Reserved. */
    private ArrayList<HotelData.Room> currentView() {
        ArrayList<HotelData.Room> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        ArrayList<HotelData.Room> freeTonight = HotelData.getAvailableRooms(today, today.plusDays(1));
        for (HotelData.Room r : HotelData.rooms) {
            String status = r.status;
            if (status.equals("Available")) {
                boolean free = false;
                for (HotelData.Room f : freeTonight) {
                    if (f.number == r.number) free = true;
                }
                if (!free) status = "Reserved";
            }
            result.add(new HotelData.Room(r.number, r.type, r.rate, status));
        }
        return result;
    }

    /** Staff changed a room's status from the table (changes the real room). Saved straight away. */
    private void changeStatus(int number, String status) {
        if (role != Role.RECEPTIONIST) return;
        HotelData.Room room = HotelData.findRoom(number);
        if (room == null) return;
        room.status = status;
        DataStore.save();
        refreshData();
    }

    public void refreshData() {
        LocalDate in = arrival.getValue();
        LocalDate out = departure.getValue();
        feedback.getStyleClass().setAll("subtitle");
        feedback.setText("");

        // No dates (or only one) chosen: every room, with tonight's status
        if (in == null || out == null) {
            statusColumn.setText("Current status");
            Ui.refresh(table, applyRoomFilters(currentView()));
            return;
        }

        if (!out.isAfter(in)) {
            feedback.getStyleClass().setAll("form-error");
            feedback.setText("Check-out must be after check-in.");
            statusColumn.setText("Current status");
            Ui.refresh(table, applyRoomFilters(currentView()));
            return;
        }
        if (in.isBefore(LocalDate.now())) {
            feedback.getStyleClass().setAll("form-error");
            feedback.setText("Check-in cannot be in the past.");
            statusColumn.setText("Current status");
            Ui.refresh(table, applyRoomFilters(currentView()));
            return;
        }

        // Dates chosen: only rooms with no overlapping Reserved / Checked In booking
        ArrayList<HotelData.Room> free = new ArrayList<>();
        for (HotelData.Room r : HotelData.getAvailableRooms(in, out)) {
            // Free for these dates, even if occupied now by a guest leaving earlier
            free.add(new HotelData.Room(r.number, r.type, r.rate, "Available"));
        }
        statusColumn.setText("For your dates");
        Ui.refresh(table, applyRoomFilters(free));
        if (free.isEmpty()) {
            feedback.setText("No rooms are available for those dates. Try different dates.");
        }
    }

    private ArrayList<HotelData.Room> applyRoomFilters(java.util.List<HotelData.Room> rooms) {
        ArrayList<HotelData.Room> filtered = new ArrayList<>();
        for (HotelData.Room room : rooms) {
            if (!roomTypeFilter.equals("All types") && !room.type.equalsIgnoreCase(roomTypeFilter)) continue;
            if (!availabilityFilter.equals("All availability") && !room.status.equalsIgnoreCase(availabilityFilter)) continue;
            filtered.add(room);
        }
        filtered.sort(java.util.Comparator.comparingInt((HotelData.Room r) -> r.number)
                .thenComparingInt(HotelData.Room::floor));
        return filtered;
    }
}
