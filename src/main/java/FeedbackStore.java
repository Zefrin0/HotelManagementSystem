import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Feedback from customers and from staff.
 *
 * Privacy rules:
 *  - Customer feedback keeps the customer's username and name, but only the administrator is shown them.
 *    Receptionists and managers see it as "Anonymous customer".
 *  - Staff feedback never stores who sent it (no name, no username, not even the time of day),
 *    so nobody can see who wrote it: not the manager, not the administrator.
 */
public final class FeedbackStore {
    private FeedbackStore() { }

    public static final List<String> CUSTOMER_TOPICS = List.of("Room", "Cleanliness", "Service", "Food", "Booking", "Other");
    public static final List<String> STAFF_TOPICS = List.of("Workplace", "Schedule", "Management", "Equipment", "Safety", "Suggestion", "Other");

    public static final class Reply implements Serializable {
        private static final long serialVersionUID = 1L;
        final String by;
        final String at;
        final String text;

        Reply(String by, String text) {
            this.by = by;
            this.at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH));
            this.text = text;
        }
    }

    public static final class Feedback implements Serializable {
        private static final long serialVersionUID = 1L;
        final int id;
        final boolean fromStaff;
        /** Customer only (empty for staff feedback, on purpose). */
        final String username;
        final String customerName;
        final int rating;        // 1-5
        final String topic;
        final String text;
        final String about;      // e.g. "Booking #1004 · Room 503" (customers), "" for none
        final String at;         // customers: date and time; staff: date only
        String status = "New";   // New / Seen / Resolved
        /** "Customer" or "Staff" (receptionists count as staff). Never a name. */
        String group = "";

        String group() {
            if (group != null && !group.isBlank()) return group;
            return fromStaff ? "Staff" : "Customer";
        }
        final ArrayList<Reply> replies = new ArrayList<>();

        Feedback(int id, boolean fromStaff, String username, String customerName, int rating, String topic, String text, String about) {
            this.id = id;
            this.fromStaff = fromStaff;
            this.username = fromStaff ? "" : username;
            this.customerName = fromStaff ? "" : customerName;
            this.rating = rating;
            this.topic = topic;
            this.text = text;
            this.about = about == null ? "" : about;
            this.at = fromStaff
                    ? LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
                    : LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH));
        }
    }

    public static final ArrayList<Feedback> ALL = new ArrayList<>();

    private static int nextId() {
        int max = 0;
        for (Feedback f : ALL) max = Math.max(max, f.id);
        return max + 1;
    }

    public static Feedback fromCustomer(String username, String name, int rating, String topic, String text, String about) {
        Feedback f = new Feedback(nextId(), false, username, name, rating, topic, text, about);
        ALL.add(0, f);
        return f;
    }

    /** Staff feedback: no name is passed in, so none can be saved. Receptionists count as staff. */
    public static Feedback fromStaff(String group, int rating, String topic, String text) {
        Feedback f = new Feedback(nextId(), true, "", "", rating, topic, text, "");
        f.group = group;
        ALL.add(0, f);
        return f;
    }

    public static List<Feedback> customers() {
        List<Feedback> list = new ArrayList<>();
        for (Feedback f : ALL) if (!f.fromStaff) list.add(f);
        return list;
    }

    public static List<Feedback> staff() {
        List<Feedback> list = new ArrayList<>();
        for (Feedback f : ALL) if (f.fromStaff) list.add(f);
        return list;
    }

    /** Feedback from one group: "Customer" or "Staff". */
    public static List<Feedback> group(String group) {
        List<Feedback> list = new ArrayList<>();
        for (Feedback f : ALL) if (f.group().equals(group)) list.add(f);
        return list;
    }

    public static List<Feedback> byCustomer(String username) {
        List<Feedback> list = new ArrayList<>();
        for (Feedback f : ALL) if (!f.fromStaff && f.username.equalsIgnoreCase(username)) list.add(f);
        return list;
    }

    /** Sample feedback so the pages aren't empty the first time. */
    static {
        Feedback a = new Feedback(3, false, "customer", "Demo customer", 5, "Service",
                "Carla at the front desk was so helpful with our late check-in. Thank you!", "");
        a.status = "Resolved";
        a.replies.add(new Reply("Carla Mendoza", "Thank you for staying with us! We hope to see you again soon."));
        Feedback b = new Feedback(2, false, "maria.santos", "Maria Santos", 3, "Cleanliness",
                "The room was fine but the bathroom towels were not replaced on the second day.", "");
        Feedback c = new Feedback(1, true, "", "", 4, "Schedule",
                "It would help if the weekly roster was posted a few days earlier so we can plan.", "");
        c.group = "Staff";
        Feedback d = new Feedback(4, true, "", "", 3, "Equipment",
                "The card reader at the front desk keeps freezing during busy check-ins.", "");
        d.group = "Staff";
        ALL.add(d);
        ALL.add(a);
        ALL.add(b);
        ALL.add(c);
    }
}
