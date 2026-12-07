import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class ReceptionPanel extends VBox {
    private final TableView<HotelData.Reservation> table = Ui.table("reception-table");

    public ReceptionPanel(Main main) {
        Ui.page(this, "Reception Desk");
        getChildren().add(new Label("Handle guest arrivals, departures, payments, and damage charges."));
        table.getColumns().add(Ui.column("ID", 85, r -> r.id));
        table.getColumns().add(Ui.column("Guest", 160, r -> r.guest));
        table.getColumns().add(Ui.column("Room", 80, r -> r.roomNumber));
        table.getColumns().add(Ui.statusColumn("Status", 130, r -> r.status));
        table.getColumns().add(Ui.moneyColumn("Paid", 130, r -> r.payment));

        TableColumn<HotelData.Reservation, String> action = new TableColumn<>("Action");
        action.setPrefWidth(130);
        action.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(""));
        action.setCellFactory(col -> new TableCell<>() {
            private final MenuButton menu = new MenuButton("Action");
            {
                for (String item : new String[]{"Check In", "Check Out", "Record Payment", "Damage Fine"}) {
                    MenuItem option = new MenuItem(item);
                    option.setOnAction(e -> {
                        HotelData.Reservation r = getTableRow().getItem();
                        if (r == null) return;
                        table.getSelectionModel().select(r);
                        switch (item) {
                            case "Check In", "Check Out" -> updateStatus(item);
                            case "Record Payment" -> recordPayment();
                            case "Damage Fine" -> recordFine();
                        }
                    });
                    menu.getItems().add(option);
                }
            }
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                HotelData.Reservation r = empty ? null : getTableRow().getItem();
                setGraphic(r == null ? null : menu);
                if (r != null) {
                    menu.getItems().get(0).setDisable(!r.status.equals("Reserved"));
                    menu.getItems().get(1).setDisable(!r.status.equals("Checked In"));
                    boolean closed = r.status.equals("Checked Out") || r.status.equals("Cancelled");
                    menu.getItems().get(2).setDisable(closed);
                    menu.getItems().get(3).setDisable(closed);
                }
            }
        });
        table.getColumns().add(action);
        getChildren().add(table);
        refreshTable();
    }

    public void refreshTable() {
        Ui.refresh(table, HotelData.reservations);
    }

    private HotelData.Reservation selected() {
        HotelData.Reservation reservation = table.getSelectionModel().getSelectedItem();
        if (reservation == null) Ui.message(this, "Please select a reservation.");
        return reservation;
    }

    private void updateStatus(String action) {
        HotelData.Reservation r = selected();
        if (r == null) return;
        HotelData.Room room = HotelData.findRoom(r.roomNumber);

        if (action.equals("Check In")) {
            if (!r.status.equals("Reserved")) {
                Ui.message(this, "Only reserved guests can check in.");
                return;
            }
            HotelData.updateReservationStatus(r.id, "Checked In");
            if (r.handledBy == null || r.handledBy.isBlank()) r.handledBy = HotelData.deskUser;
            if (room != null) room.status = "Occupied";
        } else {
            if (!r.status.equals("Checked In")) {
                Ui.message(this, "Only checked-in guests can check out.");
                return;
            }
            HotelData.updateReservationStatus(r.id, "Checked Out");
            if (room != null) room.status = "Available";
        }
        refreshTable();
        Ui.message(this, action + " completed.");
    }

    private void recordPayment() {
        HotelData.Reservation r = selected();
        if (r == null) return;
        if (r.status.equals("Cancelled")) {
            Ui.message(this, "Cannot record payment for a cancelled reservation.");
            return;
        }
        if (r.status.equals("Checked Out")) {
            Ui.message(this, "Reservation #" + r.id + " is checked out, so it can't be changed anymore.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Record Payment");
        dialog.setHeaderText("Reservation #" + r.id + " · " + r.guest);
        dialog.setContentText("Payment amount:");
        Ui.prepareDialog(dialog, this);
        dialog.showAndWait().ifPresent(value -> {
            try {
                double amount = Double.parseDouble(value.trim());
                if (amount <= 0) throw new NumberFormatException();
                r.payment += amount;
                r.collect(HotelData.deskUser, amount);   // credited to the receptionist who took it
                if (r.handledBy == null || r.handledBy.isBlank()) r.handledBy = HotelData.deskUser;
                DataStore.save();
                refreshTable();
                Ui.message(this, "Payment recorded successfully.");
            } catch (NumberFormatException ex) {
                Ui.message(this, "Enter a valid payment amount.");
            }
        });
    }

    private void recordFine() {
        HotelData.Reservation r = selected();
        if (r == null) return;
        if (r.status.equals("Checked Out") || r.status.equals("Cancelled")) {
            Ui.message(this, "Reservation #" + r.id + " is " + r.status.toLowerCase() + ", so it can't be changed anymore.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Damage Fine");
        dialog.setHeaderText("Reservation #" + r.id + " · " + r.guest);
        dialog.setContentText("Damage fine amount:");
        Ui.prepareDialog(dialog, this);
        dialog.showAndWait().ifPresent(value -> {
            try {
                double amount = Double.parseDouble(value.trim());
                if (amount <= 0) throw new NumberFormatException();
                HotelData.addFine(r.id, amount);
                refreshTable();
                Ui.message(this, "Damage fine recorded.");
            } catch (NumberFormatException ex) {
                Ui.message(this, "Enter a valid fine amount.");
            }
        });
    }
}
