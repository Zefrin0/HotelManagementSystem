import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sample hotel team for the staff dashboard. Who is "on duty" is worked out from each
 * person's shift and the current time, unless the administrator has set it by hand
 * (On duty / Off duty / On leave) on the Dashboard.
 * Edit the list below to use your own team.
 */
public final class StaffData {
    private StaffData() { }

    public enum Shift {
        MORNING("Morning", 6, 14), AFTERNOON("Afternoon", 14, 22), NIGHT("Night", 22, 6);
        final String label;
        final int start, end;
        Shift(String label, int start, int end) { this.label = label; this.start = start; this.end = end; }

        boolean covers(LocalTime time) {
            int h = time.getHour();
            return start < end ? h >= start && h < end : h >= start || h < end;
        }

        String hours() {
            return String.format("%d:00 %s – %d:00 %s",
                    start % 12 == 0 ? 12 : start % 12, start < 12 ? "AM" : "PM",
                    end % 12 == 0 ? 12 : end % 12, end < 12 ? "AM" : "PM");
        }
    }

    /**
     * Statuses the administrator set by hand (name -> "On duty" / "Off duty" / "On leave").
     * People not in here follow their shift ("Automatic"). Saved by DataStore.
     */
    public static final Map<String, String> OVERRIDES = new HashMap<>();

    public static final List<String> STATUSES = List.of("On duty", "Off duty", "On leave");

    public record Staff(String name, String job, Shift shift, boolean onLeave) implements java.io.Serializable {
        public String status(LocalTime now) {
            String manual = OVERRIDES.get(name);
            if (manual != null) return manual;
            if (absentOn(name, java.time.LocalDate.now())) return "On leave";   // approved time off today
            if (onLeave) return "On leave";
            return shift.covers(now) ? "On duty" : "Off duty";
        }

        public boolean active(LocalTime now) {
            return status(now).equals("On duty");
        }

        /** True when the administrator set this person's status by hand. */
        public boolean manual() {
            return OVERRIDES.containsKey(name);
        }

        public String initials() {
            String[] parts = name.split(" ");
            return (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
        }
    }

    // =================================================================
    // Demo logins for staff (username -> team member)
    // =================================================================

    /** admin -> the General Manager, receptionist -> a receptionist, staff -> a housekeeper. */
    public static final Map<String, String> ACCOUNTS = Map.of(
            "admin", "Andrea Villanueva",
            "receptionist", "Carla Mendoza",
            "staff", "Lea Tan",
            "manager", "Sofia Reyes");

    /** The team member behind a login, or null. */
    public static Staff forAccount(String username) {
        if (username == null) return null;
        if (loginRemoved(username.trim().toLowerCase())) return null;
        String name = ACCOUNTS.get(username.trim().toLowerCase());
        if (name == null) {
            Account created = CREATED.get(username.trim().toLowerCase());
            if (created != null && created.role != Role.CUSTOMER) name = created.name;
        }
        return name == null ? null : find(name);
    }

    // =================================================================
    // Accounts the administrator created (staff, receptionists, admins). Saved by DataStore.
    // Customer accounts live in LoginPanel (username -> password).
    // =================================================================

    public static final class Account implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public final String username, password, name, job;
        public final Shift shift;
        public final Role role;
        public final String createdBy, createdAt;

        public Account(String username, String password, String name, String job, Shift shift, Role role, String createdBy) {
            this.username = username;
            this.password = password;
            this.name = name;
            this.job = job;
            this.shift = shift;
            this.role = role;
            this.createdBy = createdBy;
            this.createdAt = java.time.LocalDate.now().toString();
        }
    }

    public static final Map<String, Account> CREATED = new java.util.LinkedHashMap<>();

    /** Add a created account; staff accounts also join the team list. */
    public static void addAccount(Account a) {
        CREATED.put(a.username, a);
        if (a.role != Role.CUSTOMER && find(a.name) == null) TEAM.add(new Staff(a.name, a.job, a.shift, false));
    }

    // =================================================================
    // Removed people and accounts. They disappear from the system, but everything about them
    // is kept here (their logins, time off, chats and status) so the admin can look at it
    // or restore it. Saved by DataStore.
    // =================================================================

    public static final class Removed implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public final String kind;            // "Staff" or "Customer"
        public final String name;
        public Staff staff;                  // the team member (staff only)
        public final java.util.ArrayList<Account> accounts = new java.util.ArrayList<>();   // created logins
        public final java.util.ArrayList<String> demoLogins = new java.util.ArrayList<>();  // built-in logins turned off
        public final java.util.ArrayList<Absence> absences = new java.util.ArrayList<>();
        public final java.util.LinkedHashMap<String, java.util.ArrayList<MessageStore.Message>> chats = new java.util.LinkedHashMap<>();
        public String status;                // status the admin had set, if any
        public String customerUser, customerPassword;   // customers only
        public final String removedBy, removedAt;

        Removed(String kind, String name, String by) {
            this.kind = kind;
            this.name = name;
            this.removedBy = by;
            this.removedAt = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(
                    "d MMM yyyy, h:mm a", java.util.Locale.ENGLISH));
        }

        /** Usernames that belonged to this person. */
        public List<String> usernames() {
            List<String> list = new java.util.ArrayList<>(demoLogins);
            for (Account a : accounts) list.add(a.username);
            if (customerUser != null) list.add(customerUser);
            return list;
        }
    }

    public static final List<Removed> REMOVED = new java.util.ArrayList<>();

    /** Was this built-in login removed by the admin? */
    public static boolean loginRemoved(String username) {
        for (Removed r : REMOVED) if (r.demoLogins.contains(username)) return true;
        for (Deleted d : DELETED) if (d.demoLogins.contains(username)) return true;
        return false;
    }

    // =================================================================
    // Deleted for good: can't be restored. Only an info sheet is kept (Accounts > Data).
    // =================================================================

    public static final class Deleted implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public final String kind, name, job;
        public final java.util.ArrayList<String> usernames = new java.util.ArrayList<>();
        public final java.util.ArrayList<String> demoLogins = new java.util.ArrayList<>();   // stay turned off
        public final java.util.ArrayList<String> info = new java.util.ArrayList<>();         // read-only info lines
        public final String deletedBy, deletedAt;

        Deleted(Removed r, List<String> info, String by) {
            this.kind = r.kind;
            this.name = r.name;
            this.job = r.staff != null ? r.staff.job() : r.kind;
            this.usernames.addAll(r.usernames());
            this.demoLogins.addAll(r.demoLogins);
            this.info.addAll(info);
            this.deletedBy = by;
            this.deletedAt = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(
                    "d MMM yyyy, h:mm a", java.util.Locale.ENGLISH));
        }

        /** Text used by the search box. */
        public String searchText() {
            return (name + " " + job + " " + kind + " " + String.join(" ", usernames) + " " + String.join(" ", info)
                    + " " + deletedBy + " " + deletedAt).toLowerCase();
        }
    }

    public static final List<Deleted> DELETED = new java.util.ArrayList<>();

    /** Delete a removed person for good. Their time off and chats are dropped; only the info sheet stays. */
    public static Deleted deleteForGood(Removed r, List<String> info, String by) {
        REMOVED.remove(r);
        Deleted d = new Deleted(r, info, by);
        DELETED.add(d);
        return d;
    }

    /** Take a team member out of the whole system, keeping their data in REMOVED. */
    public static Removed removePerson(String name, String by) {
        Staff s = find(name);
        Removed r = new Removed("Staff", s != null ? s.name() : name, by);
        r.staff = s;
        for (Map.Entry<String, String> e : ACCOUNTS.entrySet()) {
            if (e.getValue().equalsIgnoreCase(r.name) && !loginRemoved(e.getKey())) r.demoLogins.add(e.getKey());
        }
        for (java.util.Iterator<Account> it = CREATED.values().iterator(); it.hasNext(); ) {
            Account a = it.next();
            if (a.name.equalsIgnoreCase(r.name)) {
                r.accounts.add(a);
                it.remove();
            }
        }
        r.status = OVERRIDES.remove(r.name);
        for (java.util.Iterator<Absence> it = ABSENCES.iterator(); it.hasNext(); ) {
            Absence x = it.next();
            if (x.staff.equalsIgnoreCase(r.name)) {
                r.absences.add(x);
                it.remove();
            }
        }
        for (Absence x : ABSENCES) if (x.substitute.equalsIgnoreCase(r.name)) x.substitute = "";
        r.chats.putAll(MessageStore.forget(r.name));
        TEAM.removeIf(t -> t.name().equalsIgnoreCase(r.name));
        REMOVED.add(r);
        return r;
    }

    /** A customer login removed by the admin (their bookings stay in the records). */
    public static Removed removeCustomer(String username, String password, boolean demo, String by) {
        Removed r = new Removed("Customer", demo ? "Demo customer" : username, by);
        r.customerUser = demo ? null : username;
        r.customerPassword = password;
        if (demo) r.demoLogins.add(username);
        REMOVED.add(r);
        return r;
    }

    /** Put a removed person or customer back, with all their kept data. */
    public static void restore(Removed r) {
        REMOVED.remove(r);
        if (r.kind.equals("Customer")) {
            if (r.customerUser != null) LoginPanel.customerAccounts().put(r.customerUser, r.customerPassword);
            return;
        }
        if (r.staff != null && find(r.staff.name()) == null) TEAM.add(r.staff);
        for (Account a : r.accounts) CREATED.put(a.username, a);
        if (r.status != null) OVERRIDES.put(r.name, r.status);
        ABSENCES.addAll(r.absences);
        r.chats.forEach((k, v) -> MessageStore.CONVERSATIONS.put(k, new java.util.ArrayList<>(v)));
    }

    /** After loading the saved file: make sure removed people stay removed (the built-in team is in the code). */
    static void applyRemoved() {
        for (Removed r : REMOVED) {
            if (!r.kind.equals("Staff")) continue;
            TEAM.removeIf(t -> t.name().equalsIgnoreCase(r.name));
            MessageStore.forget(r.name);
        }
        for (Deleted d : DELETED) {
            if (!d.kind.equals("Staff")) continue;
            TEAM.removeIf(t -> t.name().equalsIgnoreCase(d.name));
            MessageStore.forget(d.name);
            ABSENCES.removeIf(x -> x.staff.equalsIgnoreCase(d.name));
        }
    }

    // =================================================================
    // Blocked accounts: they keep all their data but can't sign in until the admin unblocks them.
    // =================================================================

    /** Customer service number shown to blocked users on the sign-in screen. */
    public static final String SUPPORT_PHONE = "+63 12-1234-567-8910";

    /** Blocked usernames -> "7 Dec 2026 by Andrea Villanueva". */
    public static final java.util.LinkedHashMap<String, String> BLOCKED = new java.util.LinkedHashMap<>();

    public static boolean isBlocked(String username) {
        return username != null && BLOCKED.containsKey(username.trim().toLowerCase(java.util.Locale.ROOT));
    }

    public static void block(String username, String by) {
        BLOCKED.put(username.trim().toLowerCase(java.util.Locale.ROOT), java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)) + " by " + by);
    }

    public static void unblock(String username) {
        BLOCKED.remove(username.trim().toLowerCase(java.util.Locale.ROOT));
    }

    // =================================================================
    // Activity record: status changes, removed statuses, days off set by the admin,
    // accounts created and removed. Lines are only ever added (never edited or deleted).
    // =================================================================

    private static final java.util.ArrayList<String> ACTIVITY = new java.util.ArrayList<>();

    public static void logActivity(String by, String what) {
        ACTIVITY.add(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(
                "d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)) + "  \u00b7  " + by + "  \u00b7  " + what);
    }

    /** The activity record, read-only. */
    public static List<String> activity() {
        return java.util.Collections.unmodifiableList(ACTIVITY);
    }

    /** Only used when loading the saved file. */
    static void restoreActivity(List<String> saved) {
        ACTIVITY.clear();
        ACTIVITY.addAll(saved);
    }

    public static Staff find(String name) {
        for (Staff s : TEAM) if (s.name().equalsIgnoreCase(name)) return s;
        return null;
    }

    /** True for people in the cleaners group chat. */
    public static boolean isCleaner(Staff s) {
        return s != null && s.job().toLowerCase().contains("housekeeping");
    }

    // =================================================================
    // Pay (sample rates, in pesos per day worked)
    // =================================================================

    public static double dailyRate(String job) {
        String j = job.toLowerCase();
        if (j.contains("manager")) return 2200;
        if (j.contains("supervisor") || j.contains("accountant")) return 1200;
        if (j.contains("chef")) return 1100;
        if (j.contains("lead")) return 850;
        if (j.contains("receptionist") || j.contains("concierge")) return 780;
        return 700;   // housekeeping, restaurant, maintenance, security
    }

    /** Each person's weekly day off (spread across the week by name). */
    public static java.time.DayOfWeek restDay(Staff s) {
        return java.time.DayOfWeek.of(1 + Math.abs(s.name().hashCode()) % 7);
    }

    /** One pay period (1st-15th or 16th-end of month). Deductions are simple sample percentages. */
    public record Payslip(java.time.LocalDate start, java.time.LocalDate end, java.time.LocalDate payDate,
                          int scheduled, int absent, int worked, double rate, double gross,
                          double sss, double philhealth, double pagibig, double net, boolean current) { }

    public static Payslip payslip(Staff s, java.time.LocalDate anyDay) {
        java.time.LocalDate start = anyDay.getDayOfMonth() <= 15 ? anyDay.withDayOfMonth(1) : anyDay.withDayOfMonth(16);
        java.time.LocalDate end = anyDay.getDayOfMonth() <= 15 ? anyDay.withDayOfMonth(15)
                : anyDay.withDayOfMonth(anyDay.lengthOfMonth());
        java.time.LocalDate today = java.time.LocalDate.now();
        boolean current = !today.isBefore(start) && !today.isAfter(end);
        java.time.LocalDate countTo = current ? today : end;   // current period: days so far
        int scheduled = 0, absent = 0;
        for (java.time.LocalDate d = start; !d.isAfter(countTo); d = d.plusDays(1)) {
            if (d.getDayOfWeek() == restDay(s)) continue;
            scheduled++;
            if (absentOn(s.name(), d)) absent++;
        }
        int worked = scheduled - absent;
        double rate = dailyRate(s.job());
        double gross = worked * rate;
        double sss = Math.round(gross * 0.045);
        double philhealth = Math.round(gross * 0.025);
        double pagibig = gross > 0 ? 100 : 0;
        double net = gross - sss - philhealth - pagibig;
        return new Payslip(start, end, end, scheduled, absent, worked, rate, gross, sss, philhealth, pagibig, net, current);
    }

    // =================================================================
    // Absences and substitutes
    // =================================================================

    public static final class Absence implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public String staff;
        public String date;        // yyyy-MM-dd
        public String reason;
        public String substitute;  // who covers the shift ("" if nobody yet)
        public String status;      // Pending / Approved / Declined

        /** Permanent record of every change (who, when, from -> to). Entries are only ever added. */
        private java.util.ArrayList<String> log;

        public Absence(String staff, String date, String reason, String substitute, String status) {
            this.staff = staff;
            this.date = date;
            this.reason = reason;
            this.substitute = substitute == null ? "" : substitute;
            this.status = status;
        }

        /** Change the status and add a line to the record. This is the only way the status changes. */
        public void changeStatus(String newStatus, String by) {
            String old = status;
            status = newStatus;
            addRecord(by, old + " \u2192 " + newStatus);
        }

        /** Add a line to the record (e.g. "Requested"). */
        public void addRecord(String by, String what) {
            if (log == null) log = new java.util.ArrayList<>();
            log.add(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(
                    "d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)) + "  \u00b7  " + by + "  \u00b7  " + what);
        }

        /** The record, read-only (it cannot be edited or deleted from the app). */
        public List<String> record() {
            return log == null ? List.of() : java.util.Collections.unmodifiableList(log);
        }
    }

    /** All absence / time-off requests. Saved by DataStore. */
    public static final List<Absence> ABSENCES = new java.util.ArrayList<>();

    static {
        java.time.LocalDate today = java.time.LocalDate.now();
        ABSENCES.add(new Absence("Lea Tan", today.minusDays(40).toString(), "Sick (fever)", "Grace Ramos", "Approved"));
        ABSENCES.add(new Absence("Lea Tan", today.minusDays(12).toString(), "Family matter", "Edwin Cruz", "Approved"));
        ABSENCES.add(new Absence("Edwin Cruz", today.minusDays(3).toString(), "On leave", "Lea Tan", "Approved"));
    }

    public static List<Absence> absencesFor(String name) {
        List<Absence> list = new java.util.ArrayList<>();
        for (Absence a : ABSENCES) if (a.staff.equalsIgnoreCase(name)) list.add(0, a);
        return list;
    }

    public static boolean absentOn(String name, java.time.LocalDate date) {
        for (Absence a : ABSENCES) {
            if (a.staff.equalsIgnoreCase(name) && a.status.equals("Approved") && date.toString().equals(a.date)) return true;
        }
        return false;
    }

    // =================================================================
    // Announcement shown at the top of every staff page (the admin writes it)
    // =================================================================

    public static String announcement = "Welcome to the new staff portal! Please check your shifts and messages here.";
    public static String announcementBy = "Andrea Villanueva";
    public static String announcementAt = java.time.LocalDate.now().toString();

    public static final List<Staff> TEAM = new java.util.ArrayList<>(List.of(
            new Staff("Andrea Villanueva", "General Manager", Shift.MORNING, false),
            new Staff("Sofia Reyes", "Operations Manager", Shift.MORNING, false),
            new Staff("Ramon Dizon", "Front Desk Supervisor", Shift.MORNING, false),
            new Staff("Carla Mendoza", "Receptionist", Shift.MORNING, false),
            new Staff("Jerome Santos", "Receptionist", Shift.AFTERNOON, false),
            new Staff("Patricia Lim", "Receptionist", Shift.NIGHT, false),
            new Staff("Noel Bautista", "Concierge", Shift.AFTERNOON, false),
            new Staff("Grace Ramos", "Housekeeping Lead", Shift.MORNING, false),
            new Staff("Edwin Cruz", "Housekeeping", Shift.AFTERNOON, true),
            new Staff("Lea Tan", "Housekeeping", Shift.MORNING, false),
            new Staff("Marco Reyes", "Chef", Shift.MORNING, false),
            new Staff("Ivy Aquino", "Restaurant Staff", Shift.AFTERNOON, false),
            new Staff("Dennis Flores", "Maintenance", Shift.AFTERNOON, false),
            new Staff("Ryan Castillo", "Security", Shift.NIGHT, false),
            new Staff("Joanna Garcia", "Accountant", Shift.MORNING, true)));
}
