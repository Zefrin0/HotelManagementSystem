import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.net.URL;

/**
 * Login screen: full-bleed hotel photo (resources/lobby.jpg) with a tagline panel on the left
 * and glass-style staff / customer access on the right.
 */
public class LoginPanel extends StackPane {
    public LoginPanel(Main main) {
        setId("login-screen");

        // Background photo (optional) + dark overlay so text stays readable.
        Region photo = new Region();
        photo.getStyleClass().add("login-photo");
        URL lobby = LoginPanel.class.getResource("/lobby.jpg");
        if (lobby != null) {
            photo.setStyle("-fx-background-image: url('" + lobby.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center;"
                    + "-fx-background-repeat: no-repeat;");
        }
        Region overlay = new Region();
        overlay.getStyleClass().add("login-overlay");

        // ---- Left: tagline ----
        VBox welcome = new VBox(22);
        welcome.getStyleClass().add("login-welcome");
        welcome.setPrefWidth(430);
        welcome.setMinWidth(340);
        welcome.setMaxWidth(470);
        Label brand = new Label("HOTEL MANAGEMENT SYSTEM");
        brand.getStyleClass().add("eyebrow");
        Label title = new Label("A welcoming stay.\nA well-run hotel.");
        title.getStyleClass().add("login-title");
        title.setWrapText(true);
        Label intro = new Label("Find your room, manage arrivals, or oversee the hotel. Start with the access that fits your visit.");
        intro.getStyleClass().add("login-intro");
        intro.setWrapText(true);
        Region space = new Region();
        VBox.setVgrow(space, Priority.ALWAYS);
        Label note = new Label("SENIOR DEVELOPERS  /  CSIT228\nInterface preview · sample data");
        note.getStyleClass().add("login-note");
        note.setWrapText(true);
        welcome.getChildren().addAll(brand, title, intro, space, note);

        // ---- Divider ----
        Region divider = new Region();
        divider.getStyleClass().add("login-divider");
        divider.setMinWidth(4);
        divider.setPrefWidth(4);
        divider.setMaxWidth(4);
        HBox.setMargin(divider, new Insets(70, 0, 70, 0));

        // ---- Right: access ----
        VBox access = new VBox(14);
        access.setMinHeight(USE_PREF_SIZE);
        access.getStyleClass().add("login-access");
        access.setAlignment(Pos.CENTER_LEFT);

        Label welcomeTitle = new Label("Welcome");
        welcomeTitle.getStyleClass().add("login-heading");
        Label welcomeSub = new Label("Choose guest access or sign in to your staff workspace.");
        welcomeSub.getStyleClass().add("login-sub");
        welcomeSub.setWrapText(true);
        VBox welcomeBox = new VBox(4, welcomeTitle, welcomeSub);

        Label staffTitle = new Label("Staff sign in");
        staffTitle.getStyleClass().add("login-subheading");

        ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll("Receptionist", "Hotel Administrator");
        role.getSelectionModel().selectLast();
        role.setId("login-role");
        role.setMaxWidth(Double.MAX_VALUE);
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        Label credentials = new Label();
        credentials.setWrapText(true);
        credentials.setMinHeight(USE_PREF_SIZE);
        credentials.setMaxWidth(Double.MAX_VALUE);
        credentials.setId("demo-credentials");
        credentials.getStyleClass().add("credential-note");
        Runnable update = () -> {
            credentials.setText("Demo logins\nReceptionist: receptionist / reception123\nHotel Administrator: admin / admin123");
            username.clear();
            password.clear();
        };
        role.setOnAction(e -> update.run());
        update.run();

        GridPane fields = Ui.form();
        fields.getStyleClass().add("login-form");
        Label roleLabel = new Label("Staff role");
        roleLabel.setLabelFor(role);
        fields.addRow(0, roleLabel, role);
        GridPane.setHgrow(role, Priority.ALWAYS);
        Ui.field(fields, 1, "Username", username, "login-username");
        Ui.field(fields, 2, "Password", password, "login-password");

        Label error = new Label();
        error.setId("login-error");
        error.getStyleClass().add("login-error");
        error.setWrapText(true);

        Button signIn = Ui.button("Sign in as Staff", "staff-login", true, () -> {
            boolean admin = role.getSelectionModel().getSelectedIndex() == 1;
            if (username.getText().trim().equals(admin ? "admin" : "receptionist")
                    && password.getText().equals(admin ? "admin123" : "reception123")) {
                main.enterWorkspace(admin ? Role.ADMIN : Role.RECEPTIONIST);
            } else {
                error.setText("Use the demo username and password shown above.");
            }
        });
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.getStyleClass().add("login-primary");

        // Customer card
        Label guestTitle = new Label("Are you a Customer?");
        guestTitle.getStyleClass().add("login-card-title");
        Label guestSub = new Label("Customer access · no account or password required");
        guestSub.getStyleClass().add("login-sub");
        guestSub.setWrapText(true);
        Label guestHint = new Label("Have your email address and an ID ready when booking.");
        guestHint.getStyleClass().add("login-sub");
        guestHint.setWrapText(true);
        Button guestButton = Ui.button("Continue as Customer  →", "guest-access", true,
                () -> main.enterWorkspace(Role.CUSTOMER));
        guestButton.setMaxWidth(Double.MAX_VALUE);
        guestButton.getStyleClass().add("login-primary");
        VBox guest = new VBox(10, guestTitle, guestSub, guestHint, guestButton);
        guest.getStyleClass().add("access-section");

        access.getChildren().addAll(welcomeBox, staffTitle, fields, credentials, error, signIn, guest);

        ScrollPane accessScroll = new ScrollPane(access);
        accessScroll.setFitToWidth(true);
        accessScroll.setFitToHeight(true);
        accessScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        accessScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        accessScroll.getStyleClass().add("login-scroll");
        HBox.setHgrow(accessScroll, Priority.ALWAYS);

        HBox content = new HBox(welcome, divider, accessScroll);
        getChildren().addAll(photo, overlay, content);
    }
}
