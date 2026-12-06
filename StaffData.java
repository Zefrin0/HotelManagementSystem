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

    public record Staff(String name, String job, Shift shift, boolean onLeave) {
        public String status(LocalTime now) {
            String manual = OVERRIDES.get(name);
            if (manual != null) return manual;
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

    public static final List<Staff> TEAM = List.of(
            new Staff("Andrea Villanueva", "General Manager", Shift.MORNING, false),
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
            new Staff("Joanna Garcia", "Accountant", Shift.MORNING, true));
}
