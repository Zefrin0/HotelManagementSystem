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
                    + (role == Role.ADMIN || role == Role.MANAGER ? ", and give revenue for any month or year." : ", and show today's bookings.")
                    + " Try “who's on duty?” or " + (role == Role.ADMIN || role == Role.MANAGER ? "“november revenue”." : "“find housekeeping”.");
        }
        if (q.contains("help") || q.equals("?")) return help(role);

        // ---------- Feedback (customers anonymous except for the admin; staff always anonymous) ----------
        if (q.contains("feedback") || q.contains("review") || q.contains("complain") || q.contains("rating")) {
            return feedbackAnswer(role);
        }

        // ---------- Records: cancellations, payments, this month ----------
        if (q.contains("cancel")) return cancelledAnswer(YearMonth.now());
        if (q.contains("payment") || q.contains("paid") || q.contains("collected")) return paymentsAnswer(YearMonth.now());
        if (q.contains("this month") && !q.contains("revenue") || q.contains("summary") || q.contains("records")) {
            return monthAnswer(YearMonth.now());
        }

        // ---------- Customers waiting for a receptionist ----------
        if (q.contains("customer") || q.contains("guest chat") || q.contains("waiting")) {
            List<String> waiting = new ArrayList<>();
            for (String id : MessageStore.guestChats()) {
                if (MessageStore.agentOf(id) == null) waiting.add(MessageStore.title(id, ""));
            }
            int live = MessageStore.guestChats().size();
            if (live == 0) return "No customer chats right now.";
            return live + (live == 1 ? " customer chat" : " customer chats") + " open"
                    + (waiting.isEmpty() ? ", and everyone has an answer." : ". Waiting for a receptionist: " + String.join(", ", waiting) + ".")
                    + "\nOpen Messages \u203a Customers to reply.";
        }

        // ---------- Time off (days off) ----------
        if (q.contains("time off") || q.contains("day off") || q.contains("days off") || q.contains("absence") || q.contains("absent")) {
            List<String> pending = new ArrayList<>(), coming = new ArrayList<>();
            LocalDate today = LocalDate.now();
            for (StaffData.Absence a : StaffData.ABSENCES) {
                LocalDate d;
                try { d = LocalDate.parse(a.date); } catch (Exception ex) { continue; }
                if (d.isBefore(today)) continue;
                String line = "\u2022 " + a.staff + " \u2014 " + d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
                        + " (" + a.reason.toLowerCase() + (a.substitute.isBlank() ? "" : ", " + a.substitute.split(" ")[0] + " covers") + ")";
                if (a.status.equals("Pending")) pending.add(line);
                else if (a.status.equals("Approved")) coming.add(line);
            }
            if (pending.isEmpty() && coming.isEmpty()) return "No upcoming days off and no requests waiting.";
            StringBuilder sb = new StringBuilder();
            if (!pending.isEmpty()) sb.append("Waiting for a decision (").append(pending.size()).append("):\n").append(String.join("\n", pending));
            if (!coming.isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("Approved days off (").append(coming.size()).append("):\n").append(String.join("\n", coming.subList(0, Math.min(8, coming.size()))));
            }
            return sb.toString();
        }

        // ---------- Accounts (admin) ----------
        if (q.contains("account") || q.contains("login")) {
            if (role != Role.ADMIN) return "Only administrators can see accounts.";
            int admins = 0, receps = 0, staff = 0;
            for (String demo : new String[]{"admin", "manager", "receptionist", "staff"}) {
                if (StaffData.loginRemoved(demo)) continue;
                if (demo.equals("admin") || demo.equals("manager")) admins++; else if (demo.equals("receptionist")) receps++; else staff++;
            }
            int customers = LoginPanel.customerAccounts().size() + (StaffData.loginRemoved("customer") ? 0 : 1);
            for (StaffData.Account a : StaffData.CREATED.values()) {
                switch (a.role) {
                    case ADMIN, MANAGER -> admins++;
                    case RECEPTIONIST -> receps++;
                    case EMPLOYEE -> staff++;
                    case CUSTOMER -> customers++;
                }
            }
            return "Accounts that can sign in:\n\u2022 Administrators: " + admins + "\n\u2022 Receptionists: " + receps
                    + "\n\u2022 Staff: " + staff + "\n\u2022 Customers: " + customers
                    + "\nRemoved (kept, can be restored): " + StaffData.REMOVED.size() + ". Open the Accounts tab to manage them.";
        }

        // ---------- Group chats ----------
        if (q.contains("group")) {
            int custom = MessageStore.CUSTOM_GROUPS.size();
            List<String> names = new ArrayList<>();
            for (MessageStore.CustomGroup g : MessageStore.CUSTOM_GROUPS.values()) names.add(g.name + " (" + g.members.size() + ")");
            return "Department chats: " + String.join(", ", MessageStore.GROUPS.values()) + ".\n"
                    + (custom == 0 ? "No group chats made by the team yet." : "Group chats made by the team (" + custom + "): " + String.join(", ", names) + ".")
                    + (role == Role.ADMIN ? "\nDeleted groups kept as history: " + MessageStore.DELETED_GROUPS.size() + "." : "");
        }

        // ---------- Revenue ----------
        if (q.contains("revenue") || q.contains("sales") || q.contains("income") || q.contains("earn")) {
            if (role != Role.ADMIN && role != Role.MANAGER) return "Only administrators and managers can see revenue. Ask your manager, or sign in as admin.";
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

    private static String feedbackAnswer(Role role) {
        if (role == Role.EMPLOYEE) {
            return "{{head:Feedback}}\n{{begin:staff}}\n{{staff:STAFF}} {{bold:Your feedback is anonymous}}\n"
                    + "Send it from the \u201cFeedback\u201d tab. Your name, username and the time aren't saved, "
                    + "so nobody can see who wrote it, not even the manager or administrator.\n{{end}}";
        }
        boolean seesStaff = role == Role.MANAGER || role == Role.ADMIN;
        StringBuilder sb = new StringBuilder("{{head:Feedback overview}}\n");
        group(sb, "cust", "CUSTOMERS", FeedbackStore.customers(), role);
        if (seesStaff) group(sb, "staff", "STAFF & RECEPTIONISTS", FeedbackStore.staff(), role);
        sb.append("{{muted:").append(role == Role.RECEPTIONIST
                ? "Reply in Messages \u203a Feedback. Customers show without names."
                : role == Role.ADMIN ? "Reply in Messages \u203a Feedback. You see customer names; staff stay anonymous."
                : "Reply in Messages \u203a Feedback. Customers and staff both show as anonymous.").append("}}");
        return sb.toString();
    }

    /** One coloured box: teal for customers, purple for staff. Summary first, then the 2 latest. */
    private static void group(StringBuilder sb, String style, String title, List<FeedbackStore.Feedback> list, Role role) {
        sb.append("{{begin:").append(style).append("}}\n");
        sb.append("{{").append(style).append(":").append(title).append("}}\n");
        if (list.isEmpty()) {
            sb.append("{{muted:No feedback yet.}}\n{{end}}\n");
            return;
        }
        double sum = 0;
        int fresh = 0;
        for (FeedbackStore.Feedback f : list) {
            sum += f.rating;
            if (f.status.equals("New")) fresh++;
        }
        double avg = sum / list.size();
        sb.append("{{bold:").append(list.size()).append(list.size() == 1 ? " message" : " messages").append("}}  \u00b7  average {{s")
                .append((int) Math.round(avg)).append(":").append(String.format(Locale.ROOT, "%.1f \u2605", avg)).append("}}")
                .append(fresh > 0 ? "  {{new:" + fresh + " new}}" : "").append("\n");
        int shown = 0;
        for (FeedbackStore.Feedback f : list) {
            String who = f.fromStaff ? "Anonymous staff" : role == Role.ADMIN ? f.customerName : "Anonymous customer";
            String text = f.text.length() > 80 ? f.text.substring(0, 77) + "\u2026" : f.text;
            sb.append("\n").append(stars(f.rating)).append("  {{bold:").append(f.topic).append("}}  {{")
                    .append(f.status.toLowerCase(Locale.ROOT)).append(":").append(f.status).append("}}\n")
                    .append("{{who").append(style).append(":").append(who).append("}}\n")
                    .append("{{quote:\u201c").append(text).append("\u201d}}\n");
            if (++shown == 2) break;
        }
        sb.append("{{end}}\n");
    }

    /** "★★★☆☆" in the colour for that rating: 5 gold, 4 green, 3 blue, 2 orange, 1 red. */
    static String stars(int rating) {
        int r = Math.max(1, Math.min(5, rating));
        return "{{s" + r + ":" + "\u2605".repeat(r) + "}}{{s0:" + "\u2605".repeat(5 - r) + "}}";
    }



    private static String help(Role role) {
        return "You can ask me:\n• find <name or job>, e.g. “find Carla” or “search housekeeping”\n"
                + "• who's on duty / off duty / on leave?\n"
                + (role == Role.ADMIN || role == Role.MANAGER ? "• revenue for a month or year, e.g. “november revenue”, “revenue last month”, “revenue 2026”\n" : "")
                + "• this month, cancelled this month, payments this month\n"
                + "• time off, customers waiting, group chats, feedback" + (role == Role.ADMIN ? ", accounts" : "") + "\n"
                + "• pending requests, arrivals today, departures today, rooms";
    }

    // =================================================================
    // Records (same numbers as the Records page)
    // =================================================================

    private static String monthName(YearMonth m) {
        return m.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + m.getYear();
    }

    private static boolean inMonth(HotelData.Reservation r, YearMonth m) {
        try {
            return YearMonth.from(LocalDate.parse(r.checkIn)).equals(m);
        } catch (Exception ex) {
            return false;
        }
    }

    private static double worth(HotelData.Reservation r) {
        if (!r.status.equalsIgnoreCase("Cancelled")) return HotelData.getTotalBill(r.id);
        try {
            long n = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(r.checkIn), LocalDate.parse(r.checkOut));
            return Math.max(0, n) * r.ratePerNight;
        } catch (Exception ex) {
            return 0;
        }
    }

    private static String monthAnswer(YearMonth m) {
        int bookings = 0, cancelled = 0;
        double total = 0, paid = 0, cancelledAmount = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (!inMonth(r, m)) continue;
            if (r.status.equalsIgnoreCase("Cancelled")) {
                cancelled++;
                cancelledAmount += Math.max(0, worth(r) - r.payment);
            } else {
                bookings++;
                total += worth(r);
                paid += r.payment;
            }
        }
        return monthName(m) + ":\n\u2022 Bookings: " + bookings + "\n\u2022 Total amount: " + Ui.money(total)
                + "\n\u2022 Paid so far: " + Ui.money(paid) + "\n\u2022 Still to pay: " + Ui.money(Math.max(0, total - paid))
                + "\n\u2022 Cancelled: " + cancelled + " (" + Ui.money(cancelledAmount) + " not paid)";
    }

    private static String cancelledAnswer(YearMonth m) {
        List<String> lines = new ArrayList<>();
        double amount = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (!inMonth(r, m) || !r.status.equalsIgnoreCase("Cancelled")) continue;
            double part = Math.max(0, worth(r) - r.payment);
            amount += part;
            lines.add("\u2022 " + r.guest + " \u2014 #" + r.id + ", Room " + r.roomNumber + ": " + Ui.money(part)
                    + (r.payment > 0 ? " (had paid " + Ui.money(r.payment) + ")" : ""));
        }
        if (lines.isEmpty()) return "No cancellations in " + monthName(m) + ".";
        return lines.size() + (lines.size() == 1 ? " cancellation" : " cancellations") + " in " + monthName(m)
                + ", cancelled amount " + Ui.money(amount) + ":\n" + String.join("\n", lines.subList(0, Math.min(8, lines.size())))
                + (lines.size() > 8 ? "\n\u2026and " + (lines.size() - 8) + " more (see Records)." : "");
    }

    private static String paymentsAnswer(YearMonth m) {
        List<String> lines = new ArrayList<>();
        double total = 0;
        for (HotelData.Reservation r : HotelData.reservations) {
            if (!inMonth(r, m) || r.payment <= 0) continue;
            total += r.payment;
            lines.add("\u2022 " + r.guest + " \u2014 " + Ui.money(r.payment)
                    + (r.paymentMethod == null || r.paymentMethod.isBlank() ? "" : " by " + r.paymentMethod.toLowerCase()));
        }
        if (lines.isEmpty()) return "No payments recorded for " + monthName(m) + " yet.";
        return Ui.money(total) + " received in " + monthName(m) + " from " + lines.size() + (lines.size() == 1 ? " booking" : " bookings")
                + ":\n" + String.join("\n", lines.subList(0, Math.min(8, lines.size())))
                + (lines.size() > 8 ? "\n\u2026and " + (lines.size() - 8) + " more (see Records)." : "");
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
