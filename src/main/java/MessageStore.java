import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Staff messages: one-to-one chats and the cleaners' group chat. Saved by DataStore, so
 * messages sent by one demo account (admin, receptionist, staff) are there when another signs in.
 */
public final class MessageStore {
    private MessageStore() { }

    /** Housekeeping's group chat (kept as "gc:cleaners" so saved chats still load). */
    public static final String CLEANERS_GC = "gc:cleaners";
    public static final String CLEANERS_GC_NAME = "Cleaners";

    /** One group chat per department: id -> name. */
    public static final Map<String, String> GROUPS = new LinkedHashMap<>();
    static {
        GROUPS.put(CLEANERS_GC, "Housekeeping");
        GROUPS.put("gc:frontdesk", "Front Desk");
        GROUPS.put("gc:kitchen", "Kitchen & Restaurant");
        GROUPS.put("gc:maintenance", "Maintenance & Security");
        GROUPS.put("gc:office", "Management");
    }

    /** Which department group a team member belongs to. */
    public static String groupOf(StaffData.Staff s) {
        if (s == null) return null;
        String j = s.job().toLowerCase(Locale.ROOT);
        if (j.contains("housekeeping")) return CLEANERS_GC;
        if (j.contains("receptionist") || j.contains("front desk") || j.contains("concierge")) return "gc:frontdesk";
        if (j.contains("chef") || j.contains("restaurant")) return "gc:kitchen";
        if (j.contains("maintenance") || j.contains("security")) return "gc:maintenance";
        return "gc:office";   // manager, accountant, others
    }

    // ---------- Customer chats with the front desk ("guest:<username>") ----------

    public static boolean isGuest(String id) {
        return id != null && id.startsWith("guest:");
    }

    public static String guestChat(String username) {
        return "guest:" + username;
    }

    public static String guestUser(String id) {
        return id.substring("guest:".length());
    }

    // ---------- Ended customer chats: kept as history for the admin ("gh:<n>") ----------

    public static final class GuestArchive implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String user, endedBy, endedAt;

        GuestArchive(String user, String by) {
            this.user = user;
            this.endedBy = by;
            this.endedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH));
        }
    }

    public static final Map<String, GuestArchive> GUEST_HISTORY = new LinkedHashMap<>();

    public static boolean isGuestHistory(String id) {
        return id != null && id.startsWith("gh:");
    }

    /**
     * Reset a customer chat (receptionist or admin): the customer starts fresh with the helper,
     * and the old conversation is kept as history that only the admin can open.
     */
    public static String resetGuestChat(String id, String by) {
        if (!isGuest(id)) return null;
        List<Message> old = CONVERSATIONS.remove(id);
        String user = guestUser(id);
        int n = 1;
        while (GUEST_HISTORY.containsKey("gh:" + n)) n++;
        String history = "gh:" + n;
        List<Message> kept = new ArrayList<>(old == null ? List.of() : old);
        kept.add(new Message(by, by.split(" ")[0] + " ended the chat.", LocalDateTime.now()));
        CONVERSATIONS.put(history, kept);
        GUEST_HISTORY.put(history, new GuestArchive(user, by));
        for (Map<String, Integer> marks : READ.values()) marks.remove(id);
        READ.remove(guestSender(user));
        return history;
    }

    /** Customers' messages are stored as from "@username". */
    public static String guestSender(String username) {
        return "@" + username;
    }

    /** Receptionists (front desk) and the administrator answer customer chats. */
    public static boolean answersGuests(String person) {
        return "gc:frontdesk".equals(groupOf(StaffData.find(person))) || isAdmin(person);
    }

    /** The receptionist looking after a customer chat: the latest team member who replied, or null. */
    public static String agentOf(String id) {
        List<Message> list = messages(id);
        for (int i = list.size() - 1; i >= 0; i--) {
            String from = list.get(i).from;
            if (!from.startsWith("@")) return from;
        }
        return null;
    }

    /** Customer chats, newest first (only ones with messages). */
    public static List<String> guestChats() {
        List<String> ids = new ArrayList<>();
        for (String id : CONVERSATIONS.keySet()) if (isGuest(id) && !messages(id).isEmpty()) ids.add(id);
        ids.sort((x, y) -> last(y).compareTo(last(x)));
        return ids;
    }

    public static boolean isGroup(String id) {
        return id != null && (id.startsWith("gc:") || id.startsWith("cg:") || id.startsWith("dg:"));
    }

    // ---------- Deleted groups: gone for members, kept as history for the admin ("dg:<n>") ----------

    public static final class DeletedGroup implements Serializable {
        private static final long serialVersionUID = 1L;
        public final CustomGroup group;
        public final String deletedBy, deletedAt;

        DeletedGroup(CustomGroup group, String by) {
            this.group = group;
            this.deletedBy = by;
            this.deletedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH));
        }
    }

    public static final Map<String, DeletedGroup> DELETED_GROUPS = new LinkedHashMap<>();

    public static boolean isDeletedGroup(String id) {
        return id != null && id.startsWith("dg:");
    }

    /** The admin can delete any group; others only groups they made. */
    public static boolean canDelete(String person, String id) {
        CustomGroup g = CUSTOM_GROUPS.get(id);
        return g != null && (isAdmin(person) || g.createdBy.equalsIgnoreCase(person));
    }

    /** Rename a group (the change shows in the chat). */
    public static void renameGroup(String id, String newName, String by) {
        CustomGroup g = CUSTOM_GROUPS.get(id);
        if (g == null || newName == null || newName.isBlank()) return;
        String old = g.name;
        g.name = newName.trim();
        add(id, by, by.split(" ")[0] + " renamed the group from \u201c" + old + "\u201d to \u201c" + g.name + "\u201d.", LocalDateTime.now());
    }

    /** Add people to a group (the change shows in the chat). */
    public static void addMembers(String id, List<String> people, String by) {
        CustomGroup g = CUSTOM_GROUPS.get(id);
        if (g == null) return;
        List<String> added = new ArrayList<>();
        for (String p : people) if (!g.members.contains(p)) { g.members.add(p); added.add(p); }
        if (!added.isEmpty()) add(id, by, by.split(" ")[0] + " added " + names(added) + ".", LocalDateTime.now());
    }

    /** Remove people from a group (the person who made it always stays). */
    public static void removeMembers(String id, List<String> people, String by) {
        CustomGroup g = CUSTOM_GROUPS.get(id);
        if (g == null) return;
        List<String> removed = new ArrayList<>();
        for (String p : people) if (!p.equalsIgnoreCase(g.createdBy) && g.members.remove(p)) removed.add(p);
        if (!removed.isEmpty()) {
            add(id, by, by.split(" ")[0] + " removed " + names(removed) + ".", LocalDateTime.now());
            for (String p : removed) {
                Map<String, Integer> marks = READ.get(p);
                if (marks != null) marks.remove(id);
            }
        }
    }

    private static String names(List<String> people) {
        List<String> first = new ArrayList<>();
        for (String p : people) first.add(p.split(" ")[0]);
        if (first.size() == 1) return first.get(0);
        return String.join(", ", first.subList(0, first.size() - 1)) + " and " + first.get(first.size() - 1);
    }

    /** Delete a group: members lose it, its messages move to the admin's history. Returns the history id. */
    public static String deleteGroup(String id, String by) {
        CustomGroup g = CUSTOM_GROUPS.remove(id);
        if (g == null) return null;
        int n = 1;
        while (DELETED_GROUPS.containsKey("dg:" + n)) n++;
        String history = "dg:" + n;
        DELETED_GROUPS.put(history, new DeletedGroup(g, by));
        List<Message> old = CONVERSATIONS.remove(id);
        List<Message> kept = new ArrayList<>(old == null ? List.of() : old);
        kept.add(new Message(by, by.split(" ")[0] + " deleted the group.", LocalDateTime.now()));
        CONVERSATIONS.put(history, kept);
        for (Map<String, Integer> marks : READ.values()) marks.remove(id);
        return history;
    }

    // ---------- Group chats people make themselves ("cg:<n>") ----------

    public static final class CustomGroup implements Serializable {
        private static final long serialVersionUID = 1L;
        public String name;
        public final ArrayList<String> members = new ArrayList<>();
        public final String createdBy;
        public final String createdAt;

        public CustomGroup(String name, List<String> members, String createdBy) {
            this.name = name;
            this.members.addAll(members);
            this.createdBy = createdBy;
            this.createdAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
        }
    }

    /** Group chats made by staff, receptionists or the admin: id -> group. Saved by DataStore. */
    public static final Map<String, CustomGroup> CUSTOM_GROUPS = new LinkedHashMap<>();

    public static boolean isCustom(String id) {
        return id != null && id.startsWith("cg:");
    }

    /** Make a new group chat with these members (the creator is always in it). */
    public static String createGroup(String name, List<String> members, String creator) {
        int n = 1;
        while (CUSTOM_GROUPS.containsKey("cg:" + n)) n++;
        String id = "cg:" + n;
        List<String> all = new ArrayList<>();
        all.add(creator);
        for (String m : members) if (!all.contains(m)) all.add(m);
        CUSTOM_GROUPS.put(id, new CustomGroup(name, all, creator));
        add(id, creator, creator.split(" ")[0] + " created the group \u201c" + name + "\u201d.", LocalDateTime.now());
        return id;
    }

    /** The administrator (General Manager) can open every group chat to check on it. */
    public static boolean isAdmin(String person) {
        if (person == null) return false;
        if (person.equalsIgnoreCase(StaffData.ACCOUNTS.get("admin")) && !StaffData.loginRemoved("admin")) return true;
        for (StaffData.Account a : StaffData.CREATED.values()) {   // administrators the admin added
            if (a.role == Role.ADMIN && a.name.equalsIgnoreCase(person)) return true;
        }
        return false;
    }

    public static final class Message implements Serializable {
        private static final long serialVersionUID = 1L;
        public final String from;
        public final String text;
        public final String at;   // ISO date-time

        public Message(String from, String text, LocalDateTime at) {
            this.from = from;
            this.text = text;
            this.at = at.toString();
        }

        public LocalDateTime time() {
            try {
                return LocalDateTime.parse(at);
            } catch (Exception ex) {
                return LocalDateTime.now();
            }
        }

        public String clock() {
            LocalDateTime t = time();
            if (t.toLocalDate().equals(java.time.LocalDate.now())) return t.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
            return t.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH));
        }
    }

    /** Conversation id -> messages (oldest first). */
    public static final Map<String, List<Message>> CONVERSATIONS = new LinkedHashMap<>();
    /** Person -> conversation id -> number of messages they have read. */
    public static final Map<String, Map<String, Integer>> READ = new HashMap<>();

    static {
        LocalDateTime now = LocalDateTime.now();
        add(CLEANERS_GC, "Grace Ramos", "Good morning team! Floor 5 and 6 need fresh linens today.", now.minusHours(5));
        add(CLEANERS_GC, "Edwin Cruz", "I'm on leave today, thanks Lea for covering my rooms!", now.minusHours(4).minusMinutes(40));
        add(CLEANERS_GC, "Lea Tan", "No problem! I'll start with 501 and 502.", now.minusHours(4).minusMinutes(35));
        add(CLEANERS_GC, "Grace Ramos", "Reminder: suite 701 checks in at 2 PM, please finish it first.", now.minusHours(2));
        add("gc:frontdesk", "Ramon Dizon", "Heads up: a big group checks in tomorrow at 2 PM, rooms 501 to 504.", now.minusHours(6));
        add("gc:frontdesk", "Jerome Santos", "Noted! I'll prepare the key cards before my shift.", now.minusHours(5).minusMinutes(30));
        add("gc:frontdesk", "Carla Mendoza", "Guest in 104 asked for a late check-out, I approved it until 2 PM.", now.minusHours(1));
        add("gc:kitchen", "Marco Reyes", "Breakfast buffet menu for tomorrow is posted in the kitchen.", now.minusHours(7));
        add("gc:kitchen", "Ivy Aquino", "We're low on orange juice, I'll tell purchasing.", now.minusHours(3));
        add("gc:maintenance", "Dennis Flores", "Aircon in 203 fixed. Room is ready again.", now.minusHours(4));
        add("gc:maintenance", "Ryan Castillo", "Night rounds done, all clear. Gate light near parking needs a new bulb.", now.minusHours(9));
        add("gc:office", "Joanna Garcia", "Payroll for this period is being processed.", now.minusDays(1).minusHours(2));
        add("gc:office", "Andrea Villanueva", "Thanks Joanna! Please send me the summary when it's done.", now.minusDays(1));
        add(dm("Andrea Villanueva", "Lea Tan"), "Andrea Villanueva", "Hi Lea, great job on the Sky Tower rooms this week!", now.minusDays(1));
        add(dm("Carla Mendoza", "Lea Tan"), "Carla Mendoza", "Hi! Room 104 asked for extra towels when you have a moment.", now.minusMinutes(50));
    }

    /** Id for a one-to-one chat (same for both people). */
    public static String dm(String a, String b) {
        return a.compareToIgnoreCase(b) <= 0 ? "dm:" + a + "|" + b : "dm:" + b + "|" + a;
    }

    public static List<Message> messages(String conversation) {
        return CONVERSATIONS.computeIfAbsent(conversation, k -> new ArrayList<>());
    }

    public static void add(String conversation, String from, String text, LocalDateTime at) {
        messages(conversation).add(new Message(from, text, at));
    }

    /**
     * Conversations this person can see: their department's group chat, their own one-to-one
     * chats, and (administrator only) every department's group chat.
     */
    public static List<String> conversationsFor(String person) {
        List<String> ids = new ArrayList<>();
        String own = groupOf(StaffData.find(person));
        if (own != null) ids.add(own);
        if (isAdmin(person)) {
            for (String g : GROUPS.keySet()) if (!ids.contains(g)) ids.add(g);
        }
        List<String> dms = new ArrayList<>();
        for (String id : CONVERSATIONS.keySet()) {
            if (id.startsWith("dm:") && participants(id).contains(person) && !messages(id).isEmpty()) dms.add(id);
        }
        dms.sort((x, y) -> last(y).compareTo(last(x)));   // newest first
        ids.addAll(dms);
        List<String> custom = new ArrayList<>();
        for (Map.Entry<String, CustomGroup> e : CUSTOM_GROUPS.entrySet()) {
            if (e.getValue().members.contains(person) || isAdmin(person)) custom.add(e.getKey());
        }
        custom.sort((x, y) -> last(y).compareTo(last(x)));
        ids.addAll(custom);
        if (isAdmin(person)) {
            List<String> gone = new ArrayList<>(DELETED_GROUPS.keySet());
            java.util.Collections.reverse(gone);   // newest deletion first
            ids.addAll(gone);
        }
        if (answersGuests(person)) ids.addAll(guestChats());   // customers asking for a receptionist
        if (isAdmin(person)) {
            List<String> ended = new ArrayList<>(GUEST_HISTORY.keySet());
            java.util.Collections.reverse(ended);   // newest first
            ids.addAll(ended);
        }
        return ids;
    }

    /** Can this person see this chat? */
    public static boolean canSee(String person, String id) {
        if (isGuest(id)) return answersGuests(person);
        if (isGuestHistory(id)) return isAdmin(person);
        if (isCustom(id)) return participants(id).contains(person) || isAdmin(person);   // admin can look in
        if (isDeletedGroup(id)) return isAdmin(person);   // history: admin only
        if (!isGroup(id)) return participants(id).contains(person);
        return id.equals(groupOf(StaffData.find(person))) || isAdmin(person);
    }

    private static LocalDateTime last(String id) {
        List<Message> list = messages(id);
        return list.isEmpty() ? LocalDateTime.MIN : list.get(list.size() - 1).time();
    }

    /** Remove every one-to-one chat with this person and return them (so they can be kept). */
    public static LinkedHashMap<String, ArrayList<Message>> forget(String person) {
        LinkedHashMap<String, ArrayList<Message>> taken = new LinkedHashMap<>();
        for (Iterator<Map.Entry<String, List<Message>>> it = CONVERSATIONS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, List<Message>> e = it.next();
            if (!isGroup(e.getKey()) && participants(e.getKey()).stream().anyMatch(p -> p.equalsIgnoreCase(person))) {
                taken.put(e.getKey(), new ArrayList<>(e.getValue()));
                it.remove();
            }
        }
        READ.remove(person);
        return taken;
    }

    public static List<String> participants(String id) {
        if (isGuest(id)) return List.of(guestSender(guestUser(id)));
        if (isGuestHistory(id)) {
            GuestArchive a = GUEST_HISTORY.get(id);
            return a == null ? new ArrayList<>() : List.of(guestSender(a.user));
        }
        if (isCustom(id)) {
            CustomGroup g = CUSTOM_GROUPS.get(id);
            return g == null ? new ArrayList<>() : new ArrayList<>(g.members);
        }
        if (isDeletedGroup(id)) {
            DeletedGroup d = DELETED_GROUPS.get(id);
            return d == null ? new ArrayList<>() : new ArrayList<>(d.group.members);
        }
        if (isGroup(id)) {
            List<String> names = new ArrayList<>();
            for (StaffData.Staff s : StaffData.TEAM) if (id.equals(groupOf(s))) names.add(s.name());
            return names;
        }
        return Arrays.asList(id.substring(3).split("\\|"));
    }

    /** The other person in a one-to-one chat, or the group name. */
    public static String title(String id, String me) {
        if (isGuest(id)) return guestSender(guestUser(id));
        if (isGuestHistory(id)) {
            GuestArchive a = GUEST_HISTORY.get(id);
            return a == null ? "Ended chat" : guestSender(a.user);
        }
        if (isCustom(id)) {
            CustomGroup g = CUSTOM_GROUPS.get(id);
            return g == null ? "Group" : g.name;
        }
        if (isDeletedGroup(id)) {
            DeletedGroup d = DELETED_GROUPS.get(id);
            return d == null ? "Deleted group" : d.group.name;
        }
        if (isGroup(id)) return GROUPS.getOrDefault(id, "Group");
        for (String p : participants(id)) if (!p.equalsIgnoreCase(me)) return p;
        return me;
    }

    public static int unread(String person, String id) {
        int read = READ.getOrDefault(person, Map.of()).getOrDefault(id, 0);
        int count = 0;
        List<Message> list = messages(id);
        for (int i = read; i < list.size(); i++) if (!list.get(i).from.equalsIgnoreCase(person)) count++;
        return count;
    }

    public static int unreadTotal(String person) {
        int total = 0;
        for (String id : conversationsFor(person)) {
            if (isCustom(id) && !participants(id).contains(person)) continue;   // admin view isn't "unread"
            if (isDeletedGroup(id) || isGuestHistory(id)) continue;
            total += unread(person, id);
        }
        return total;
    }

    public static void markRead(String person, String id) {
        READ.computeIfAbsent(person, k -> new HashMap<>()).put(id, messages(id).size());
    }

    /** Is this person a real demo login (so they reply themselves, not automatically)? */
    public static boolean hasLogin(String person) {
        for (Map.Entry<String, String> e : StaffData.ACCOUNTS.entrySet()) {
            if (e.getValue().equals(person) && !StaffData.loginRemoved(e.getKey())) return true;
        }
        for (StaffData.Account a : StaffData.CREATED.values()) if (a.name.equals(person)) return true;
        return false;
    }

    private static final String[] REPLIES = {
            "Got it, thanks!", "Okay, I'll take care of it.", "Sure, on my way.", "Noted — will update you later.",
            "Thanks for letting me know!", "Copy that 👍".replace("👍", "").trim(), "Will do!", "Sounds good."};

    /** A friendly automatic reply for team members who don't have a demo login. */
    public static String autoReply(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("thank")) return "You're welcome!";
        if (t.contains("?")) return "Let me check and get back to you.";
        if (t.contains("hi") || t.contains("hello")) return "Hi! What's up?";
        return REPLIES[Math.abs(text.hashCode()) % REPLIES.length];
    }
}
