import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saves the hotel data (rooms, reservations, next reservation number, customer accounts,
 * staff statuses set by the admin, absences, staff messages and the announcement)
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
        HashMap<String, String> passwordResets;   // new passwords from "Forgot password?"
        HashMap<String, String> staffStatus;   // statuses the admin set by hand
        ArrayList<StaffData.Absence> absences;
        LinkedHashMap<String, ArrayList<MessageStore.Message>> messages;
        HashMap<String, HashMap<String, Integer>> readMarks;
        LinkedHashMap<String, MessageStore.CustomGroup> customGroups;   // group chats people made
        LinkedHashMap<String, MessageStore.DeletedGroup> deletedGroups; // deleted groups (history for the admin)
        LinkedHashMap<String, MessageStore.GuestArchive> guestHistory;  // ended customer chats (history for the admin)
        String announcement, announcementBy, announcementAt;
        LinkedHashMap<String, StaffData.Account> staffAccounts;   // accounts the admin created
        ArrayList<String> activity;                               // permanent activity record
        ArrayList<StaffData.Removed> removed;                     // removed people/accounts, with their data
        ArrayList<StaffData.Deleted> deleted;                     // deleted for good: info sheets only
        LinkedHashMap<String, String> blocked;                    // blocked usernames -> when and by whom
        ManagerData.State manager;
        ArrayList<FeedbackStore.Feedback> feedback;
        ArrayList<AccountRequests.Request> accountRequests;       // manager -> admin account requests               // guest and (anonymous) staff feedback                                // manager hub: targets, roster, handover notes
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
        s.passwordResets = new HashMap<>(LoginPanel.passwordResets());
        s.staffStatus = new HashMap<>(StaffData.OVERRIDES);
        s.absences = new ArrayList<>(StaffData.ABSENCES);
        s.messages = new LinkedHashMap<>();
        MessageStore.CONVERSATIONS.forEach((k, v) -> s.messages.put(k, new ArrayList<>(v)));
        s.customGroups = new LinkedHashMap<>(MessageStore.CUSTOM_GROUPS);
        s.deletedGroups = new LinkedHashMap<>(MessageStore.DELETED_GROUPS);
        s.guestHistory = new LinkedHashMap<>(MessageStore.GUEST_HISTORY);
        s.readMarks = new HashMap<>();
        MessageStore.READ.forEach((k, v) -> s.readMarks.put(k, new HashMap<>(v)));
        s.announcement = StaffData.announcement;
        s.announcementBy = StaffData.announcementBy;
        s.announcementAt = StaffData.announcementAt;
        s.staffAccounts = new LinkedHashMap<>(StaffData.CREATED);
        s.activity = new ArrayList<>(StaffData.activity());
        s.removed = new ArrayList<>(StaffData.REMOVED);
        s.deleted = new ArrayList<>(StaffData.DELETED);
        s.blocked = new LinkedHashMap<>(StaffData.BLOCKED);
        s.manager = ManagerData.state;
        s.feedback = new ArrayList<>(FeedbackStore.ALL);
        s.accountRequests = new ArrayList<>(AccountRequests.ALL);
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
                    if (r.handledBy == null) r.handledBy = "";
                    if (r.collected == null) r.collected = new java.util.LinkedHashMap<>();
                    HotelData.reservations.add(r);
                }
            }
            HotelData.nextReservationId = Math.max(HotelData.nextReservationId, s.nextReservationId);
            if (s.absences != null) {
                StaffData.ABSENCES.clear();
                StaffData.ABSENCES.addAll(s.absences);
            }
            if (s.messages != null) {
                // Saved chats replace the samples; new sample chats (e.g. new department groups) stay.
                s.messages.forEach((k, v) -> MessageStore.CONVERSATIONS.put(k, new ArrayList<>(v)));
            }
            if (s.guestHistory != null) {
                MessageStore.GUEST_HISTORY.clear();
                MessageStore.GUEST_HISTORY.putAll(s.guestHistory);
            }
            if (s.deletedGroups != null) {
                MessageStore.DELETED_GROUPS.clear();
                MessageStore.DELETED_GROUPS.putAll(s.deletedGroups);
            }
            if (s.customGroups != null) {
                MessageStore.CUSTOM_GROUPS.clear();
                MessageStore.CUSTOM_GROUPS.putAll(s.customGroups);
            }
            if (s.readMarks != null) {
                MessageStore.READ.clear();
                s.readMarks.forEach((k, v) -> MessageStore.READ.put(k, new HashMap<>(v)));
            }
            if (s.announcement != null) {
                StaffData.announcement = s.announcement;
                StaffData.announcementBy = s.announcementBy == null ? "" : s.announcementBy;
                StaffData.announcementAt = s.announcementAt == null ? "" : s.announcementAt;
            }
            if (s.staffStatus != null) {
                StaffData.OVERRIDES.clear();
                StaffData.OVERRIDES.putAll(s.staffStatus);
            }
            if (s.staffAccounts != null) {
                for (StaffData.Account a : s.staffAccounts.values()) StaffData.addAccount(a);
            }
            if (s.activity != null) StaffData.restoreActivity(s.activity);
            if (s.removed != null) {
                StaffData.REMOVED.clear();
                StaffData.REMOVED.addAll(s.removed);
            }
            if (s.deleted != null) {
                StaffData.DELETED.clear();
                StaffData.DELETED.addAll(s.deleted);
            }
            StaffData.applyRemoved();
            if (s.manager != null) ManagerData.state = s.manager;
            if (s.accountRequests != null) {
                AccountRequests.ALL.clear();
                AccountRequests.ALL.addAll(s.accountRequests);
            }
            if (s.feedback != null) {
                FeedbackStore.ALL.clear();
                FeedbackStore.ALL.addAll(s.feedback);
            }
            if (s.blocked != null) {
                StaffData.BLOCKED.clear();
                StaffData.BLOCKED.putAll(s.blocked);
            }
            if (s.passwordResets != null) {
                LoginPanel.passwordResets().clear();
                LoginPanel.passwordResets().putAll(s.passwordResets);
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
