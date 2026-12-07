import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * Data that only the Manager role uses: monthly targets, the weekly roster (shift changes for a day)
 * and the handover notes. Saved by DataStore as one object.
 */
public final class ManagerData {
    private ManagerData() { }

    /** Everything the Manager hub keeps between runs. */
    public static final class State implements Serializable {
        private static final long serialVersionUID = 1L;
        double revenueTarget = 250_000;
        int bookingsTarget = 30;
        int occupancyTarget = 70;   // percent
        /** "Name|2026-12-07" -> "Morning" / "Afternoon" / "Night" / "Off". */
        LinkedHashMap<String, String> roster = new LinkedHashMap<>();
        ArrayList<Note> notes = new ArrayList<>();
    }

    /** A handover note: what the next shift needs to know. */
    public static final class Note implements Serializable {
        private static final long serialVersionUID = 1L;
        final String at;
        final String by;
        final String priority;   // Normal / Important / Urgent
        final String text;
        boolean done;
        String doneBy = "";

        Note(String by, String priority, String text) {
            this.at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH));
            this.by = by;
            this.priority = priority;
            this.text = text;
        }
    }

    public static State state = new State();

    static {
        state.notes.add(new Note("Sofia Reyes", "Important",
                "Room 305 aircon was fixed this morning. Please check with the guest at check-in that it's cool enough."));
        state.notes.add(new Note("Sofia Reyes", "Normal",
                "Weekend group of 12 arrives Friday. Housekeeping: rooms 401 to 406 ready by 1:00 PM."));
    }

    public static final List<String> SHIFTS = List.of("Morning", "Afternoon", "Night", "Off");

    private static String key(String name, LocalDate day) {
        return name + "|" + day;
    }

    /** What this person works on that day: a change the manager made, else their usual shift, rest day or leave. */
    public static String shiftOn(StaffData.Staff s, LocalDate day) {
        String set = state.roster.get(key(s.name(), day));
        if (set != null) return set;
        if (StaffData.absentOn(s.name(), day) || s.onLeave()) return "Leave";
        if (StaffData.restDay(s) == day.getDayOfWeek()) return "Off";
        return s.shift().label;
    }

    /** True when the manager changed this day by hand. */
    public static boolean changed(StaffData.Staff s, LocalDate day) {
        return state.roster.containsKey(key(s.name(), day));
    }

    public static void setShift(StaffData.Staff s, LocalDate day, String shift) {
        if (shift == null) state.roster.remove(key(s.name(), day));
        else state.roster.put(key(s.name(), day), shift);
    }

    public static void addNote(String by, String priority, String text) {
        state.notes.add(0, new Note(by, priority, text));
    }
}
