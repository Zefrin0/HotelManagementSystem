
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class HotelData {

    public static class Room implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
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

        /** Floor = the hundreds digit(s) of the room number, e.g. 503 is on floor 5. */
        int floor() {
            return Math.max(1, number / 100);
        }

        /** Floors 1-4 are the Garden Wing; floor 5 and up are the Sky Tower. */
        String building() {
            return floor() >= 5 ? "Sky Tower" : "Garden Wing";
        }

        String location() {
            return building() + " \u00b7 Floor " + floor();
        }

        /** What guests get while staying in this room (see {@link HotelData#perksFor}). */
        java.util.List<String> perks() {
            return perksFor(this);
        }
    }

    // ---------- Room perks ----------
    // Names here must match the icons in RoomDetailsDrawer. Edit freely to suit your hotel.
    public static final String WIFI = "Free Wi-Fi";
    public static final String AIRCON = "Air conditioning";
    public static final String TV = "Smart TV";
    public static final String HOUSEKEEPING = "Daily housekeeping";
    public static final String POOL = "Swimming pool access";
    public static final String BREAKFAST = "Breakfast buffet";
    public static final String GYM = "Fitness gym";
    public static final String MINIBAR = "Minibar";
    public static final String BATHTUB = "Bathtub";
    public static final String LOUNGE = "Separate living area";
    public static final String SPA = "Spa voucher";
    public static final String LATE_CHECKOUT = "Late check-out (2:00 PM)";
    public static final String PICKUP = "Airport pick-up";
    public static final String CITY_VIEW = "City view";
    public static final String GARDEN_VIEW = "Garden view";
    public static final String PARKING = "Free parking";

    /** Short explanation shown under each perk. */
    public static String perkDetail(String perk) {
        return switch (perk) {
            case WIFI -> "Fast internet in your room and around the hotel.";
            case AIRCON -> "Individually controlled cooling.";
            case TV -> "Streaming apps and local channels.";
            case HOUSEKEEPING -> "Fresh towels and a tidy room every day.";
            case POOL -> "Open 6:00 AM \u2013 10:00 PM, towels provided.";
            case BREAKFAST -> "Daily buffet, 6:30 \u2013 10:00 AM, for every guest in the room.";
            case GYM -> "24-hour access with cardio and weights.";
            case MINIBAR -> "Drinks and snacks, restocked daily.";
            case BATHTUB -> "Deep soaking tub with bath amenities.";
            case LOUNGE -> "A separate sofa area for relaxing or working.";
            case SPA -> "One complimentary massage per stay.";
            case LATE_CHECKOUT -> "Stay until 2:00 PM on your last day.";
            case PICKUP -> "Free ride from the airport when you arrive.";
            case CITY_VIEW -> "Upper-floor view over the city.";
            case GARDEN_VIEW -> "Looks out over the garden and pool.";
            case PARKING -> "One free parking slot during your stay.";
            default -> "";
        };
    }

    /** Perks grow with the room type; each building adds its own view. */
    public static java.util.List<String> perksFor(Room room) {
        java.util.List<String> perks = new java.util.ArrayList<>(
                java.util.List.of(WIFI, AIRCON, TV, HOUSEKEEPING, POOL, PARKING));
        switch (room.type) {
            case "Double" -> perks.addAll(java.util.List.of(BREAKFAST));
            case "Deluxe" -> perks.addAll(java.util.List.of(BREAKFAST, GYM, MINIBAR, BATHTUB));
            case "Suite" -> perks.addAll(java.util.List.of(BREAKFAST, GYM, MINIBAR, BATHTUB, LOUNGE, SPA, LATE_CHECKOUT, PICKUP));
            default -> { }
        }
        perks.add(room.floor() >= 5 ? CITY_VIEW : GARDEN_VIEW);
        return perks;
    }

    public static class Reservation implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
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
        /** Username of the customer account that made the booking ("" for front-desk bookings). */
        String account = "";
        /** Customer bookings wait for the front desk to approve them; staff bookings are approved at once. */
        boolean approved = true;
        /** Special requests from step 4 of Book a Room (extra pillows, early check-in, ...). */
        String requests = "";
        /** How the guest paid online, e.g. "Card ending 4242" (never the full card number). */
        String paymentMethod = "";
        String paidAt = "";
        /** The staff member who made or approved this booking at the front desk ("" for none yet). */
        String handledBy = "";
        /** Payments taken at the front desk: staff name -> amount they collected. */
        java.util.LinkedHashMap<String, Double> collected = new java.util.LinkedHashMap<>();

        /** Record a front-desk payment and who took it. */
        void collect(String by, double amount) {
            if (collected == null) collected = new java.util.LinkedHashMap<>();
            if (by != null && !by.isBlank()) collected.merge(by, amount, Double::sum);
        }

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

    /** Name of the staff member signed in right now ("" for customers). Bookings and payments are credited to them. */
    public static String deskUser = "";

    static {
        // Garden Wing (floors 1-2)
        rooms.add(new Room(101, "Single", 1500, "Available"));
        rooms.add(new Room(102, "Double", 2000, "Available"));
        rooms.add(new Room(103, "Deluxe", 3500, "Available"));
        rooms.add(new Room(104, "Suite", 5000, "Available"));
        rooms.add(new Room(105, "Single", 1500, "Available"));
        rooms.add(new Room(106, "Double", 2000, "Available"));
        rooms.add(new Room(201, "Single", 1500, "Available"));
        rooms.add(new Room(202, "Double", 2000, "Available"));
        rooms.add(new Room(203, "Deluxe", 3500, "Available"));
        rooms.add(new Room(204, "Double", 2000, "Available"));
        rooms.add(new Room(205, "Single", 1500, "Maintenance"));
        // Sky Tower (floors 5-7): city views, slightly higher rates
        rooms.add(new Room(501, "Single", 1800, "Available"));
        rooms.add(new Room(502, "Double", 2400, "Available"));
        rooms.add(new Room(503, "Deluxe", 3900, "Available"));
        rooms.add(new Room(504, "Double", 2400, "Available"));
        rooms.add(new Room(601, "Deluxe", 3900, "Available"));
        rooms.add(new Room(602, "Suite", 5500, "Available"));
        rooms.add(new Room(603, "Double", 2400, "Available"));
        rooms.add(new Room(604, "Deluxe", 3900, "Available"));
        rooms.add(new Room(701, "Suite", 6500, "Available"));
        rooms.add(new Room(702, "Suite", 6500, "Available"));
    }

    // ---------- Sample history for the admin reports ----------

    /** Ids from here up are sample past stays (so they can be recognised and not added twice). */
    public static final int HISTORY_FIRST_ID = 6001;
    /** The earlier, much bigger sample history used ids 5001-6000; it is removed on start. */
    private static final int OLD_HISTORY_FIRST_ID = 5001;

    /**
     * Adds a small sample history: six one-night stays earlier this year, paid in full,
     * worth ₱10,000 altogether (so the yearly charts in Reports have a few points).
     * Skipped in tests and when the history is already there (for example after loading saved data).
     */
    public static void ensureSampleHistory() {
        if (Boolean.getBoolean("hotel.noPersist") || rooms.isEmpty()) return;
        // Remove the old ~₱547k sample history if it was saved earlier.
        reservations.removeIf(r -> r.id >= OLD_HISTORY_FIRST_ID && r.id < HISTORY_FIRST_ID);
        ensureReturningGuests();
        creditSampleHistory();
        for (Reservation r : reservations) if (r.id >= HISTORY_FIRST_ID && r.id < RETURNING_FIRST_ID) return;

        LocalDate today = LocalDate.now();
        // {month, day, room number, guest} -> rates: Single 1,500 / Double 2,000. Total = 10,000.
        Object[][] stays = {
                {1, 14, 101, "Maria Santos"},
                {3, 8, 102, "Jose Reyes"},
                {5, 20, 105, "Ana Cruz"},
                {7, 11, 201, "Mark Bautista"},
                {9, 5, 202, "Liza Garcia"},
                {11, 17, 501, "Paolo Mendoza"}};
        int id = HISTORY_FIRST_ID;
        for (Object[] stay : stays) {
            int month = (int) stay[0];
            LocalDate in = LocalDate.of(today.getYear(), month, (int) stay[1]);
            if (!in.plusDays(1).isBefore(today)) continue;   // only stays that are already over
            Room room = findRoom((int) stay[2]);
            if (room == null) continue;
            String name = (String) stay[3];
            double rate = room.type.equals("Double") ? 2000 : 1500;   // keeps the total at exactly ₱10,000
            Reservation r = new Reservation(id++, name, "0917 000 00" + String.format("%02d", id % 100),
                    name.toLowerCase().replace(' ', '.') + "@example.com", room.number,
                    in.toString(), in.plusDays(1).toString(), rate);
            r.status = "Checked Out";
            r.payment = rate;
            r.paymentMethod = "Cash at the front desk";
            reservations.add(r);
        }
        creditSampleHistory();
    }

    /** Sample returning guests (ids from here up), so Reports can show customers who keep booking. */
    public static final int RETURNING_FIRST_ID = 6051;

    private static void ensureReturningGuests() {
        for (Reservation r : reservations) if (r.id >= RETURNING_FIRST_ID && r.id < RETURNING_FIRST_ID + 50) return;
        LocalDate today = LocalDate.now();
        // {month, day, nights, room, guest}: earlier guests who came back.
        Object[][] stays = {
                {2, 20, 2, 103, "Maria Santos"},
                {6, 6, 1, 104, "Maria Santos"},
                {8, 15, 2, 203, "Jose Reyes"},
                {10, 3, 1, 502, "Maria Santos"},
                {10, 24, 1, 106, "Ana Cruz"}};
        int id = RETURNING_FIRST_ID;
        for (Object[] stay : stays) {
            LocalDate in = LocalDate.of(today.getYear(), (int) stay[0], (int) stay[1]);
            int n = (int) stay[2];
            if (!in.plusDays(n).isBefore(today)) continue;
            Room room = findRoom((int) stay[3]);
            if (room == null) continue;
            String name = (String) stay[4];
            Reservation r = new Reservation(id++, name, "0917 000 0099", name.toLowerCase().replace(' ', '.') + "@example.com",
                    room.number, in.toString(), in.plusDays(n).toString(), room.rate);
            r.status = "Checked Out";
            r.payment = room.rate * n;
            r.paymentMethod = "Cash at the front desk";
            reservations.add(r);
        }
    }

    /** Sample past stays are credited to the front-desk team, so sales by receptionist have data. */
    private static void creditSampleHistory() {
        String[] desk = {"Carla Mendoza", "Jerome Santos", "Patricia Lim", "Carla Mendoza", "Ramon Dizon", "Jerome Santos"};
        for (Reservation r : reservations) {
            if (r.id < HISTORY_FIRST_ID || (r.handledBy != null && !r.handledBy.isBlank())) continue;
            String who = desk[r.id % desk.length];
            r.handledBy = who;
            if (r.collected == null || r.collected.isEmpty()) r.collect(who, r.payment);
        }
    }

    /**
     * Year figures for Reports: [paid revenue, bookings, nights, cancellations, booking value].
     * Booking value = what the non-cancelled bookings are worth (rate x nights + fines), paid or not.
     */
    public static double[] yearSummary(int year) {
        double revenue = 0, booked = 0;
        int bookings = 0, cancelled = 0;
        long nights = 0;
        for (Reservation r : reservations) {
            LocalDate in;
            try {
                in = LocalDate.parse(r.checkIn);
            } catch (Exception ex) {
                continue;
            }
            if (in.getYear() != year) continue;
            if (r.status.equalsIgnoreCase("Cancelled")) {
                cancelled++;
                continue;
            }
            bookings++;
            revenue += r.payment;
            booked += getTotalBill(r.id);
            nights += Math.max(0, ChronoUnit.DAYS.between(in, LocalDate.parse(r.checkOut)));
        }
        return new double[]{revenue, bookings, nights, cancelled, booked};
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

    /** The first night on or after {@code from} when this room is free (skips over back-to-back bookings). */
    public static LocalDate nextFreeDate(int roomNumber, LocalDate from) {
        LocalDate day = from;
        for (int guard = 0; guard < 730 && hasConflict(roomNumber, day, day.plusDays(1), -1); guard++) day = day.plusDays(1);
        return day;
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

            if (deskUser != null && !deskUser.isBlank()) reservation.handledBy = deskUser;   // made at the front desk
            reservations.add(reservation);
            refreshRoomStatus(roomNumber);

            return reservation;

        } catch (Exception ex) {
            return null;
        }
    }

    /** Every booking made by a customer account, newest first (used by the History page). */
    public static ArrayList<Reservation> bookingsForAccount(String account) {
        ArrayList<Reservation> list = new ArrayList<>();
        if (account == null || account.isBlank()) return list;
        for (Reservation reservation : reservations) {
            if (account.equalsIgnoreCase(reservation.account)) list.add(0, reservation);
        }
        return list;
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
