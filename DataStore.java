import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Saves the hotel data (rooms, reservations, next reservation number, customer accounts and
 * staff statuses set by the admin)
 * to data/hotel-data.dat in the project folder, and loads it again when the app starts.
 *
 * Saved when someone signs out and when the app closes.
 * To start over with the sample data, delete the data folder.
 * Tests run with -Dhotel.noPersist=true so they never touch the file.
 */
public final class DataStore {
    private DataStore() { }

    private static final Path FILE = Paths.get(System.getProperty("user.dir"), "data", "hotel-data.dat");

    /** Everything that is written to disk in one object. */
    private static final class Snapshot implements Serializable {
        private static final long serialVersionUID = 1L;
        ArrayList<HotelData.Room> rooms;
        ArrayList<HotelData.Reservation> reservations;
        int nextReservationId;
        HashMap<String, String> customerAccounts;
        HashMap<String, String> staffStatus;   // statuses the admin set by hand
    }

    private static boolean disabled() {
        return Boolean.getBoolean("hotel.noPersist");
    }

    /** Write the current data. Problems are printed, never shown as a crash. */
    public static synchronized void save() {
        if (disabled()) return;
        Snapshot s = new Snapshot();
        s.rooms = new ArrayList<>(HotelData.rooms);
        s.reservations = new ArrayList<>(HotelData.reservations);
        s.nextReservationId = HotelData.nextReservationId;
        s.customerAccounts = new HashMap<>(LoginPanel.customerAccounts());
        s.staffStatus = new HashMap<>(StaffData.OVERRIDES);
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = FILE.resolveSibling("hotel-data.tmp");
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeObject(s);
            }
            Files.move(temp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            System.err.println("Could not save hotel data: " + ex.getMessage());
        }
    }

    /** Load saved data if there is any; otherwise keep the built-in sample data. */
    public static synchronized void load() {
        if (disabled() || !Files.exists(FILE)) return;
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(FILE)))) {
            Snapshot s = (Snapshot) in.readObject();
            if (s.rooms != null && !s.rooms.isEmpty()) {
                HotelData.rooms.clear();
                HotelData.rooms.addAll(s.rooms);
            }
            if (s.reservations != null) {
                HotelData.reservations.clear();
                for (HotelData.Reservation r : s.reservations) {
                    // Older save files may not have the newer fields filled in.
                    if (r.account == null) r.account = "";
                    if (r.requests == null) r.requests = "";
                    if (r.paymentMethod == null) r.paymentMethod = "";
                    if (r.paidAt == null) r.paidAt = "";
                    HotelData.reservations.add(r);
                }
            }
            HotelData.nextReservationId = Math.max(HotelData.nextReservationId, s.nextReservationId);
            if (s.staffStatus != null) {
                StaffData.OVERRIDES.clear();
                StaffData.OVERRIDES.putAll(s.staffStatus);
            }
            if (s.customerAccounts != null) {
                Map<String, String> accounts = LoginPanel.customerAccounts();
                accounts.clear();
                accounts.putAll(s.customerAccounts);
            }
        } catch (IOException | ClassNotFoundException | ClassCastException ex) {
            // The file is from a very different version of the app: start fresh, keep the old file aside.
            System.err.println("Could not read saved hotel data, using sample data: " + ex.getMessage());
            try {
                Files.move(FILE, FILE.resolveSibling("hotel-data.old"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // nothing else to do
            }
        }
    }
}
