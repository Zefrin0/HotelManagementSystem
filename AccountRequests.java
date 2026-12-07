import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Manager account actions, tracked for the admin:
 *  - Done straight away: create an account (staff, receptionist or customer), unblock an account, block a customer.
 *  - Request only: block a staff member, receptionist or manager (the admin approves or declines).
 * Every action is listed on the admin's Accounts page, written in the Activity record, and sent to the admin as a message.
 */
final class AccountRequests {
    private AccountRequests() { }

    static final class Request implements Serializable {
        private static final long serialVersionUID = 1L;
        final int id;
        final String type;        // "New account", "Block", "Unblock"
        final String username;
        final String name;
        final String kind;        // Staff / Receptionist / Customer (new account), or the account's type
        final String job;
        final String shift;       // Shift name for new staff accounts
        String password;          // new account only; cleared once decided
        final String reason;
        final String by;
        final String at;
        String status = "Pending";   // Pending / Approved / Declined, or Done (the manager did it directly)
        String decidedBy = "";

        Request(int id, String type, String username, String name, String kind, String job, String shift,
                String password, String reason, String by) {
            this.id = id;
            this.type = type;
            this.username = username;
            this.name = name;
            this.kind = kind;
            this.job = job;
            this.shift = shift;
            this.password = password;
            this.reason = reason;
            this.by = by;
            this.at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH));
        }
    }

    static final ArrayList<Request> ALL = new ArrayList<>();

    static int pending() {
        int n = 0;
        for (Request r : ALL) if (r.status.equals("Pending")) n++;
        return n;
    }

    private static int nextId() {
        int max = 0;
        for (Request r : ALL) max = Math.max(max, r.id);
        return max + 1;
    }

    private static String me(Main main) {
        StaffData.Staff s = StaffData.forAccount(main.getSignedInUser());
        return s != null ? s.name() : main.getRole() == Role.ADMIN ? "Administrator" : "Manager";
    }

    /** Every account that can sign in: {username, name, type}. */
    static List<String[]> accounts() {
        List<String[]> list = new ArrayList<>();
        String[][] demos = {{"admin", "Administrator"}, {"manager", "Manager"}, {"receptionist", "Receptionist"}, {"staff", "Staff"}};
        for (String[] d : demos) {
            if (StaffData.loginRemoved(d[0])) continue;
            String who = StaffData.ACCOUNTS.get(d[0]);
            if (who != null && StaffData.find(who) != null) list.add(new String[]{d[0], who, d[1]});
        }
        for (StaffData.Account a : StaffData.CREATED.values()) list.add(new String[]{a.username, a.name, Dashboard.roleName(a.role)});
        if (!StaffData.loginRemoved("customer")) list.add(new String[]{"customer", "Demo customer", "Customer"});
        for (String u : new java.util.TreeSet<>(LoginPanel.customerAccounts().keySet())) list.add(new String[]{u, u, "Customer"});
        return list;
    }

    // =================================================================
    // Manager: card in the Manager hub
    // =================================================================

    static VBox managerCard(Main main, Runnable refresh) {
        VBox list = new VBox(8);
        VBox card = new VBox(14);
        card.getStyleClass().addAll("apple-card", "mg-card");
        card.setId("manager-account-requests");
        Label title = new Label("Accounts");
        title.getStyleClass().add("step-title");
        Label sub = new Label("Create accounts, unblock accounts and block customers yourself. Blocking staff needs the admin's approval. "
                + "The admin can see everything you do here.");
        sub.getStyleClass().add("summary-muted");
        sub.setWrapText(true);
        Button newAcc = btn("+  Create account", "mg-btn-primary");
        Button unblock = btn("Unblock account", "mg-btn-done");
        Button blockCust = btn("Block a customer", "mg-btn-decline");
        Button block = btn("Request staff block", "mg-btn");
        newAcc.setId("manager-create-account");
        unblock.setId("manager-unblock");
        blockCust.setId("manager-block-customer");
        block.setId("manager-request-block");
        Runnable redraw = () -> { fillManagerList(list, main); refresh.run(); };
        newAcc.setOnAction(e -> { if (requestNewAccount(card, main)) redraw.run(); });
        unblock.setOnAction(e -> { if (unblockAccount(card, main)) redraw.run(); });
        blockCust.setOnAction(e -> { if (blockCustomer(card, main)) redraw.run(); });
        block.setOnAction(e -> { if (requestBlock(card, main)) redraw.run(); });
        FlowPane buttons = new FlowPane(8, 8, newAcc, unblock, blockCust, block);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox head = new HBox(12, new VBox(2, title, sub), g);
        head.setAlignment(Pos.CENTER_LEFT);
        card.getChildren().addAll(head, buttons, list);
        fillManagerList(list, main);
        return card;
    }

    /** Manager card: show every item (up to 5), or only the first one. */
    private static boolean showAllManager;

    private static void fillManagerList(VBox list, Main main) {
        list.getChildren().clear();
        String me = me(main);
        // Same as the admin card: waiting ones first, up to 5 in the list, older decided ones go to History.
        List<Request> recent = new ArrayList<>();
        List<Request> history = new ArrayList<>();
        for (Request r : ALL) if (r.by.equals(me) && r.status.equals("Pending")) recent.add(r);
        for (Request r : ALL) {
            if (!r.by.equals(me) || r.status.equals("Pending")) continue;
            if (recent.size() < 5) recent.add(r);
            else history.add(r);
        }
        int limit = showAllManager ? recent.size() : Math.min(1, recent.size());
        for (int i = 0; i < limit; i++) list.getChildren().add(row(recent.get(i), null, null));
        HBox bar = new HBox(8);
        bar.setAlignment(Pos.CENTER);
        if (recent.size() > 1) {
            Button all = btn(showAllManager ? "Show less" : "View all (" + recent.size() + ")", "record-history");
            all.setId("manager-accounts-view-all");
            all.setOnAction(e -> { showAllManager = !showAllManager; fillManagerList(list, main); });
            bar.getChildren().add(all);
        }
        if (!history.isEmpty()) {
            Button hist = btn("History (" + history.size() + ")", "record-history");
            hist.setId("manager-accounts-history");
            hist.setOnAction(e -> showHistory(list, history));
            bar.getChildren().add(hist);
        }
        if (!bar.getChildren().isEmpty()) list.getChildren().add(bar);
        if (recent.isEmpty()) list.getChildren().add(muted("No account changes yet."));
    }

    private static boolean requestNewAccount(Node owner, Main main) {
        TextField name = new TextField();
        name.setPromptText("e.g. Maria Santos");
        TextField user = new TextField();
        user.setPromptText("e.g. maria");
        PasswordField pass = new PasswordField();
        pass.setPromptText("At least 6 characters");
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("Staff", "Receptionist", "Customer");   // managers and admins: admin only
        type.setValue("Staff");
        TextField job = new TextField("Housekeeping");
        ComboBox<StaffData.Shift> shift = new ComboBox<>();
        shift.getItems().addAll(StaffData.Shift.values());
        shift.setValue(StaffData.Shift.MORNING);
        type.valueProperty().addListener((o, a, b) -> {
            job.setDisable("Customer".equals(b));
            shift.setDisable("Customer".equals(b));
            if ("Receptionist".equals(b)) job.setText("Receptionist");
            else if ("Staff".equals(b) && job.getText().equals("Receptionist")) job.setText("Housekeeping");
        });
        TextField reason = new TextField();
        reason.setPromptText("Why is it needed? (optional)");
        Label error = new Label();
        error.getStyleClass().add("fb-error");
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        String[] labels = {"Full name", "Username", "Password", "Type", "Job", "Shift", "Reason"};
        Control[] fields = {name, user, pass, type, job, shift, reason};
        for (int i = 0; i < labels.length; i++) {
            form.add(new Label(labels[i]), 0, i);
            fields[i].setMaxWidth(Double.MAX_VALUE);
            form.add(fields[i], 1, i);
            GridPane.setHgrow(fields[i], Priority.ALWAYS);
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create account");
        Ui.prepareDialog(dialog, owner);
        Label hint = new Label("The account works right away. The admin sees who created it. "
                + "Manager and administrator accounts can only be made by the admin.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        VBox content = new VBox(12, hint, form, error);
        content.setPrefWidth(420);
        dialog.getDialogPane().setContent(content);
        ButtonType send = new ButtonType("Create account", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), send);
        dialog.getDialogPane().lookupButton(send).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String u = user.getText().trim().toLowerCase(Locale.ROOT);
            String problem = null;
            boolean customer = "Customer".equals(type.getValue());
            if (!customer && name.getText().isBlank()) problem = "Please enter the full name.";
            else if (!u.matches("[a-z0-9._-]{3,20}")) problem = "Username: 3–20 letters, numbers, dots, dashes or underscores.";
            else if (LoginPanel.usernameTaken(u) || pendingFor(u, "New account")) problem = "That username is taken or already requested.";
            else if (pass.getText().length() < 6) problem = "Password: at least 6 characters.";
            else if (!customer && StaffData.find(name.getText().trim()) != null) problem = "Someone with that name is already on the team.";
            else if (!customer && job.getText().isBlank()) problem = "Please enter the job.";
            if (problem != null) { error.setText(problem); ev.consume(); }
        });
        if (dialog.showAndWait().filter(b -> b == send).isEmpty()) return false;
        String u = user.getText().trim().toLowerCase(Locale.ROOT);
        boolean customer = "Customer".equals(type.getValue());
        String full = customer && name.getText().isBlank() ? u : name.getText().trim().replaceAll("\\s+", " ");
        Request r = new Request(nextId(), "New account", u, full, type.getValue(), customer ? "" : job.getText().trim(),
                customer ? "" : shift.getValue().name(), pass.getText(), reason.getText().trim(), me(main));
        String problem = apply(r, r.by);   // creates it now (also writes the Activity record)
        if (problem != null) { Ui.message(owner, problem); return false; }
        done(r);
        Ui.message(owner, "Account created. " + full + " can sign in as \u201c" + u + "\u201d. The admin can see it on the Accounts page.");
        return true;
    }

    private static boolean requestBlock(Node owner, Main main) {
        String mine = main.getSignedInUser();
        ComboBox<String> who = new ComboBox<>();
        List<String[]> accs = new ArrayList<>();
        for (String[] a : accounts()) {
            if (a[0].equalsIgnoreCase(mine) || a[2].equals("Administrator") || a[2].equals("Customer")
                    || StaffData.isBlocked(a[0])) continue;   // not yourself, the admin, customers (direct) or already blocked
            accs.add(a);
            who.getItems().add(a[1] + "  (@" + a[0] + ", " + a[2] + ")");
        }
        if (accs.isEmpty()) { Ui.message(owner, "There are no staff accounts to block."); return false; }
        who.setValue(who.getItems().get(0));
        who.setMaxWidth(Double.MAX_VALUE);
        TextField reason = new TextField();
        reason.setPromptText("Reason (required)");
        Label error = new Label();
        error.getStyleClass().add("fb-error");
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Request staff block");
        Ui.prepareDialog(dialog, owner);
        Label hint = new Label("Blocking a team member needs the admin's approval. The admin gets your request and reason.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        VBox content = new VBox(10, hint, who, reason, error);
        content.setPrefWidth(440);
        dialog.getDialogPane().setContent(content);
        ButtonType send = new ButtonType("Send request", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), send);
        dialog.getDialogPane().lookupButton(send).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            if (reason.getText().isBlank()) { error.setText("Please give a reason for the admin."); ev.consume(); }
        });
        if (dialog.showAndWait().filter(b -> b == send).isEmpty()) return false;
        String[] a = accs.get(who.getItems().indexOf(who.getValue()));
        String type = "Block";
        if (pendingFor(a[0], type)) { Ui.message(owner, "There's already a pending " + type.toLowerCase() + " request for @" + a[0] + "."); return false; }
        Request r = new Request(nextId(), type, a[0], a[1], a[2], "", "", "", reason.getText().trim(), me(main));
        ALL.add(0, r);
        StaffData.logActivity(r.by, "Requested to " + type.toLowerCase(Locale.ROOT) + " @" + a[0] + " (" + a[1] + ")");
        notifyAdmin(r);
        DataStore.save();
        Ui.message(owner, "Request sent to the admin.");
        return true;
    }

    /** Customers only: the manager blocks or unblocks straight away. The admin sees it in the Activity record. */
    private static boolean blockCustomer(Node owner, Main main) {
        ComboBox<String> who = new ComboBox<>();
        List<String[]> custs = new ArrayList<>();
        for (String[] a : accounts()) {
            if (!a[2].equals("Customer") || StaffData.isBlocked(a[0])) continue;
            custs.add(a);
            who.getItems().add(a[1] + "  (@" + a[0] + ")");
        }
        if (custs.isEmpty()) { Ui.message(owner, "There are no customers to block."); return false; }
        who.setValue(who.getItems().get(0));
        who.setMaxWidth(Double.MAX_VALUE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Block a customer");
        Ui.prepareDialog(dialog, owner);
        Label hint = new Label("Blocked customers can't sign in, and see the customer service number instead. "
                + "Staff accounts need a request to the admin.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        VBox content = new VBox(10, hint, who);
        content.setPrefWidth(420);
        dialog.getDialogPane().setContent(content);
        ButtonType ok = new ButtonType("Block", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), ok);
        if (dialog.showAndWait().filter(b -> b == ok).isEmpty()) return false;
        String[] a = custs.get(who.getItems().indexOf(who.getValue()));
        Request r = new Request(nextId(), "Block", a[0], a[1], "Customer", "", "", "", "", me(main));
        StaffData.block(a[0], r.by);
        StaffData.logActivity(r.by, "Blocked the customer account @" + a[0] + " (" + a[1] + ")");
        done(r);
        Ui.message(owner, "Blocked " + a[1] + ". The admin can see it on the Accounts page.");
        return true;
    }

    /** Unblock any blocked account (not the admin's) straight away. */
    private static boolean unblockAccount(Node owner, Main main) {
        ComboBox<String> who = new ComboBox<>();
        List<String[]> blocked = new ArrayList<>();
        for (String[] a : accounts()) {
            if (!StaffData.isBlocked(a[0]) || a[2].equals("Administrator")) continue;
            blocked.add(a);
            who.getItems().add(a[1] + "  (@" + a[0] + ", " + a[2] + ")");
        }
        if (blocked.isEmpty()) { Ui.message(owner, "Nobody is blocked right now."); return false; }
        who.setValue(who.getItems().get(0));
        who.setMaxWidth(Double.MAX_VALUE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Unblock account");
        Ui.prepareDialog(dialog, owner);
        Label hint = new Label("They can sign in again right away. The admin can see it on the Accounts page.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        VBox content = new VBox(10, hint, who);
        content.setPrefWidth(420);
        dialog.getDialogPane().setContent(content);
        ButtonType ok = new ButtonType("Unblock", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), ok);
        if (dialog.showAndWait().filter(b -> b == ok).isEmpty()) return false;
        String[] a = blocked.get(who.getItems().indexOf(who.getValue()));
        Request r = new Request(nextId(), "Unblock", a[0], a[1], a[2], "", "", "", "", me(main));
        StaffData.unblock(a[0]);
        StaffData.logActivity(r.by, "Unblocked the account @" + a[0] + " (" + a[1] + ")");
        done(r);
        Ui.message(owner, "Unblocked " + a[1] + ". They can sign in again.");
        return true;
    }

    /** A change the manager made directly: kept in the list for the admin, and the admin gets a message. */
    private static void done(Request r) {
        r.status = "Done";
        r.decidedBy = r.by;
        r.password = "";
        ALL.add(0, r);
        String admin = StaffData.ACCOUNTS.get("admin");
        if (admin != null && !r.by.equals(admin)) {
            MessageStore.add(MessageStore.dm(r.by, admin), r.by, "FYI: I did an account change: " + describe(r) + ".",
                    LocalDateTime.now());
        }
        DataStore.save();
    }

    private static boolean pendingFor(String username, String type) {
        for (Request r : ALL) if (r.status.equals("Pending") && r.username.equals(username) && r.type.equals(type)) return true;
        return false;
    }

    private static void notifyAdmin(Request r) {
        String admin = StaffData.ACCOUNTS.get("admin");
        if (admin == null || r.by.equals(admin)) return;
        MessageStore.add(MessageStore.dm(r.by, admin), r.by, "I sent an account request: " + describe(r)
                + ". You can approve it on the Accounts page.", LocalDateTime.now());
    }

    static String describe(Request r) {
        return switch (r.type) {
            case "New account" -> "new " + r.kind.toLowerCase(Locale.ROOT) + " account @" + r.username + " (" + r.name + ")";
            case "Block" -> "block @" + r.username + " (" + r.name + ")";
            default -> "unblock @" + r.username + " (" + r.name + ")";
        };
    }

    // =================================================================
    // Admin: card on the Accounts page
    // =================================================================

    /** Admin card: show every item, or only the first one. */
    private static boolean showAllAdmin;

    static VBox adminCard(Main main, Runnable refresh) {
        VBox list = new VBox(8);
        VBox card = new VBox(12);
        card.getStyleClass().add("apple-card");
        card.setId("accounts-requests");
        Label title = new Label();
        title.getStyleClass().add("step-title");
        Label sub = new Label("Everything managers did with accounts (Done) and staff blocks waiting for you (Approve or Decline).");
        sub.getStyleClass().add("summary-muted");
        card.getChildren().addAll(new VBox(2, title, sub), list);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.getChildren().clear();
            int p = pending();
            title.setText(p == 0 ? "Manager account activity" : "Manager account activity (" + p + " waiting)");
            // Waiting ones first, then the newest. The list keeps up to 5 (waiting ones always stay);
            // older approved, declined and done ones move to History.
            List<Request> recent = new ArrayList<>();
            List<Request> history = new ArrayList<>();
            for (Request r : ALL) if (r.status.equals("Pending")) recent.add(r);
            for (Request r : ALL) {
                if (r.status.equals("Pending")) continue;
                if (recent.size() < 5) recent.add(r);
                else history.add(r);
            }
            int limit = showAllAdmin ? recent.size() : Math.min(1, recent.size());
            for (int i = 0; i < limit; i++) {
                Request r = recent.get(i);
                list.getChildren().add(row(r, () -> { decide(card, main, r, true); fill[0].run(); refresh.run(); },
                        () -> { decide(card, main, r, false); fill[0].run(); refresh.run(); }));
            }
            HBox bar = new HBox(8);
            bar.setAlignment(Pos.CENTER);
            if (recent.size() > 1) {
                Button all = btn(showAllAdmin ? "Show less" : "View all (" + recent.size() + ")", "record-history");
                all.setId("accounts-requests-view-all");
                all.setOnAction(e -> { showAllAdmin = !showAllAdmin; fill[0].run(); });
                bar.getChildren().add(all);
            }
            if (!history.isEmpty()) {
                Button hist = btn("History (" + history.size() + ")", "record-history");
                hist.setId("accounts-requests-history");
                hist.setOnAction(e -> showHistory(card, history));
                bar.getChildren().add(hist);
            }
            if (!bar.getChildren().isEmpty()) list.getChildren().add(bar);
            if (ALL.isEmpty()) list.getChildren().add(muted("Managers haven't changed any accounts yet."));
        };
        fill[0].run();
        return card;
    }

    /** Older manager account activity (beyond the 5 newest), read-only, with search. */
    private static void showHistory(Node owner, List<Request> history) {
        VBox rows = new VBox(8);
        TextField search = new TextField();
        search.setPromptText("Search name, username or manager");
        Runnable fill = () -> {
            rows.getChildren().clear();
            String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
            for (Request r : history) {
                String hay = (r.type + " " + r.name + " " + r.username + " " + r.kind + " " + r.by + " " + r.status + " " + r.reason)
                        .toLowerCase(Locale.ROOT);
                if (q.isEmpty() || hay.contains(q)) rows.getChildren().add(row(r, null, null));
            }
            if (rows.getChildren().isEmpty()) rows.getChildren().add(muted("Nothing matches."));
        };
        search.textProperty().addListener((o, a, b) -> fill.run());
        fill.run();
        ScrollPane scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(420);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-scroll");
        Label hint = new Label(history.size() + " older " + (history.size() == 1 ? "item" : "items")
                + ". Approved, declined and done items move here once there are more than 5. They can't be edited.");
        hint.getStyleClass().add("summary-muted");
        hint.setWrapText(true);
        VBox content = new VBox(10, hint, search, scroll);
        content.setPrefWidth(640);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Account history");
        Ui.prepareDialog(dialog, owner);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.showAndWait();
    }

    private static void decide(Node owner, Main main, Request r, boolean approve) {
        if (!r.status.equals("Pending")) return;
        String admin = me(main);
        if (approve) {
            String problem = apply(r, admin);
            if (problem != null) { Ui.message(owner, problem); return; }
        }
        r.status = approve ? "Approved" : "Declined";
        r.decidedBy = admin;
        r.password = "";   // not kept after the decision
        StaffData.logActivity(admin, (approve ? "Approved" : "Declined") + " the manager's request: " + describe(r));
        MessageStore.add(MessageStore.dm(admin, r.by), admin, "Your account request (" + describe(r) + ") was "
                + (approve ? "approved." : "declined."), LocalDateTime.now());
        DataStore.save();
        main.refreshMessageBadge();
    }

    /** Do what the request asks. Returns a problem to show, or null when it worked. */
    private static String apply(Request r, String admin) {
        switch (r.type) {
            case "New account" -> {
                if (LoginPanel.usernameTaken(r.username)) return "The username @" + r.username + " is taken now. Decline this request.";
                LoginPanel.passwordResets().remove(r.username);
                if (r.kind.equals("Customer")) {
                    LoginPanel.customerAccounts().put(r.username, r.password);
                } else {
                    if (StaffData.find(r.name) != null) return r.name + " is already on the team. Decline this request.";
                    Role role = r.kind.equals("Receptionist") ? Role.RECEPTIONIST : Role.EMPLOYEE;
                    StaffData.Shift shift;
                    try {
                        shift = StaffData.Shift.valueOf(r.shift);
                    } catch (Exception ex) {
                        shift = StaffData.Shift.MORNING;
                    }
                    StaffData.addAccount(new StaffData.Account(r.username, r.password, r.name, r.job, shift, role, admin));
                }
                StaffData.logActivity(admin, "Created the " + r.kind.toLowerCase(Locale.ROOT) + " account @" + r.username
                        + (admin.equals(r.by) ? " (" + r.name + ")" : " (requested by " + r.by + ")"));
            }
            case "Block" -> StaffData.block(r.username, admin);
            default -> StaffData.unblock(r.username);
        }
        return null;
    }

    // =================================================================
    // Pieces
    // =================================================================

    private static Node row(Request r, Runnable approve, Runnable decline) {
        Label type = new Label(r.type);
        type.getStyleClass().addAll("mg-tag", r.type.equals("New account") ? "mg-kind-off" : r.type.equals("Block") ? "mg-p-urgent" : "mg-tag-good");
        Label what = new Label(r.name + "  ·  @" + r.username + "  ·  " + r.kind
                + (r.type.equals("New account") && !r.job.isEmpty() ? " (" + r.job + ")" : ""));
        what.getStyleClass().add("mg-roster-name");
        HBox top = new HBox(8, type, what);
        top.setAlignment(Pos.CENTER_LEFT);
        Label meta = new Label((r.status.equals("Done") ? "Done directly by " : "Requested by ") + r.by + "  ·  " + r.at + (r.reason.isEmpty() ? "" : "  ·  “" + r.reason + "”"));
        meta.getStyleClass().add("summary-muted");
        meta.setWrapText(true);
        VBox text = new VBox(3, top, meta);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(12, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().addAll("mg-request", r.status.equals("Pending") ? "mg-request-waiting" : "mg-request-done");
        if (r.status.equals("Pending") && approve != null) {
            Button no = btn("Decline", "mg-btn-decline");
            no.setOnAction(e -> decline.run());
            Button yes = btn("Approve", "mg-btn-primary");
            yes.setOnAction(e -> approve.run());
            row.getChildren().addAll(no, yes);
        } else {
            Label status = new Label(r.status + (r.decidedBy.isEmpty() ? "" : " by " + r.decidedBy.split(" ")[0]));
            status.getStyleClass().addAll("mg-tag", r.status.equals("Approved") || r.status.equals("Done") ? "mg-tag-good"
                    : r.status.equals("Declined") ? "mg-tag-bad" : "mg-p-important");
            status.setMinWidth(Region.USE_PREF_SIZE);
            row.getChildren().add(status);
        }
        return row;
    }

    private static Button btn(String text, String style) {
        Button b = new Button(text);
        b.getStyleClass().add(style);
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    private static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("summary-muted");
        l.setPadding(new Insets(4, 0, 0, 0));
        return l;
    }
}
