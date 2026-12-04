import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.net.URL;

/**
 * Left photo panel with a short summary of the current page, plus Back / Exit links.
 * Uses resources/room.jpg (or lobby.jpg) when present, otherwise a gradient.
 */
public class SidePanel extends StackPane {
    private final Label title = new Label();
    private final Label text = new Label();
    private final Role role;

    public SidePanel(Main main) {
        this.role = main.getRole();
        getStyleClass().add("side-panel");

        Region photo = new Region();
        photo.getStyleClass().add("side-photo");
        URL image = SidePanel.class.getResource("/room.jpg");
        if (image == null) image = SidePanel.class.getResource("/lobby.jpg");
        if (image != null) {
            photo.setStyle("-fx-background-image: url('" + image.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center;"
                    + "-fx-background-repeat: no-repeat;");
        }
        Region overlay = new Region();
        overlay.getStyleClass().add("side-overlay");

        title.getStyleClass().add("side-title");
        title.setWrapText(true);
        text.getStyleClass().add("side-text");
        text.setWrapText(true);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button back = new Button(role == Role.CUSTOMER ? "Back to welcome" : "Log out");
        back.setId("nav-logout");
        back.getStyleClass().add("side-link");
        back.setOnAction(e -> main.showLogin());
        Button exit = new Button("Exit");
        exit.setId("nav-exit");
        exit.getStyleClass().add("side-link");
        exit.setOnAction(e -> Platform.exit());

        VBox content = new VBox(12, title, text, spacer, back, exit);
        content.getStyleClass().add("side-content");
        content.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(photo, overlay, content);
    }

    public void update(String page) {
        String[] copy = switch (page) {
            case "Book" -> new String[]{"Booking Summary",
                    "No account needed. Provide your name and contact email for your booking.\n\n"
                    + "Choose your dates first, then pick from the rooms available for those dates."};
            case "MyBooking" -> new String[]{"Your Booking",
                    "Use your booking reference and the email you booked with. No customer account needed."};
            case "Dashboard" -> new String[]{"Hotel Overview",
                    "A quick view of room availability and recorded payments."};
            case "Reservations" -> new String[]{"Reservations",
                    "Create, review, update, and cancel guest reservations."};
            case "Reception" -> new String[]{"Reception Desk",
                    "Handle arrivals, departures, payments, and damage charges."};
            case "Reports" -> new String[]{"Reports",
                    "Current room status and recorded financial activity."};
            default -> role == Role.CUSTOMER
                    ? new String[]{"Find your next stay",
                        "Explore room types and nightly rates. Choose dates to see only the rooms that are free."}
                    : new String[]{"Room Availability",
                        "See which rooms are free, reserved, or occupied."};
        };
        title.setText(copy[0]);
        text.setText(copy[1]);
    }
}
