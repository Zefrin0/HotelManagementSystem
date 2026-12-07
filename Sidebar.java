import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class Sidebar extends VBox {
    private final Main main;
    public Sidebar(Main main) {
        this.main = main;
        setSpacing(9);
        setPadding(new Insets(28, 14, 18, 14));
        setPrefWidth(225);
        getStyleClass().add("sidebar");

        Label brand = new Label("HOTEL SYSTEM");
        brand.getStyleClass().add("brand");
        getChildren().add(brand);

        if (main.getRole() == Role.CUSTOMER) {
            addNav("Browse Rooms", "Rooms", "rooms");
            addNav("Book a Room", "Book", "book");
            addNav("Manage My Booking", "MyBooking", "my-booking");
        } else {
            addNav("Dashboard", "Dashboard", "dashboard");
            addNav("Room Availability", "Rooms", "rooms");
            if (main.getRole() == Role.RECEPTIONIST) {
                addNav("Reservations", "Reservations", "reservations");
                addNav("Check-in / Check-out", "Reception", "reception");
            } else if (main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER) {
                addNav("Reports", "Reports", "reports");
            }
        }

        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        getChildren().add(spacer);

        Button logout = new Button(main.getRole() == Role.CUSTOMER ? "Back to Welcome" : "Log Out");
        logout.setId("nav-logout");
        logout.getStyleClass().add("nav-button");
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setOnAction(e -> main.showLogin());
        getChildren().add(logout);
    }

    private void addNav(String title, String page, String id) {
        Button button = new Button(title);
        button.setId("nav-" + id);
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> {
            this.main.showPage(page);
        });
        getChildren().add(button);
    }
}
