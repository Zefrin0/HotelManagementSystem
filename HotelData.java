
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class HotelData {

    public static class Room {
        int number;
        String type;
        double rate;
        String status;

        Room(int number, String type, double rate, String status) {
            this.number = number;
            this.type = type;
            this.rate = rate;
            this.status = status;
        }
    }

    public static class Reservation {
        int id;
        String guest;
        String contact;
        String email;
        int roomNumber;
        String checkIn;
        String checkOut;
        String status;
        double payment;
        double fine;
        double ratePerNight;

        // Original constructor retained for compatibility
        Reservation(int id, String guest, String contact, int roomNumber,
                    String checkIn, String checkOut) {
            this(id, guest, contact, "", roomNumber,
                 checkIn, checkOut, 0);
        }

        Reservation(int id, String guest, String contact, String email,
                    int roomNumber, String checkIn, String checkOut,
                    double ratePerNight) {
            this.id = id;
            this.guest = guest;
            this.contact = contact;
            this.email = email;
            this.roomNumber = roomNumber;
            this.checkIn = checkIn;
            this.checkOut = checkOut;
            this.status = "Reserved";
            this.payment = 0;
            this.fine = 0;
            this.ratePerNight = ratePerNight;
        }
    }

    public static ArrayList<Room> rooms = new ArrayList<>();
    public static ArrayList<Reservation> reservations = new ArrayList<>();
    public static int nextReservationId = 1001;

    static {
        rooms.add(new Room(101, "Single", 1500, "Available"));
        rooms.add(new Room(102, "Double", 2000, "Available"));
        rooms.add(new Room(103, "Deluxe", 3500, "Available"));
        rooms.add(new Room(104, "Suite", 5000, "Available"));
        rooms.add(new Room(105, "Single", 1500, "Available"));
    }

    public static Room findRoom(int number) {
        for (Room room : rooms) {
            if (room.number == number) {
                return room;
            }
        }
        return null;
    }

    public static Reservation findReservation(int id) {
        for (Reservation reservation : reservations) {
            if (reservation.id == id) {
                return reservation;
            }
        }
        return null;
    }

    // Checks whether two booking periods overlap
    private static boolean hasConflict(int roomNumber,
                                       LocalDate checkIn,
                                       LocalDate checkOut,
                                       int ignoredReservationId) {

        for (Reservation reservation : reservations) {

            if (reservation.roomNumber != roomNumber
                    || reservation.id == ignoredReservationId) {
                continue;
            }

            if (reservation.status.equalsIgnoreCase("Cancelled")
                    || reservation.status.equalsIgnoreCase("Checked Out")) {
                continue;
            }

            LocalDate existingIn = LocalDate.parse(reservation.checkIn);
            LocalDate existingOut = LocalDate.parse(reservation.checkOut);

            boolean overlaps = checkIn.isBefore(existingOut)
                    && checkOut.isAfter(existingIn);

            if (overlaps) {
                return true;
            }
        }

        return false;
    }

    // 1. Gets rooms available for the selected dates
    public static ArrayList<Room> getAvailableRooms(
            LocalDate checkIn, LocalDate checkOut) {

        ArrayList<Room> availableRooms = new ArrayList<>();

        if (checkIn == null || checkOut == null
                || !checkOut.isAfter(checkIn)) {
            return availableRooms;
        }

        for (Room room : rooms) {

            if (room.status.equalsIgnoreCase("Maintenance")
                    || room.status.equalsIgnoreCase("Unavailable")) {
                continue;
            }

            if (!hasConflict(room.number, checkIn, checkOut, -1)) {
                availableRooms.add(room);
            }
        }

        return availableRooms;
    }

    // 2. Creates a new reservation
    public static Reservation createReservation(
            String guest, String phone, String email,
            int roomNumber, String checkIn, String checkOut) {

        Room room = findRoom(roomNumber);

        if (room == null || room.status.equalsIgnoreCase("Maintenance")
                || room.status.equalsIgnoreCase("Unavailable")) {
            return null;
        }

        try {
            LocalDate in = LocalDate.parse(checkIn);
            LocalDate out = LocalDate.parse(checkOut);

            if (in.isBefore(LocalDate.now()) || !out.isAfter(in)) {
                return null;
            }

            if (hasConflict(roomNumber, in, out, -1)) {
                return null;
            }

            Reservation reservation = new Reservation(
                    nextReservationId++,
                    guest,
                    phone,
                    email,
                    roomNumber,
                    checkIn,
                    checkOut,
                    room.rate
            );

            reservations.add(reservation);
            refreshRoomStatus(roomNumber);

            return reservation;

        } catch (Exception ex) {
            return null;
        }
    }

    // 3. Finds a reservation using its ID and email
    public static Reservation lookupBooking(int id, String email) {

        for (Reservation reservation : reservations) {

            if (reservation.id == id
                    && reservation.email != null
                    && reservation.email.equalsIgnoreCase(email.trim())) {
                return reservation;
            }
        }

        return null;
    }

    // 4. Calculates the total reservation bill
    public static double getTotalBill(int reservationId) {

        Reservation reservation = findReservation(reservationId);

        if (reservation == null) {
            return 0;
        }

        try {
            LocalDate in = LocalDate.parse(reservation.checkIn);
            LocalDate out = LocalDate.parse(reservation.checkOut);

            long nights = ChronoUnit.DAYS.between(in, out);

            if (nights <= 0) {
                return 0;
            }

            double rate = reservation.ratePerNight;

            if (rate <= 0) {
                Room room = findRoom(reservation.roomNumber);

                if (room == null) {
                    return 0;
                }

                rate = room.rate;
            }

            return nights * rate + reservation.fine;

        } catch (Exception ex) {
            return 0;
        }
    }

    // 5. Changes reservation dates if the room is available
    public static String changeDates(
            int reservationId,
            LocalDate newCheckIn,
            LocalDate newCheckOut) {

        Reservation reservation = findReservation(reservationId);

        if (reservation == null) {
            return "Reservation not found.";
        }

        if (!reservation.status.equalsIgnoreCase("Reserved")) {
            return "Only reserved bookings can have their dates changed.";
        }

        if (newCheckIn == null || newCheckOut == null
                || !newCheckOut.isAfter(newCheckIn)) {
            return "Please select valid check-in and check-out dates.";
        }

        if (newCheckIn.isBefore(LocalDate.now())) {
            return "Check-in cannot be in the past.";
        }

        if (hasConflict(reservation.roomNumber, newCheckIn,
                newCheckOut, reservationId)) {
            return "This room is not available for the selected dates.";
        }

        reservation.checkIn = newCheckIn.toString();
        reservation.checkOut = newCheckOut.toString();
        refreshRoomStatus(reservation.roomNumber);

        return null;
    }

    // 6. Updates reservation status
    public static boolean updateReservationStatus(
            int reservationId, String newStatus) {

        Reservation reservation = findReservation(reservationId);

        if (reservation == null || newStatus == null
                || newStatus.isBlank()) {
            return false;
        }

        reservation.status = newStatus;
        refreshRoomStatus(reservation.roomNumber);
        return true;
    }

    private static void refreshRoomStatus(int roomNumber) {
        Room room = findRoom(roomNumber);
        if (room == null || room.status.equalsIgnoreCase("Maintenance")
                || room.status.equalsIgnoreCase("Unavailable")) return;

        LocalDate today = LocalDate.now();
        String status = "Available";
        for (Reservation item : reservations) {
            if (item.roomNumber != roomNumber) continue;
            if (item.status.equalsIgnoreCase("Cancelled")
                    || item.status.equalsIgnoreCase("Checked Out")) continue;
            LocalDate in = LocalDate.parse(item.checkIn);
            LocalDate out = LocalDate.parse(item.checkOut);
            if (!today.isBefore(in) && today.isBefore(out)) {
                status = item.status.equalsIgnoreCase("Checked In") ? "Occupied" : "Reserved";
                if (status.equals("Occupied")) break;
            }
        }
        room.status = status;
    }


    public static boolean updateGuestName(int reservationId, String newName) {
        Reservation reservation = findReservation(reservationId);
        if (reservation == null || newName == null || newName.isBlank()) return false;
        reservation.guest = newName.trim();
        return true;
    }

    public static String extendStay(int reservationId, LocalDate newCheckOut) {
        Reservation reservation = findReservation(reservationId);
        if (reservation == null) return "Reservation not found.";
        if (!reservation.status.equalsIgnoreCase("Reserved")
                && !reservation.status.equalsIgnoreCase("Checked In")) {
            return "Only Reserved or Checked In reservations can be extended.";
        }
        if (newCheckOut == null) return "Choose a valid check-out date.";

        LocalDate currentOut = LocalDate.parse(reservation.checkOut);
        LocalDate currentIn = LocalDate.parse(reservation.checkIn);
        if (!newCheckOut.isAfter(currentOut)) {
            return "The new check-out date must be later than the current date.";
        }
        if (hasConflict(reservation.roomNumber, currentIn, newCheckOut, reservationId)) {
            return "The room is not available for all of those extra nights.";
        }

        reservation.checkOut = newCheckOut.toString();
        refreshRoomStatus(reservation.roomNumber);
        return null;
    }

    public static boolean addFine(int reservationId, double amount) {
        Reservation reservation = findReservation(reservationId);
        if (reservation == null || amount <= 0) return false;
        reservation.fine += amount;
        return true;
    }

    public static int countRooms(String status) {
        int count = 0;

        for (Room room : rooms) {
            if (room.status.equals(status)) {
                count++;
            }
        }

        return count;
    }

    public static double getRevenue() {
        double total = 0;

        for (Reservation reservation : reservations) {
            total += reservation.payment;
        }

        return total;
    }
}
