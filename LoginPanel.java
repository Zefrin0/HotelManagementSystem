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
        forgot.setOnAction(e -> Ui.message(this,
                "Staff: ask the hotel administrator to reset your password.\n"
                        + "Customers: you can create a new account with \u201cCreate an account\u201d.\n\n"
                        + "This is a demo, so the demo logins are listed on the sign-in screen."));
        Region optionsSpace = new Region();
        HBox.setHgrow(optionsSpace, Priority.ALWAYS);
        HBox options = new HBox(remember, optionsSpace, forgot);
        options.setAlignment(Pos.CENTER_LEFT);

        Label error = new Label();
        error.setId("login-error");
        error.getStyleClass().add("login-error");
        error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        // The system works out who is signing in from their username; no role picker needed.
        Button signIn = Ui.button("Sign in", "staff-login", true, () -> {
            Role who = identify(username.getText(), password.getText());
            if (who != null) {
                if (remember.isSelected()) prefs().put(REMEMBER_KEY, username.getText().trim());
                else prefs().remove(REMEMBER_KEY);
                main.setSignedInUser(username.getText());
                main.enterWorkspace(who);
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
                {"Administrator", "admin", "admin123"}, {"Staff", "staff", "staff123"}};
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

        card.getChildren().addAll(welcomeBox, fields, options, error, signIn, signUp, credentials);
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
        Label p = new Label(pass);
        p.getStyleClass().add("demo-pass");
        HBox row = new HBox(10, tagBox, u, gap, p);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setId("demo-" + user);
        row.getStyleClass().add("demo-row");
        row.setMaxWidth(Double.MAX_VALUE);
        row.setOnMouseClicked(e -> {
            username.setText(user);
            password.setText(pass);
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

    private static Preferences prefs() {
        return Preferences.userRoot().node("hotel-management-system");
    }

    /** Returns the role for a matching username + password, or null. */
    static Role identify(String username, String password) {
        String user = username == null ? "" : username.trim().toLowerCase();
        String pass = password == null ? "" : password;
        if (StaffData.loginRemoved(user)) return null;   // the admin removed this account
        String created = CUSTOMER_ACCOUNTS.get(user);
        if (created != null) return created.equals(pass) ? Role.CUSTOMER : null;
        StaffData.Account account = StaffData.CREATED.get(user);
        if (account != null) return account.password.equals(pass) ? account.role : null;
        return switch (user) {
            case "customer" -> pass.equals("customer123") ? Role.CUSTOMER : null;
            case "receptionist" -> pass.equals("reception123") ? Role.RECEPTIONIST : null;
            case "admin" -> pass.equals("admin123") ? Role.ADMIN : null;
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
            usernameField.setText(u);
            passwordField.clear();
            Ui.message(this, "Account created. Welcome, " + name.getText().trim() + "!\nSign in with your new username and password.");
            return;
        }
    }

    private static boolean identifyName(String u) {
        return u.equals("customer") || u.equals("receptionist") || u.equals("admin") || u.equals("staff")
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
