import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin "Accounts" page: every login, sorted into Administrators, Receptionists, Staff and
 * Customers (plus Removed). A side list picks the group; the right side is a table with search.
 * The actions (new account, remove, restore, delete) are the same ones the Dashboard used.
 */
public class AccountsPanel extends VBox {

    /** One login shown in the table. */
    private record Row(String name, String username, String type, String detail, String added, boolean demo) { }

    private static final String[] GROUPS = {"All", "Administrators", "Managers", "Receptionists", "Staff", "Customers", "Blocked", "Removed"};

    private final Main main;
    private final VBox nav = new VBox(4);
    private final VBox table = new VBox(0);
    private final HBox stats = new HBox(12);
    private final TextField search = new TextField();
    private final Label tableTitle = new Label();
    private String group = "All";
    private Button newAccount;
    private final VBox activity = new VBox(6);
    private final VBox requestSlot = new VBox();   // requests from managers

    public AccountsPanel(Main main) {
        this.main = main;
        getStyleClass().addAll("apple-page", "accounts-page");
        setSpacing(18);

        // ---- Header
        Label title = new Label("Accounts");
        title.getStyleClass().add("page-title");
        Label sub = new Label("Every sign-in, kept apart by type: administrators, receptionists, staff and customers.");
        sub.getStyleClass().add("summary-muted");
        Button add = new Button("+  New account");
        add.getStyleClass().add("pill-primary-small");
        add.setId("accounts-new");
        add.setMinWidth(Region.USE_PREF_SIZE);
        add.setOnAction(e -> { Dashboard d = main.dashboard(); if (d != null) d.createAccount(); refreshData(); });
        newAccount = add;
        add.getStyleClass().setAll("button", "acc-stat", "acc-new");
        HBox header = new HBox(12, new VBox(4, title, sub));
        header.setAlignment(Pos.CENTER_LEFT);

        // ---- Counters strip
        stats.setId("accounts-stats");
        stats.setSpacing(8);

        // ---- Left: group list
        nav.getStyleClass().add("accounts-nav");
        nav.setPrefWidth(220);
        nav.setMinWidth(200);

        // ---- Right: search + table
        tableTitle.getStyleClass().add("step-title");
        search.setPromptText("Search name or username");
        search.setId("accounts-search");
        search.getStyleClass().add("accounts-search");
        search.setPrefWidth(260);
        search.textProperty().addListener((o, a, b) -> refreshTable());
        Button go = new Button("Search");
        go.getStyleClass().add("history-search-btn");
        go.setMinWidth(Region.USE_PREF_SIZE);
        go.setOnAction(e -> refreshTable());
        Region g2 = new Region();
        HBox.setHgrow(g2, Priority.ALWAYS);
        HBox tableHead = new HBox(10, tableTitle, g2, search, go);
        tableHead.setAlignment(Pos.CENTER_LEFT);
        table.setId("accounts-table");
        VBox right = new VBox(14, tableHead, table);
        right.getStyleClass().addAll("apple-card", "accounts-card");
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox body = new HBox(18, nav, right);
        body.setAlignment(Pos.TOP_LEFT);
        // Activity record, the same as on the Dashboard
        Label actTitle = new Label("Activity record");
        actTitle.getStyleClass().add("step-title");
        Label actSub = new Label("Accounts created, removed, restored or deleted, passwords set, status changes and days off. It can't be edited or deleted.");
        actSub.getStyleClass().add("summary-muted");
        actSub.setWrapText(true);
        activity.setId("accounts-activity");
        VBox actCard = new VBox(12, new VBox(2, actTitle, actSub), activity);
        actCard.getStyleClass().add("apple-card");
        getChildren().addAll(header, stats, requestSlot, body, actCard);
        refreshData();
    }

    // =================================================================
    // Data
    // =================================================================

    private static String typeOf(Role role) {
        return switch (role) {
            case ADMIN -> "Administrators";
            case MANAGER -> "Managers";
            case RECEPTIONIST -> "Receptionists";
            case EMPLOYEE -> "Staff";
            case CUSTOMER -> "Customers";
        };
    }

    private static String single(String type) {
        return switch (type) {
            case "Administrators" -> "Administrator";
            case "Managers" -> "Manager";
            case "Receptionists" -> "Receptionist";
            case "Customers" -> "Customer";
            default -> "Staff";
        };
    }

    /** Everyone who can sign in now. */
    private List<Row> activeRows() {
        List<Row> rows = new ArrayList<>();
        String[][] demos = {{"admin", "ADMIN"}, {"manager", "MANAGER"}, {"receptionist", "RECEPTIONIST"}, {"staff", "EMPLOYEE"}};
        for (String[] d : demos) {
            if (StaffData.loginRemoved(d[0])) continue;
            String who = StaffData.ACCOUNTS.get(d[0]);
            StaffData.Staff s = StaffData.find(who);
            if (s == null) continue;
            rows.add(new Row(who, d[0], typeOf(Role.valueOf(d[1])), s.job(), "Demo", true));
        }
        for (StaffData.Account a : StaffData.CREATED.values()) {
            rows.add(new Row(a.name, a.username, typeOf(a.role), a.role == Role.CUSTOMER ? "Customer" : a.job,
                    "Added " + a.createdAt, false));
        }
        if (!StaffData.loginRemoved("customer")) rows.add(new Row("Demo customer", "customer", "Customers", "Guest", "Demo", true));
        for (String u : new java.util.TreeSet<>(LoginPanel.customerAccounts().keySet())) {
            rows.add(new Row(u, u, "Customers", "Guest", "Signed up", false));
        }
        return rows;
    }

    public void refreshData() {
        requestSlot.getChildren().setAll(AccountRequests.adminCard(main, this::refreshData));
        List<Row> rows = activeRows();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String gName : GROUPS) counts.put(gName, 0);
        counts.put("All", rows.size());
        for (Row r : rows) counts.merge(r.type(), 1, Integer::sum);
        counts.put("Removed", StaffData.REMOVED.size());
        counts.put("Blocked", (int) rows.stream().filter(r -> StaffData.isBlocked(r.username())).count());

        // Counter strip
        stats.getChildren().clear();
        String[][] look = {{"Administrators", "acc-admin"}, {"Managers", "acc-manager"}, {"Receptionists", "acc-recep"}, {"Staff", "acc-staff"},
                {"Customers", "acc-cust"}, {"Blocked", "acc-blocked"}, {"Removed", "acc-removed"}};
        for (String[] l : look) {
            Label n = new Label(String.valueOf(counts.get(l[0])));
            n.getStyleClass().add("acc-stat-number");
            Label t = new Label(l[0]);
            t.getStyleClass().add("acc-stat-label");
            HBox box = new HBox(8, n, t);   // compact: number and label side by side
            box.setAlignment(Pos.CENTER_LEFT);
            box.getStyleClass().addAll("acc-stat", l[1]);
            box.setMaxWidth(Region.USE_PREF_SIZE);
            String target = l[0];
            box.setOnMouseClicked(e -> pick(target));
            stats.getChildren().add(box);
        }
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        stats.getChildren().addAll(push, newAccount);   // same size as the counters, far right

        // Side list
        nav.getChildren().clear();
        Label navTitle = new Label("ACCOUNT TYPES");
        navTitle.getStyleClass().add("acc-nav-title");
        nav.getChildren().add(navTitle);
        for (String gName : GROUPS) {
            Label name = new Label(gName);
            Label count = new Label(String.valueOf(counts.get(gName)));
            count.getStyleClass().add("acc-nav-count");
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            HBox item = new HBox(8, name, gap, count);
            item.setAlignment(Pos.CENTER_LEFT);
            item.getStyleClass().add("acc-nav-item");
            if (gName.equals(group)) item.getStyleClass().add("on");
            if (gName.equals("Blocked")) {
                Separator line = new Separator();
                line.setPadding(new Insets(6, 0, 6, 0));
                nav.getChildren().add(line);
            }
            item.setId("accounts-group-" + gName.toLowerCase());
            item.setOnMouseClicked(e -> pick(gName));
            nav.getChildren().add(item);
        }
        refreshTable();
        Dashboard d = main.dashboard();
        if (d != null) d.fillActivity(activity);
    }

    private void pick(String gName) {
        group = gName;
        refreshData();
    }

    private void refreshTable() {
        table.getChildren().clear();
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        tableTitle.setText(group.equals("All") ? "All accounts" : group);

        if (group.equals("Removed")) {
            table.getChildren().add(headRow("Name", "Logins", "Type", "Removed", ""));
            int n = 0;
            for (int i = StaffData.REMOVED.size() - 1; i >= 0; i--) {
                StaffData.Removed r = StaffData.REMOVED.get(i);
                String logins = r.usernames().isEmpty() ? "—" : "@" + String.join(", @", r.usernames());
                if (!q.isEmpty() && !(r.name + " " + logins).toLowerCase(Locale.ROOT).contains(q)) continue;
                Button view = small("View", "acc-btn");
                Button restore = small("Restore", "acc-btn");
                Button delete = small("Delete", "acc-btn-danger");
                Dashboard d = main.dashboard();
                view.setOnAction(e -> { if (d != null) d.showRemovedData(r); refreshData(); });
                restore.setOnAction(e -> { if (d != null) d.restoreRemoved(r); refreshData(); });
                delete.setOnAction(e -> { if (d != null) d.deleteForGood(r); refreshData(); });
                String type = r.kind.equals("Customer") ? "Customer" : r.staff != null ? r.staff.job() : "Staff";
                table.getChildren().add(dataRow(r.name, logins, type, r.removedAt + " by " + r.removedBy.split(" ")[0],
                        new HBox(6, view, restore, delete), true));
                n++;
            }
            if (n == 0) table.getChildren().add(empty(q.isEmpty() ? "Nobody has been removed." : "Nothing matches."));
            return;
        }

        table.getChildren().add(headRow("Name", "Username", "Type", "Added", ""));
        int n = 0;
        String signedIn = main.getSignedInUser();
        for (Row r : activeRows()) {
            boolean isBlocked = StaffData.isBlocked(r.username());
            if (group.equals("Blocked") ? !isBlocked : !group.equals("All") && !group.equals(r.type())) continue;
            if (!q.isEmpty() && !(r.name() + " " + r.username()).toLowerCase(Locale.ROOT).contains(q)) continue;
            HBox actions = new HBox(6);
            Button password = small("Set password", "acc-btn");
            password.setOnAction(e -> setPassword(r));
            actions.getChildren().add(password);
            if (r.username().equalsIgnoreCase(signedIn)) {
                Label you = new Label("You");
                you.getStyleClass().add("account-demo");
                actions.getChildren().add(you);
            } else {
                Button block = small(isBlocked ? "Unblock" : "Block", isBlocked ? "acc-btn-unblock" : "acc-btn-block");
                block.setId("accounts-block-" + r.username());
                block.setOnAction(e -> {
                    Dashboard d = main.dashboard();
                    if (d != null) d.toggleBlock(r.username(), r.name());
                    refreshData();
                });
                actions.getChildren().add(block);
                Button remove = small("Remove", "acc-btn-danger");
                remove.setId("accounts-remove-" + r.username());
                remove.setOnAction(e -> {
                    Dashboard d = main.dashboard();
                    if (d != null) d.removeAccount(r.username(), r.name(), single(r.type()), r.demo());
                    refreshData();
                });
                actions.getChildren().add(remove);
            }
            HBox row = dataRow(r.name(), "@" + r.username(), single(r.type()) + "  ·  " + r.detail(),
                    r.added(),   // blocked shows as a red tag by the name; it stays blocked until someone presses Unblock
                    actions, isBlocked);
            if (isBlocked) {
                Label tag = new Label("Blocked");
                tag.getStyleClass().add("acc-blocked-tag");
                tag.setMinWidth(Region.USE_PREF_SIZE);
                tag.setTooltip(new Tooltip("Blocked " + StaffData.BLOCKED.get(r.username().toLowerCase(Locale.ROOT))
                        + ". Stays blocked until someone presses Unblock."));
                HBox tagCell = new HBox(tag);   // in the "Added" column, so the name has room
                tagCell.setAlignment(Pos.CENTER_LEFT);
                size(tagCell, 1.2);
                row.getChildren().set(3, tagCell);
                row.getStyleClass().add("acc-row-blocked");
            }
            table.getChildren().add(row);
            n++;
        }
        if (n == 0) table.getChildren().add(empty(q.isEmpty() ? (group.equals("Blocked") ? "Nobody is blocked." : "No accounts of this type yet.") : "Nothing matches."));
    }

    /** The admin sets a new password for any account (it works at the next sign-in). */
    private void setPassword(Row r) {
        PasswordField first = new PasswordField();
        first.setPromptText("New password (at least 6 characters)");
        PasswordField again = new PasswordField();
        again.setPromptText("Type it again");
        Label error = new Label();
        error.setStyle("-fx-text-fill: #d70015;");
        VBox content = new VBox(10, new Label("New password for " + r.name() + " (@" + r.username() + ")"), first, again, error);
        content.setPrefWidth(380);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Set password");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().setContent(content);
        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), save);
        dialog.getDialogPane().lookupButton(save).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            if (first.getText().length() < 6) { error.setText("At least 6 characters, please."); ev.consume(); return; }
            if (!first.getText().equals(again.getText())) { error.setText("The two passwords don't match."); ev.consume(); }
        });
        if (dialog.showAndWait().filter(b -> b == save).isEmpty()) return;
        LoginPanel.passwordResets().put(r.username(), first.getText());
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        StaffData.logActivity(me != null ? me.name() : "Administrator", "Set a new password for @" + r.username());
        DataStore.save();
        refreshData();
        Ui.message(this, "Saved. " + r.name() + " signs in with the new password from now on.");
    }

    // =================================================================
    // Table pieces
    // =================================================================

    private static HBox headRow(String a, String b, String c, String d, String e) {
        Label last = cell(e, 1, true);
        fixActions(last);   // same fixed width as the buttons column, so the headings line up
        HBox row = new HBox(12, cell(a, 2.6, true), cell(b, 1.4, true), cell(c, 2.0, true), cell(d, 1.2, true), last);
        row.getStyleClass().add("acc-head");
        return row;
    }

    private static HBox dataRow(String name, String user, String type, String added, HBox actions, boolean removed) {
        String[] parts = name.split(" ");
        Label initials = new Label((parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase());
        initials.getStyleClass().addAll("acc-initials", removed ? "acc-initials-off" : "acc-initials-on");
        initials.setMinSize(30, 30);
        initials.setMaxSize(30, 30);
        initials.setAlignment(Pos.CENTER);
        Label n = new Label(name);
        n.getStyleClass().add("acc-name");
        n.setTooltip(new Tooltip(name));
        HBox nameCell = new HBox(10, initials, n);
        nameCell.setAlignment(Pos.CENTER_LEFT);
        size(nameCell, 2.6);
        actions.setAlignment(Pos.CENTER_RIGHT);
        fixActions(actions);
        // Type on two lines: the account type, and the job under it (so nothing is cut off).
        String[] typeParts = type.split("  \u00b7  ", 2);
        Label role = new Label(typeParts[0]);
        role.getStyleClass().add("acc-type-role");
        VBox typeCell = new VBox(1, role);
        if (typeParts.length > 1) {
            Label job = new Label(typeParts[1]);
            job.getStyleClass().add("acc-type-job");
            job.setWrapText(true);
            typeCell.getChildren().add(job);
        }
        typeCell.setAlignment(Pos.CENTER_LEFT);
        size(typeCell, 2.0);
        HBox row = new HBox(12, nameCell, cell(user, 1.4, false), typeCell, cell(added, 1.2, false), actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("acc-row");
        return row;
    }

    /** The buttons column has one fixed width in every row and in the heading. */
    private static final double ACTIONS_WIDTH = 290;

    private static void fixActions(Region r) {
        r.setMinWidth(ACTIONS_WIDTH);
        r.setPrefWidth(ACTIONS_WIDTH);
        r.setMaxWidth(ACTIONS_WIDTH);
        HBox.setHgrow(r, Priority.NEVER);
    }

    private static Label cell(String text, double weight, boolean head) {
        Label l = new Label(text);
        l.getStyleClass().add(head ? "acc-head-cell" : "acc-cell");
        size(l, weight);
        return l;
    }

    private static void size(Region r, double weight) {
        r.setPrefWidth(weight * 100);
        r.setMinWidth(weight * 60);
        r.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(r, Priority.ALWAYS);
    }

    private static Button small(String text, String style) {
        Button b = new Button(text);
        b.getStyleClass().add(style);
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    private static Node empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("summary-muted");
        l.setPadding(new Insets(16, 8, 8, 8));
        return l;
    }
}
