import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import java.time.LocalDate;

public class ReservationsPanel extends VBox {
    private final TableView<HotelData.Reservation> table = Ui.table("reservations-table");

    public ReservationsPanel(Main main) {
        Ui.page(this, "Manage Reservations");
        getChildren().add(new Label("Create, review, update, and cancel guest reservations."));
        table.getColumns().add(Ui.column("ID", 85, r -> r.id));
        table.getColumns().add(Ui.column("Guest", 150, r -> r.guest));
        table.getColumns().add(Ui.column("Contact", 150, r -> r.contact));
        table.getColumns().add(Ui.column("Room", 80, r -> r.roomNumber));
        table.getColumns().add(Ui.column("Check-in", 120, r -> r.checkIn));
        table.getColumns().add(Ui.column("Check-out", 120, r -> r.checkOut));
        table.getColumns().add(Ui.statusColumn("Status", 130, r -> r.status));
        table.getColumns().add(Ui.column("Approval", 130, r -> r.approved ? "Approved" : "Pending approval"));
        table.getColumns().add(Ui.column("Requests", 200, r -> r.requests == null || r.requests.isBlank() ? "\u2014" : r.requests));

        Button book = Ui.button("Book Reservation", "book-reservation", true, this::bookReservation);
        Button edit = Ui.button("Update / Extend Stay", "extend-stay", false, this::editReservation);
        Button cancel = Ui.button("Cancel Selected", "cancel-reservation", false, this::cancelReservation);
        Button approve = Ui.button("Approve Request", "approve-reservation", false, this::approveReservation);
        getChildren().addAll(table, new HBox(10, book, approve, edit, cancel));
        refreshTable();
    }

    public void refreshTable() {
        Ui.refresh(table, HotelData.reservations);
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

    private void editReservation() {
        HotelData.Reservation selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Ui.message(this, "Select a reservation first.");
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
        if (!Ui.confirm(this, "Cancel Reservation", "Cancel reservation #" + selected.id + "?")) return;
        if (!HotelData.updateReservationStatus(selected.id, "Cancelled")) {
            Ui.message(this, "Could not cancel the reservation.");
            return;
        }
        refreshTable();
        Ui.message(this, "Reservation cancelled.");
    }
}
