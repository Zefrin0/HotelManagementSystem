import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.util.Duration;


import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Login screen: animated photo background (LoginBackground) with a tagline panel on the left
 * and a single sign-in form on the right; the username decides whether it is a customer or staff.
 */
public class LoginPanel extends StackPane {
    public LoginPanel(Main main) {
        setId("login-screen");

        // Moving background: photo slideshow with slow zoom + floating lights (see LoginBackground).
        LoginBackground background = new LoginBackground();
        // The photo drifts gently against the mouse (parallax).
        addEventFilter(javafx.scene.input.MouseEvent.MOUSE_MOVED, e -> {
            if (getWidth() > 0 && getHeight() > 0) background.pointer(e.getX() / getWidth() * 2 - 1, e.getY() / getHeight() * 2 - 1);
        });
        setOnMouseExited(e -> background.pointer(0, 0));

        // ---- Left: tagline ----
        VBox welcome = new VBox(22);
        welcome.getStyleClass().add("login-welcome");
        welcome.setPrefWidth(430);
        welcome.setMinWidth(340);
        welcome.setMaxWidth(470);
        Region accent = new Region();
        accent.getStyleClass().add("brand-accent");
        accent.setMinSize(28, 3);
        accent.setMaxSize(28, 3);
        Label brandText = new Label("HOTEL MANAGEMENT SYSTEM");
        brandText.getStyleClass().add("eyebrow");
        HBox brand = new HBox(10, accent, brandText);
        brand.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("A welcoming stay.\nA well-run hotel.");
        title.getStyleClass().add("login-title");
        title.setWrapText(true);
        Label intro = new Label("Find your room, manage arrivals, or oversee the hotel. Sign in and we\u2019ll open the right workspace for you.");
        intro.getStyleClass().add("login-intro");
        intro.setWrapText(true);
        VBox highlights = new VBox(12,
                highlight("Book a room in a few steps"),
                highlight("Check guests in and out at the front desk"),
                highlight("See occupancy and revenue at a glance"));
        highlights.getStyleClass().add("login-highlights");
        Region space = new Region();
        VBox.setVgrow(space, Priority.ALWAYS);
        Label note = new Label("SENIOR DEVELOPERS  /  CSIT228\nInterface preview \u00b7 sample data");
        note.getStyleClass().add("login-note");
        note.setWrapText(true);
        welcome.getChildren().addAll(brand, title, intro, highlights, space, note);

        // ---- Divider ----
        Region divider = new Region();
        divider.getStyleClass().add("login-divider");
        divider.setMinWidth(4);
        divider.setPrefWidth(4);
        divider.setMaxWidth(4);
        HBox.setMargin(divider, new Insets(70, 0, 70, 0));

        // ---- Right: one sign-in form for customers and staff ----
        VBox access = new VBox();
        access.setMinHeight(USE_PREF_SIZE);
        access.getStyleClass().add("login-access");
        access.setAlignment(Pos.CENTER);

        VBox card = new VBox(12);
        card.getStyleClass().add("login-card");
        card.setMaxWidth(520);
        card.setMinHeight(USE_PREF_SIZE);

        Label welcomeTitle = new Label("Welcome");
        welcomeTitle.getStyleClass().add("login-heading");
        Label welcomeSub = new Label("Customers and staff sign in here. We\u2019ll take you to the right place.");
        welcomeSub.getStyleClass().add("login-sub");
        welcomeSub.setWrapText(true);
        VBox welcomeBox = new VBox(4, welcomeTitle, welcomeSub);

        // ---- Username / password ----
        TextField username = new TextField();
        username.setPromptText("customer, receptionist or admin");
        PasswordField password = new PasswordField();
        TextField passwordShown = new TextField();
        passwordShown.textProperty().bindBidirectional(password.textProperty());
        passwordShown.setVisible(false);
        passwordShown.setManaged(false);
        ToggleButton showPassword = new ToggleButton("Show");
        showPassword.setId("show-password");
        showPassword.getStyleClass().add("show-password");
        showPassword.setFocusTraversable(false);
        showPassword.selectedProperty().addListener((obs, o, on) -> {
            passwordShown.setVisible(on);
            passwordShown.setManaged(on);
            password.setVisible(!on);
            password.setManaged(!on);
            showPassword.setText(on ? "Hide" : "Show");
        });
        StackPane passwordBox = new StackPane(password, passwordShown, showPassword);
        StackPane.setAlignment(showPassword, Pos.CENTER_RIGHT);
        StackPane.setMargin(showPassword, new Insets(0, 8, 0, 0));
        password.setId("login-password");
        password.setPrefColumnCount(22);
        passwordShown.getStyleClass().add("password-shown");

        GridPane fields = Ui.form();
        fields.getStyleClass().add("login-form");
        Ui.field(fields, 0, "Username", username, "login-username");
        Label passwordLabel = new Label("Password");
        passwordLabel.setLabelFor(password);
        fields.addRow(1, passwordLabel, passwordBox);
        GridPane.setHgrow(passwordBox, Priority.ALWAYS);

        CheckBox remember = new CheckBox("Remember me");
        remember.setId("remember-me");
        remember.getStyleClass().add("login-check");
        // Small "pop" so ticking the box feels responsive.
        remember.selectedProperty().addListener((obs, o, on) -> {
            Node box = remember.lookup(".box");
            if (box == null) return;
            ScaleTransition pop = new ScaleTransition(Duration.millis(140), box);
            pop.setFromX(0.8);
            pop.setFromY(0.8);
            pop.setToX(1);
            pop.setToY(1);
            pop.setInterpolator(Interpolator.EASE_OUT);
            pop.play();
        });
        String saved = prefs().get(REMEMBER_KEY, "");
        if (!saved.isBlank()) {
            username.setText(saved);
            remember.setSelected(true);
        }
        Hyperlink forgot = new Hyperlink("Forgot password?");
        forgot.setId("forgot-password");
        forgot.getStyleClass().add("login-link");
        forgot.setOnAction(e -> resetPassword(username, password));
        Region optionsSpace = new Region();
        HBox.setHgrow(optionsSpace, Priority.ALWAYS);
        HBox options = new HBox(remember, optionsSpace, forgot);
        options.setAlignment(Pos.CENTER_LEFT);

        Label error = new Label();
        error.setId("login-error");
        error.getStyleClass().add("login-error");
        error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        // Shown instead of the error when the admin has blocked this account.
        VBox blocked = blockedNotice();
        username.textProperty().addListener((obs, o, n) -> { blocked.setVisible(false); blocked.setManaged(false); });

        // The system works out who is signing in from their username; no role picker needed.
        Button signIn = Ui.button("Sign in", "staff-login", true, () -> {
            Role who = identify(username.getText(), password.getText());
            if (who == null && StaffData.isBlocked(username.getText())
                    && credentialsRole(username.getText(), password.getText()) != null) {
                error.setText("");
                blocked.setVisible(true);
                blocked.setManaged(true);
                password.clear();
                return;
            }
            blocked.setVisible(false);
            blocked.setManaged(false);
            if (who != null) {
                if (remember.isSelected()) prefs().put(REMEMBER_KEY, username.getText().trim());
                else prefs().remove(REMEMBER_KEY);
                main.setSignedInUser(username.getText());
                if (Boolean.getBoolean("hotel.noPersist")) {   // tests: sign in straight away
                    main.enterWorkspace(who);
                } else {
                    // Show "Signing in…" first, so the click answers at once; then open the workspace.
                    Button self = (Button) lookup("#staff-login");
                    if (self != null) {
                        self.setText("Signing in\u2026");
                        self.setDisable(true);
                    }
                    PauseTransition beat = new PauseTransition(Duration.millis(60));
                    beat.setOnFinished(ev -> main.enterWorkspace(who));
                    beat.play();
                }
            } else {
                error.setText("Wrong username or password. Pick a demo account below or try again.");
                password.clear();
            }
        });
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.getStyleClass().add("login-primary");
        username.textProperty().addListener((obs, o, n) -> error.setText(""));

        // Demo accounts: click one to fill in the username and password.
        Label demoTitle = new Label("Demo accounts");
        demoTitle.getStyleClass().add("demo-title");
        Label demoHint = new Label("Click one to fill in the form");
        demoHint.getStyleClass().add("demo-hint");
        Region demoSpace = new Region();
        HBox.setHgrow(demoSpace, Priority.ALWAYS);
        HBox demoHeader = new HBox(8, demoTitle, demoSpace, demoHint);
        demoHeader.setAlignment(Pos.CENTER_LEFT);
        demoHeader.setPadding(new Insets(0, 8, 4, 8));
        VBox credentials = new VBox(2, demoHeader);
        String[][] demos = {{"Customer", "customer", "customer123"}, {"Receptionist", "receptionist", "reception123"},
                {"Administrator", "admin", "admin123"}, {"Manager", "manager", "manager123"}, {"Staff", "staff", "staff123"}};
        for (String[] d : demos) {
            if (!StaffData.loginRemoved(d[1])) credentials.getChildren().add(demoRow(d[0], d[1], d[2], username, password));
        }
        credentials.setId("demo-credentials");
        credentials.getStyleClass().add("demo-accounts");
        credentials.setMinHeight(USE_PREF_SIZE);

        Label newHere = new Label("New customer?");
        newHere.getStyleClass().add("login-sub");
        Hyperlink create = new Hyperlink("Create an account");
        create.setId("create-account");
        create.getStyleClass().add("login-link");
        create.setOnAction(e -> createAccount(username, password));
        HBox signUp = new HBox(2, newHere, create);
        signUp.setAlignment(Pos.CENTER);

        card.getChildren().addAll(welcomeBox, fields, options, error, blocked, signIn, signUp, credentials);
        access.getChildren().add(card);

        ScrollPane accessScroll = new ScrollPane(access);
        SmoothScroll.apply(accessScroll);
        accessScroll.setFitToWidth(true);
        accessScroll.setFitToHeight(true);
        accessScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        accessScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        accessScroll.getStyleClass().add("login-scroll");
        HBox.setHgrow(accessScroll, Priority.ALWAYS);

        HBox content = new HBox(welcome, divider, accessScroll);
        getChildren().addAll(background, content);

        // ---- Entrance animation: plays once, the first time the screen is shown ----
        List<Node> leftItems = List.of(brand, title, intro, highlights, note);
        List<Node> rightItems = List.copyOf(card.getChildren());
        for (Node n : leftItems) { n.setOpacity(0); n.setTranslateY(22); }
        for (Node n : rightItems) { n.setOpacity(0); n.setTranslateX(36); }
        divider.setScaleY(0);
        sceneProperty().addListener(new javafx.beans.value.ChangeListener<javafx.scene.Scene>() {
            @Override public void changed(javafx.beans.value.ObservableValue<? extends javafx.scene.Scene> obs,
                                          javafx.scene.Scene o, javafx.scene.Scene n) {
                if (n == null) return;
                sceneProperty().removeListener(this);
                playEntrance(leftItems, divider, rightItems);
            }
        });

        addHoverLift(signIn);
    }

    /** One clickable demo account row: role tag, username, password. */
    private static HBox demoRow(String role, String user, String pass, TextField username, PasswordField password) {
        Label tag = new Label(role.toUpperCase());
        tag.getStyleClass().add("demo-role");
        tag.setMinWidth(USE_PREF_SIZE);
        StackPane tagBox = new StackPane(tag);
        tagBox.setMinWidth(104);
        tagBox.setPrefWidth(104);
        StackPane.setAlignment(tag, Pos.CENTER_LEFT);
        Label u = new Label(user);
        u.getStyleClass().add("demo-user");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Label p = new Label(PASSWORD_RESETS.getOrDefault(user, pass));
        p.getStyleClass().add("demo-pass");
        HBox row = new HBox(10, tagBox, u, gap, p);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setId("demo-" + user);
        row.getStyleClass().add("demo-row");
        row.setMaxWidth(Double.MAX_VALUE);
        row.setOnMouseClicked(e -> {
            username.setText(user);
            password.setText(PASSWORD_RESETS.getOrDefault(user, pass));
            password.requestFocus();
        });
        return row;
    }

    private static HBox highlight(String text) {
        Region dot = new Region();
        dot.getStyleClass().add("highlight-dot");
        dot.setMinSize(8, 8);
        dot.setMaxSize(8, 8);
        Label label = new Label(text);
        label.getStyleClass().add("highlight-text");
        label.setWrapText(true);
        HBox row = new HBox(12, dot, label);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ---------- Accounts ----------

    private static final String REMEMBER_KEY = "rememberedUsername";

    /** Customer accounts created with "Create an account" (kept until the app closes, like HotelData). */
    private static final Map<String, String> CUSTOMER_ACCOUNTS = new HashMap<>();

    /** The created customer accounts (username -> password), so DataStore can save them. */
    static Map<String, String> customerAccounts() {
        return CUSTOMER_ACCOUNTS;
    }

    /** New passwords set with "Forgot password?" (username -> password). Saved by DataStore. */
    private static final Map<String, String> PASSWORD_RESETS = new HashMap<>();

    static Map<String, String> passwordResets() {
        return PASSWORD_RESETS;
    }

    /** The role of an existing (not removed) account, or null if there's no such account. */
    static Role roleOf(String user) {
        if (user == null || StaffData.loginRemoved(user)) return null;
        if (CUSTOMER_ACCOUNTS.containsKey(user)) return Role.CUSTOMER;
        StaffData.Account account = StaffData.CREATED.get(user);
        if (account != null) return account.role;
        return switch (user) {
            case "customer" -> Role.CUSTOMER;
            case "receptionist" -> Role.RECEPTIONIST;
            case "admin" -> Role.ADMIN;
            case "manager" -> Role.MANAGER;
            case "staff" -> Role.EMPLOYEE;
            default -> null;
        };
    }

    /** The account's current password (used to stop "new password = old password"). */
    private static String currentPassword(String user) {
        if (PASSWORD_RESETS.containsKey(user)) return PASSWORD_RESETS.get(user);
        if (CUSTOMER_ACCOUNTS.containsKey(user)) return CUSTOMER_ACCOUNTS.get(user);
        StaffData.Account account = StaffData.CREATED.get(user);
        if (account != null) return account.password;
        return switch (user) {
            case "customer" -> "customer123";
            case "receptionist" -> "reception123";
            case "admin" -> "admin123";
            case "manager" -> "manager123";
            case "staff" -> "staff123";
            default -> "";
        };
    }

    // =================================================================
    // Forgot password: 1) username  2) 6-digit code  3) new password
    // =================================================================

    private void resetPassword(TextField usernameField, PasswordField passwordField) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reset your password");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("reset-dialog");
        dialog.getDialogPane().getButtonTypes().add(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE));

        // Step dots
        Label[] dots = {new Label(), new Label(), new Label()};
        HBox dotRow = new HBox(6);
        for (Label d : dots) {
            d.getStyleClass().add("reset-dot");
            d.setMinSize(26, 6);
            d.setMaxSize(26, 6);
            dotRow.getChildren().add(d);
        }
        Label title = new Label();
        title.getStyleClass().add("reset-title");
        Label sub = new Label();
        sub.getStyleClass().add("reset-sub");
        sub.setWrapText(true);
        Label error = new Label();
        error.getStyleClass().add("reset-error");
        error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());
        StackPane body = new StackPane();
        body.setAlignment(Pos.TOP_LEFT);
        VBox content = new VBox(14, dotRow, new VBox(4, title, sub), body, error);
        content.setPrefWidth(420);
        content.setPadding(new Insets(6, 4, 0, 4));
        dialog.getDialogPane().setContent(content);

        String[] who = {null};
        String[] code = {null};
        long[] codeTime = {0};
        int[] tries = {0};

        // ---- Step 1: username
        TextField user = new TextField(usernameField.getText() == null ? "" : usernameField.getText().trim());
        user.setPromptText("Your username");
        user.setId("reset-username");
        user.getStyleClass().add("reset-field");
        Button next1 = resetButton("Send code", "reset-send");
        VBox step1 = new VBox(12, user, next1);

        // ---- Step 2: code
        Label inboxNote = new Label("Demo inbox: no email is sent in this demo, so your code is shown here.");
        inboxNote.getStyleClass().add("reset-inbox-note");
        inboxNote.setWrapText(true);
        inboxNote.setMinHeight(Region.USE_PREF_SIZE);
        Label codeShown = new Label();
        codeShown.setId("reset-code-shown");
        codeShown.getStyleClass().add("reset-inbox-code");
        codeShown.setMinWidth(Region.USE_PREF_SIZE);
        Label codeWhen = new Label("Works for 10 minutes");
        codeWhen.getStyleClass().add("reset-inbox-note");
        Region codeGap = new Region();
        HBox.setHgrow(codeGap, Priority.ALWAYS);
        HBox codeRow = new HBox(10, new Label("Your code:") {{ getStyleClass().add("reset-inbox-note"); }}, codeShown, codeGap, codeWhen);
        codeRow.setAlignment(Pos.CENTER_LEFT);
        VBox inbox = new VBox(6, inboxNote, codeRow);
        inbox.getStyleClass().add("reset-inbox");
        inbox.setMaxWidth(Double.MAX_VALUE);
        TextField codeField = new TextField();
        codeField.setPromptText("6-digit code");
        codeField.setId("reset-code");
        codeField.getStyleClass().addAll("reset-field", "reset-code-field");
        codeField.textProperty().addListener((o, a, b) -> {
            String digits = b.replaceAll("\\D", "");
            if (digits.length() > 6) digits = digits.substring(0, 6);
            if (!digits.equals(b)) codeField.setText(digits);
        });
        Button next2 = resetButton("Verify", "reset-verify");
        Hyperlink resend = new Hyperlink("Send a new code");
        resend.getStyleClass().add("reset-link");
        Hyperlink back2 = new Hyperlink("Use another username");
        back2.getStyleClass().add("reset-link");
        HBox links2 = new HBox(14, resend, back2);
        VBox step2 = new VBox(12, inbox, codeField, next2, links2);

        // ---- Step 3: new password
        PasswordField pass1 = new PasswordField();
        pass1.setPromptText("New password (at least 6 characters)");
        pass1.setId("reset-new");
        pass1.getStyleClass().add("reset-field");
        PasswordField pass2 = new PasswordField();
        pass2.setPromptText("Type it again");
        pass2.setId("reset-confirm");
        pass2.getStyleClass().add("reset-field");
        Label strength = new Label();
        strength.getStyleClass().add("reset-strength");
        pass1.textProperty().addListener((o, a, b) -> {
            int score = (b.length() >= 6 ? 1 : 0) + (b.length() >= 10 ? 1 : 0)
                    + (b.matches(".*\\d.*") && b.matches(".*[A-Za-z].*") ? 1 : 0) + (b.matches(".*[^A-Za-z0-9].*") ? 1 : 0);
            strength.setText(b.isEmpty() ? "" : new String[]{"Too short", "Okay", "Good", "Strong", "Very strong"}[score]);
        });
        Button next3 = resetButton("Save new password", "reset-save");
        VBox step3 = new VBox(12, pass1, pass2, strength, next3);

        Runnable newCode = () -> {
            code[0] = String.format("%06d", new java.util.Random().nextInt(1_000_000));
            codeTime[0] = System.currentTimeMillis();
            tries[0] = 0;
            codeShown.setText(code[0].substring(0, 3) + " " + code[0].substring(3));
            codeField.clear();
        };

        java.util.function.IntConsumer go = step -> {
            for (int i = 0; i < 3; i++) {
                dots[i].getStyleClass().remove("on");
                if (i <= step) dots[i].getStyleClass().add("on");
            }
            error.setText("");
            Node view = step == 0 ? step1 : step == 1 ? step2 : step3;
            body.getChildren().setAll(view);
            view.setOpacity(0);
            view.setTranslateX(24);
            FadeTransition f = new FadeTransition(Duration.millis(220), view);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(260), view);
            t.setToX(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
            new ParallelTransition(f, t).play();
            switch (step) {
                case 0 -> { title.setText("Forgot your password?"); sub.setText("Enter your username and we'll send you a code to reset it."); user.requestFocus(); }
                case 1 -> { title.setText("Check your code"); sub.setText("Enter the 6-digit code for @" + who[0] + "."); codeField.requestFocus(); }
                default -> { title.setText("Choose a new password"); sub.setText("For @" + who[0] + ". You'll use it the next time you sign in."); pass1.requestFocus(); }
            }
        };

        next1.setOnAction(e -> {
            String u = user.getText().trim().toLowerCase();
            if (u.isEmpty()) { error.setText("Please enter your username."); return; }
            if (roleOf(u) == null) { error.setText("We couldn't find an account with that username."); return; }
            if (StaffData.isBlocked(u)) {
                error.setText("This account is blocked. Please contact customer service at " + StaffData.SUPPORT_PHONE + ".");
                return;
            }
            who[0] = u;
            newCode.run();
            go.accept(1);
        });
        user.setOnAction(e -> next1.fire());
        resend.setOnAction(e -> { newCode.run(); error.setText(""); });
        back2.setOnAction(e -> go.accept(0));
        next2.setOnAction(e -> {
            if (System.currentTimeMillis() - codeTime[0] > 10 * 60 * 1000) {
                error.setText("That code has expired. Tap \u201cSend a new code\u201d.");
                return;
            }
            if (!codeField.getText().equals(code[0])) {
                tries[0]++;
                if (tries[0] >= 3) {
                    newCode.run();
                    error.setText("Too many wrong tries, so we made a new code. Use the new one.");
                } else {
                    error.setText("That code isn't right. " + (3 - tries[0]) + (3 - tries[0] == 1 ? " try" : " tries") + " left.");
                }
                return;
            }
            go.accept(2);
        });
        codeField.setOnAction(e -> next2.fire());
        next3.setOnAction(e -> {
            String a = pass1.getText(), b = pass2.getText();
            if (a.length() < 6) { error.setText("The password must be at least 6 characters."); return; }
            if (!a.equals(b)) { error.setText("The two passwords don't match."); return; }
            if (a.equals(currentPassword(who[0]))) { error.setText("Pick a password you haven't used for this account."); return; }
            PASSWORD_RESETS.put(who[0], a);
            StaffData.logActivity("@" + who[0], "Reset their password with \u201cForgot password?\u201d");
            DataStore.save();
            usernameField.setText(who[0]);
            passwordField.clear();
            dialog.setResult(ButtonType.OK);
            dialog.close();
            Ui.message(this, "Your password is changed. Sign in with your new password.");
            passwordField.requestFocus();
        });
        pass2.setOnAction(e -> next3.fire());

        go.accept(0);
        dialog.showAndWait();
    }

    private static Button resetButton(String text, String id) {
        Button b = new Button(text);
        b.setId(id);
        b.getStyleClass().add("reset-primary");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setDefaultButton(true);
        return b;
    }

    private static Preferences prefs() {
        return Preferences.userRoot().node("hotel-management-system");
    }

    /** The notice a blocked user sees: who to call to get the account back. */
    private static VBox blockedNotice() {
        Label icon = new Label("!");
        icon.getStyleClass().add("blocked-icon");
        icon.setMinSize(30, 30);
        icon.setMaxSize(30, 30);
        icon.setAlignment(Pos.CENTER);
        Label title = new Label("This account is blocked");
        title.getStyleClass().add("blocked-title");
        HBox head = new HBox(10, icon, title);
        head.setAlignment(Pos.CENTER_LEFT);
        Label text = new Label("You can't sign in right now. Please contact customer service to get your account unblocked.");
        text.getStyleClass().add("blocked-text");
        text.setWrapText(true);
        Label phone = new Label("\u260e  " + StaffData.SUPPORT_PHONE);
        phone.setId("blocked-phone");
        phone.getStyleClass().add("blocked-phone");
        VBox box = new VBox(8, head, text, phone);
        box.setId("login-blocked");
        box.getStyleClass().add("blocked-notice");
        box.setVisible(false);
        box.setManaged(false);
        return box;
    }

    /** Returns the role for a matching username + password, or null (also null for blocked accounts). */
    static Role identify(String username, String password) {
        if (StaffData.isBlocked(username)) return null;   // the admin blocked this account
        return credentialsRole(username, password);
    }

    /** The role for a matching username + password, ignoring blocks. */
    static Role credentialsRole(String username, String password) {
        String user = username == null ? "" : username.trim().toLowerCase();
        String pass = password == null ? "" : password;
        if (StaffData.loginRemoved(user)) return null;   // the admin removed this account
        String reset = PASSWORD_RESETS.get(user);
        if (reset != null) {
            Role role = roleOf(user);
            return role != null && reset.equals(pass) ? role : null;
        }
        String created = CUSTOMER_ACCOUNTS.get(user);
        if (created != null) return created.equals(pass) ? Role.CUSTOMER : null;
        StaffData.Account account = StaffData.CREATED.get(user);
        if (account != null) return account.password.equals(pass) ? account.role : null;
        return switch (user) {
            case "customer" -> pass.equals("customer123") ? Role.CUSTOMER : null;
            case "receptionist" -> pass.equals("reception123") ? Role.RECEPTIONIST : null;
            case "admin" -> pass.equals("admin123") ? Role.ADMIN : null;
            case "manager" -> pass.equals("manager123") ? Role.MANAGER : null;
            case "staff" -> pass.equals("staff123") ? Role.EMPLOYEE : null;
            default -> null;
        };
    }

    private void createAccount(TextField usernameField, PasswordField passwordField) {
        TextField name = new TextField();
        TextField email = new TextField();
        TextField user = new TextField();
        PasswordField pass = new PasswordField();
        PasswordField confirm = new PasswordField();
        GridPane form = Ui.form();
        Ui.field(form, 0, "Full name", name, "signup-name");
        Ui.field(form, 1, "Email", email, "signup-email");
        Ui.field(form, 2, "Username", user, "signup-username");
        Ui.field(form, 3, "Password", pass, "signup-password");
        Ui.field(form, 4, "Confirm password", confirm, "signup-confirm");
        while (Ui.showForm(this, "Create a customer account", form)) {
            String u = user.getText().trim().toLowerCase();
            String problem = null;
            if (name.getText().isBlank()) problem = "Please enter your full name.";
            else if (!email.getText().trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) problem = "Please enter a valid email address.";
            else if (!u.matches("[a-z0-9._-]{3,20}")) problem = "Username must be 3\u201320 letters, numbers, dots, dashes or underscores.";
            else if (CUSTOMER_ACCOUNTS.containsKey(u) || identifyName(u)) problem = "That username is already taken.";
            else if (pass.getText().length() < 6) problem = "Password must be at least 6 characters.";
            else if (!pass.getText().equals(confirm.getText())) problem = "The passwords do not match.";
            if (problem != null) {
                Ui.message(this, problem);
                continue;
            }
            CUSTOMER_ACCOUNTS.put(u, pass.getText());
            PASSWORD_RESETS.remove(u);   // a new account never takes an old reset password
            usernameField.setText(u);
            passwordField.clear();
            Ui.message(this, "Account created. Welcome, " + name.getText().trim() + "!\nSign in with your new username and password.");
            return;
        }
    }

    private static boolean identifyName(String u) {
        return u.equals("customer") || u.equals("receptionist") || u.equals("admin") || u.equals("staff") || u.equals("manager")
                || StaffData.CREATED.containsKey(u);
    }

    /** Is this username already used by any account? */
    static boolean usernameTaken(String u) {
        return CUSTOMER_ACCOUNTS.containsKey(u) || identifyName(u);
    }

    private static void playEntrance(List<Node> left, Region divider, List<Node> right) {
        ParallelTransition all = new ParallelTransition();
        double delay = 0.15;
        for (Node n : left) {
            all.getChildren().add(slideIn(n, delay, 0, 22));
            delay += 0.14;
        }
        ScaleTransition grow = new ScaleTransition(Duration.seconds(0.9), divider);
        grow.setFromY(0);
        grow.setToY(1);
        grow.setDelay(Duration.seconds(0.35));
        grow.setInterpolator(Interpolator.EASE_OUT);
        all.getChildren().add(grow);
        delay = 0.45;
        for (Node n : right) {
            all.getChildren().add(slideIn(n, delay, 36, 0));
            delay += 0.08;
        }
        all.play();
    }

    private static Animation slideIn(Node n, double delaySeconds, double fromX, double fromY) {
        Duration d = Duration.seconds(0.75);
        FadeTransition fade = new FadeTransition(d, n);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition move = new TranslateTransition(d, n);
        move.setFromX(fromX);
        move.setFromY(fromY);
        move.setToX(0);
        move.setToY(0);
        move.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        ParallelTransition both = new ParallelTransition(fade, move);
        both.setDelay(Duration.seconds(delaySeconds));
        return both;
    }

    /** Small grow-on-hover so buttons and the customer card feel responsive. */
    private static void addHoverLift(Node n) {
        ScaleTransition lift = new ScaleTransition(Duration.millis(160), n);
        n.setOnMouseEntered(e -> { lift.stop(); lift.setToX(1.02); lift.setToY(1.02); lift.playFromStart(); });
        n.setOnMouseExited(e -> { lift.stop(); lift.setToX(1); lift.setToY(1); lift.playFromStart(); });
    }
}
