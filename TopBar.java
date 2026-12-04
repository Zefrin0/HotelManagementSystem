import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.LinkedHashMap;
import java.util.Map;

/** Top navigation bar: brand, page tabs for the current role, and who is signed in. */
public class TopBar extends HBox {
    private final Main main;
    private final Map<String, Button> tabs = new LinkedHashMap<>();

    public TopBar(Main main) {
        this.main = main;
        getStyleClass().add("top-bar");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(4);

        Label brand = new Label("SENIOR DEVELOPERS\nHOTEL MANAGEMENT");
        brand.getStyleClass().add("top-brand");
        HBox.setMargin(brand, new Insets(0, 28, 0, 0));
        getChildren().add(brand);

        if (main.getRole() == Role.CUSTOMER) {
            addTab("Browse Rooms", "Rooms", "rooms");
            addTab("Book a Room", "Book", "book");
            addTab("Manage My Booking", "MyBooking", "my-booking");
        } else {
            addTab("Dashboard", "Dashboard", "dashboard");
            addTab("Room Availability", "Rooms", "rooms");
            if (main.getRole() == Role.RECEPTIONIST) {
                addTab("Reservations", "Reservations", "reservations");
                addTab("Check-in / Check-out", "Reception", "reception");
            } else if (main.getRole() == Role.ADMIN) {
                addTab("Reports", "Reports", "reports");
            }
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label who = new Label(main.getRole() == Role.CUSTOMER ? "Guest access" : main.getRole().label);
        who.getStyleClass().add("top-who");
        getChildren().addAll(spacer, who);
        if (main.getRole() == Role.CUSTOMER) {
            Button back = new Button("Back to welcome");
            back.setId("nav-back");
            back.getStyleClass().add("top-link");
            back.setOnAction(e -> main.showLogin());
            getChildren().add(back);
        }
    }

    private void addTab(String title, String page, String id) {
        Button button = new Button(title);
        button.setId("nav-" + id);
        button.getStyleClass().add("top-tab");
        button.setOnAction(e -> main.showPage(page));
        tabs.put(page, button);
        getChildren().add(button);
    }

    public void setActive(String page) {
        tabs.forEach((name, button) -> {
            button.getStyleClass().remove("active");
            if (name.equals(page)) button.getStyleClass().add("active");
        });
    }
}
