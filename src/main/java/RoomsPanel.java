import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class RoomsPanel extends VBox {
    private final TableView<HotelData.Room> table = Ui.table("rooms-table");
    private final Role role;

    public RoomsPanel(Main main) {
        role = main.getRole();
        Ui.page(this, "Room Availability and Management");
        boolean admin = role == Role.ADMIN;
        getChildren().add(new Label(admin ? "Manage room details and nightly rates. Room status is view only."
                : "View room details, rates, and current status."));

        table.getColumns().add(Ui.column("Room Number", 120, r -> r.number));
        table.getColumns().add(Ui.column("Room Type", 140, r -> r.type));
        table.getColumns().add(Ui.column("Building", 130, r -> r.building()));
        table.getColumns().add(Ui.column("Floor", 80, r -> r.floor()));
        table.getColumns().add(Ui.moneyColumn("Rate / Night", 160, r -> r.rate));
        table.getColumns().add(Ui.statusColumn("Status", 160, r -> r.status));

        Button add = Ui.button("Add Room", "add-room", true, this::addRoom);
        Button update = Ui.button("Update Selected Rate", "update-rate", false, this::updateRate);
        if (admin) getChildren().addAll(table, new HBox(10, add, update));
        else getChildren().add(table);
        refreshTable();
    }

    public void refreshTable() {
        java.util.List<HotelData.Room> ordered = new java.util.ArrayList<>(HotelData.rooms);
        ordered.sort(java.util.Comparator.comparingInt((HotelData.Room r) -> r.number)
                .thenComparingInt(HotelData.Room::floor));
        Ui.refresh(table, ordered);
    }

    private void addRoom() {
        if (role != Role.ADMIN) return;
        TextField number = new TextField();
        TextField type = new TextField();
        TextField rate = new TextField();
        number.setId("new-room-number");
        type.setId("new-room-type");
        rate.setId("new-room-rate");
        javafx.scene.layout.GridPane form = Ui.form();
        Ui.field(form, 0, "Room number", number, "new-room-number");
        Ui.field(form, 1, "Room type", type, "new-room-type");
        Ui.field(form, 2, "Rate per night", rate, "new-room-rate");
        if (!Ui.showForm(this, "Add Room", form)) return;

        try {
            int roomNumber = Integer.parseInt(number.getText().trim());
            double roomRate = Double.parseDouble(rate.getText().trim());
            String roomType = type.getText().trim();
            if (roomNumber <= 0 || roomRate <= 0 || roomType.isEmpty()) throw new IllegalArgumentException();
            if (HotelData.findRoom(roomNumber) != null) {
                Ui.message(this, "Room number already exists.");
                return;
            }
            HotelData.rooms.add(new HotelData.Room(roomNumber, roomType, roomRate, "Available"));
            refreshTable();
            Ui.message(this, "Room added successfully.");
        } catch (IllegalArgumentException ex) {
            Ui.message(this, "Enter a valid room number, room type, and positive rate.");
        }
    }

    private void updateRate() {
        if (role != Role.ADMIN) return;
        HotelData.Room selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.message(this, "Please select a room.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog(String.valueOf(selected.rate));
        dialog.setTitle("Update Room Rate");
        dialog.setHeaderText(null);
        dialog.setContentText("New rate per night:");
        Ui.prepareDialog(dialog, this);
        dialog.showAndWait().ifPresent(value -> {
            try {
                double newRate = Double.parseDouble(value.trim());
                if (newRate <= 0) throw new NumberFormatException();
                selected.rate = newRate;
                refreshTable();
                Ui.message(this, "Room rate updated.");
            } catch (NumberFormatException ex) {
                Ui.message(this, "Enter a valid positive amount.");
            }
        });
    }

}
