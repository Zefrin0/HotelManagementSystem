import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Answers for the staff chat assistant. It can:
 *  - search employees by name or job ("find Carla", "search housekeeping", "who is the chef?")
 *  - list who is on duty / off duty / on leave
 *  - give booking revenue for a month or a year ("november revenue", "revenue last month",
 *    "revenue march 2026", "revenue this year"), administrators only
 *  - report pending requests, arrivals, departures and room status
 * Revenue = value of non-cancelled bookings by the month the stay starts (same as Reports).
 */
public final class StaffAssistant {
    private StaffAssistant() { }

    private static final Set<String> STOP = Set.of("find", "search", "for", "employee", "employees", "staff", "show",
            "me", "the", "a", "an", "is", "who", "whos", "who's", "named", "name", "look", "up", "lookup", "please",
            "can", "you", "of", "our", "in", "at", "works", "working", "as", "person", "about", "info", "details", "on", "job");

    public static String answer(String question, Role role) {
        String q = question.toLowerCase(Locale.ROOT).trim();
        LocalTime now = LocalTime.now();

        if (q.matches(".*\\b(hi|hello|hey|good (morning|afternoon|evening))\\b.*") && q.split("\\s+").length <= 3) {
            return "Hi! I can find employees, tell you who's on duty"
                    + (role == Role.ADMIN ? ", and give revenue for any month or year." : ", and show today's bookings.")
                    + " Try “who's on duty?” or " + (role == Role.ADMIN ? "“november revenue”." : "“find housekeeping”.");
        }
        if (q.contains("help") || q.equals("?")) return help(role);

        // ---------- Revenue ----------
        if (q.contains("revenue") || q.contains("sales") || q.contains("income") || q.contains("earn")) {
            if (role != Role.ADMIN) return "Only administrators can see revenue. Ask your manager, or sign in as admin.";
            return revenueAnswer(q);
        }

        // ---------- Duty status ----------
        if (q.contains("on duty") || q.contains("working now") || q.contains("active") || q.contains("on shift")) {
            return listByStatus("On duty", now);
        }
        if (q.contains("off duty") || q.contains("not active") || q.contains("inactive")) return listByStatus("Off duty", now);
        if (q.contains("leave")) return listByStatus("On leave", now);

        // ---------- Front desk numbers ----------
        if (q.contains("pending") || q.contains("approve") || q.contains("request")) {
            int n = 0;
            for (HotelData.Reservation r : HotelData.reservations) if (!r.approved && r.status.equals("Reserved")) n++;
            return n == 0 ? "No booking requests are waiting for approval."
                    : n + (n == 1 ? " booking request is" : " booking requests are") + " waiting for approval. Open Reservations and click Approve Request.";
        }
        if (q.contains("arrival") || q.contains("check-in") || q.contains("check in")) {
            return todayList(true);
        }
        if (q.contains("departure") || q.contains("check-out") || q.contains("check out")) {
            return todayList(false);
        }
        if (q.contains("occupancy") || q.contains("rooms") || q.contains("available")) {
            return "Rooms right now: " + HotelData.countRooms("Available") + " available, " + HotelData.countRooms("Reserved")
                    + " reserved, " + HotelData.countRooms("Occupied") + " occupied, " + HotelData.countRooms("Maintenance")
                    + " under maintenance (" + HotelData.rooms.size() + " in total).";
        }

        // ---------- Employee search (anything else) ----------
        String found = searchStaff(q, now);
        if (found != null) return found;
        return "I couldn't find that. " + help(role);
    }

    private static String help(Role role) {
        return "You can ask me:\n• find <name or job>, e.g. “find Carla” or “search housekeeping”\n"
                + "• who's on duty / off duty / on leave?\n"
                + (role == Role.ADMIN ? "• revenue for a month or year, e.g. “november revenue”, “revenue last month”, “revenue 2026”\n" : "")
                + "• pending requests, arrivals today, departures today, rooms";
    }

    // =================================================================
    // Staff
    // =================================================================

    private static String describe(StaffData.Staff s, LocalTime now) {
        return "• " + s.name() + " — " + s.job() + "\n   " + s.shift().label + " shift (" + s.shift().hours() + ") · " + s.status(now);
    }

    private static String listByStatus(String status, LocalTime now) {
        List<String> lines = new ArrayList<>();
        for (StaffData.Staff s : StaffData.TEAM) if (s.status(now).equals(status)) lines.add(describe(s, now));
        if (lines.isEmpty()) return "Nobody is " + status.toLowerCase() + " right now.";
        return lines.size() + (lines.size() == 1 ? " person is " : " people are ") + status.toLowerCase() + ":\n" + String.join("\n", lines);
    }

    private static String searchStaff(String q, LocalTime now) {
        List<String> words = new ArrayList<>();
        for (String w : q.replaceAll("[^a-z0-9 ]", " ").split("\\s+")) {
            if (!w.isBlank() && !STOP.contains(w) && w.length() > 1) words.add(w);
        }
        if (words.isEmpty()) return null;
        List<StaffData.Staff> matches = new ArrayList<>();
        for (StaffData.Staff s : StaffData.TEAM) {
            String hay = (s.name() + " " + s.job()).toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) {
                // "receptionists" should still find "Receptionist"
                String stem = w.endsWith("s") && w.length() > 3 ? w.substring(0, w.length() - 1) : w;
                if (!hay.contains(stem)) { all = false; break; }
            }
            if (all) matches.add(s);
        }
        if (matches.isEmpty()) return null;
        StringBuilder sb = new StringBuilder(matches.size() == 1 ? "I found 1 employee:\n" : "I found " + matches.size() + " employees:\n");
        for (int i = 0; i < Math.min(8, matches.size()); i++) {
            sb.append(describe(matches.get(i), now));
            if (i < Math.min(8, matches.size()) - 1) sb.append('\n');
        }
        if (matches.size() > 8) sb.append("\n…and ").append(matches.size() - 8).append(" more.");
        return sb.toString();
    }

    // =================================================================
    // Revenue
    // =================================================================

    /** [booking value, bookings] for one month. */
    static double[] month(YearMonth ym) {
        double value = 0;
        int count = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (r.status.equalsIgnoreCase("Cancelled")) continue;
            try {
                if (YearMonth.from(LocalDate.parse(r.checkIn)).equals(ym)) {
                    value += HotelData.getTotalBill(r.id);
                    count++;
                }
            } catch (Exception ignored) {
                // skip unreadable dates
            }
        }
        return new double[]{value, count};
    }

    private static String revenueAnswer(String q) {
        YearMonth thisMonth = YearMonth.now();
        Integer year = null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(20\\d\\d)\\b").matcher(q);
        if (m.find()) year = Integer.parseInt(m.group(1));

        Month month = null;
        for (Month candidate : Month.values()) {
            String full = candidate.getDisplayName(TextStyle.FULL, Locale.ENGLISH).toLowerCase();
            String shortName = candidate.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toLowerCase();
            if (q.matches(".*\\b(" + full + "|" + shortName + ")\\b.*")) { month = candidate; break; }
        }
        YearMonth target = null;
        if (q.contains("last month") || q.contains("previous month")) target = thisMonth.minusMonths(1);
        else if (q.contains("this month")) target = thisMonth;
        else if (month != null) {
            int y = year != null ? year : thisMonth.getYear();
            target = YearMonth.of(y, month);
            if (year == null && target.isAfter(thisMonth)) target = target.minusYears(1);   // "december" in March = last December
        }

        // Whole year
        if (target == null) {
            int y = year != null ? year : thisMonth.getYear();
            double[] sum = HotelData.yearSummary(y);
            if (sum[4] <= 0) return "There are no bookings in " + y + " yet.";
            int best = -1, worst = -1;
            double bestV = -1, worstV = Double.MAX_VALUE;
            int last = y == thisMonth.getYear() ? thisMonth.getMonthValue() : 12;
            for (int i = 1; i <= last; i++) {
                double v = month(YearMonth.of(y, i))[0];
                if (v > bestV) { bestV = v; best = i; }
                if (v > 0 && v < worstV) { worstV = v; worst = i; }
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Booking revenue for ").append(y).append(": ").append(Ui.money(sum[4]))
                    .append(" from ").append((int) sum[1]).append(" bookings (").append((long) sum[2]).append(" nights).");
            if (best > 0) sb.append("\nBest month: ").append(Month.of(best).getDisplayName(TextStyle.FULL, Locale.ENGLISH))
                    .append(" (").append(Ui.money(bestV)).append(").");
            if (worst > 0 && worst != best) sb.append("\nLowest month: ").append(Month.of(worst).getDisplayName(TextStyle.FULL, Locale.ENGLISH))
                    .append(" (").append(Ui.money(worstV)).append(").");
            double[] prev = HotelData.yearSummary(y - 1);
            if (prev[4] > 0) {
                double pct = (sum[4] - prev[4]) / prev[4] * 100;
                sb.append(String.format("%n%s %.0f%% vs %d.", pct >= 0 ? "▲ Up" : "▼ Down", Math.abs(pct), y - 1));
            }
            return sb.toString();
        }

        // One month
        if (target.isAfter(thisMonth)) return target.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + target.getYear() + " hasn't happened yet.";
        double[] now = month(target);
        double[] before = month(target.minusMonths(1));
        String name = target.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + target.getYear();
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(": ").append(Ui.money(now[0])).append(" from ").append((int) now[1])
                .append((int) now[1] == 1 ? " booking." : " bookings.");
        if (before[0] > 0) {
            double pct = (now[0] - before[0]) / before[0] * 100;
            sb.append(String.format("%n%s %.0f%% vs %s (%s).", pct >= 0 ? "▲" : "▼", Math.abs(pct),
                    target.minusMonths(1).getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH), Ui.money(before[0])));
        }
        // High / low versus the months of that year so far
        double sum = 0;
        int months = 0;
        int last = target.getYear() == thisMonth.getYear() ? thisMonth.getMonthValue() : 12;
        for (int i = 1; i <= last; i++) {
            double v = month(YearMonth.of(target.getYear(), i))[0];
            if (v > 0) { sum += v; months++; }
        }
        if (months > 1 && now[0] > 0) {
            double avg = sum / months;
            double vsAvg = (now[0] - avg) / avg * 100;
            String verdict = vsAvg >= 10 ? "a HIGH month" : vsAvg <= -10 ? "a LOW month" : "an average month";
            sb.append(String.format("%nThat's %s: %.0f%% %s the %d monthly average of %s.", verdict, Math.abs(vsAvg),
                    vsAvg >= 0 ? "above" : "below", target.getYear(), Ui.money(avg)));
        }
        if (target.equals(thisMonth)) sb.append("\n(This month isn't over yet.)");
        return sb.toString();
    }

    private static String todayList(boolean arrivals) {
        String today = LocalDate.now().toString();
        List<String> lines = new ArrayList<>();
        for (HotelData.Reservation r : HotelData.reservations) {
            boolean match = arrivals
                    ? r.status.equals("Reserved") && today.equals(r.checkIn)
                    : r.status.equals("Checked In") && today.equals(r.checkOut);
            if (match) lines.add("• #" + r.id + " " + r.guest + " — Room " + r.roomNumber);
        }
        String what = arrivals ? "arrivals" : "departures";
        if (lines.isEmpty()) return "No " + what + " today.";
        return lines.size() + " " + what + " today:\n" + String.join("\n", lines);
    }
}
