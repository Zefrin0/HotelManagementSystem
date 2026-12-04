import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class HotelDataTest {
    @BeforeEach
    void resetData() {
        HotelData.rooms.clear();
        HotelData.rooms.add(new HotelData.Room(101, "Single", 1500, "Available"));
        HotelData.rooms.add(new HotelData.Room(102, "Double", 2000, "Available"));
        HotelData.reservations.clear();
        HotelData.nextReservationId = 1001;
    }

    @Test
    void createsReservationAndCalculatesBill() {
        LocalDate in = LocalDate.now().plusDays(5);
        LocalDate out = in.plusDays(3);

        HotelData.Reservation reservation = HotelData.createReservation(
                "Test Guest", "09170000000", "guest@example.com",
                101, in.toString(), out.toString());

        assertNotNull(reservation);
        assertEquals(1001, reservation.id);
        assertEquals(4500.0, HotelData.getTotalBill(reservation.id));
    }

    @Test
    void preventsOverlappingReservationsButAllowsBackToBackDates() {
        LocalDate in = LocalDate.now().plusDays(5);
        LocalDate out = in.plusDays(2);

        assertNotNull(HotelData.createReservation(
                "First Guest", "09170000000", "first@example.com",
                101, in.toString(), out.toString()));

        assertNull(HotelData.createReservation(
                "Second Guest", "09171111111", "second@example.com",
                101, in.plusDays(1).toString(), out.plusDays(1).toString()));

        assertNotNull(HotelData.createReservation(
                "Next Guest", "09172222222", "next@example.com",
                101, out.toString(), out.plusDays(2).toString()));
    }

    @Test
    void looksUpBookingByIdAndEmail() {
        LocalDate in = LocalDate.now().plusDays(5);
        HotelData.Reservation reservation = HotelData.createReservation(
                "Test Guest", "09170000000", "guest@example.com",
                101, in.toString(), in.plusDays(1).toString());

        assertNotNull(HotelData.lookupBooking(reservation.id, "GUEST@example.com"));
        assertNull(HotelData.lookupBooking(reservation.id, "wrong@example.com"));
    }

    @Test
    void extendsStayOnlyWhenExtraNightsAreAvailable() {
        LocalDate in = LocalDate.now().plusDays(5);
        LocalDate out = in.plusDays(2);
        HotelData.Reservation first = HotelData.createReservation(
                "First Guest", "09170000000", "first@example.com",
                101, in.toString(), out.toString());
        HotelData.createReservation(
                "Second Guest", "09171111111", "second@example.com",
                101, out.plusDays(1).toString(), out.plusDays(3).toString());

        String conflict = HotelData.extendStay(first.id, out.plusDays(2));
        assertNotNull(conflict);
        assertEquals(out.toString(), first.checkOut);

        assertNull(HotelData.extendStay(first.id, out.plusDays(1)));
        assertEquals(out.plusDays(1).toString(), first.checkOut);
    }
}
