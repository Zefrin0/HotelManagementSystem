import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.net.URL;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Left panel.
 * Staff: a photo with a short summary of the current page, plus Log out / Exit links.
 * Customers: a slowly moving hotel lobby with live text about the booking in progress
 * ("You're booking Room 503 ...").
 */
public class SidePanel extends StackPane {
    private final Label eyebrow = new Label();
    private final Label title = new Label();
    private final Label text = new Label();
    private final Label detail = new Label();
    private final Label total = new Label();
    private final Label note = new Label();
    private final VBox story = new VBox(6);
    private final Role role;

    public SidePanel(Main main) {
        this.role = main.getRole();
        getStyleClass().add("side-panel");

        title.setWrapText(true);
        text.setWrapText(true);
        Button back = new Button(role == Role.CUSTOMER ? "Back to welcome" : "Log out");
        back.setId("nav-logout");
        back.getStyleClass().add("side-link");
        back.setOnAction(e -> main.showLogin());
        Button exit = new Button("Exit");
        exit.setId("nav-exit");
        exit.getStyleClass().add("side-link");
        exit.setOnAction(e -> Platform.exit());

        if (role == Role.CUSTOMER) {
            buildLobby(back, exit);
            return;
        }

        // ---------- Staff: photo panel (unchanged) ----------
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
        text.getStyleClass().add("side-text");
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox content = new VBox(12, title, text, spacer, back, exit);
        content.getStyleClass().add("side-content");
        content.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(photo, overlay, content);
    }

    /** Customer side: moving lobby photos with the booking story on top. */
    private void buildLobby(Button back, Button exit) {
        getStyleClass().add("side-lobby");
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/room-suite.jpg", "/room-deluxe.jpg");
        Region shade = new Region();
        shade.getStyleClass().add("side-lobby-shade");
        shade.setMouseTransparent(true);

        eyebrow.getStyleClass().add("lobby-eyebrow");
        title.getStyleClass().add("lobby-title");
        text.getStyleClass().add("lobby-text");
        detail.getStyleClass().add("lobby-detail");
        detail.setWrapText(true);
        total.getStyleClass().add("lobby-total");
        note.getStyleClass().add("lobby-note");
        note.setWrapText(true);
        note.setMinHeight(USE_PREF_SIZE);
        detail.managedProperty().bind(detail.textProperty().isNotEmpty());
        total.managedProperty().bind(total.textProperty().isNotEmpty());
        note.managedProperty().bind(note.textProperty().isNotEmpty());
        story.getChildren().addAll(eyebrow, title, text, detail, total, note);
        story.setId("side-story");
        story.getStyleClass().add("lobby-card");      // dark frosted card keeps the text readable on any photo
        story.setMinHeight(USE_PREF_SIZE);
        text.setWrapText(true);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox links = new VBox(2, back, exit);
        links.getStyleClass().add("lobby-links");
        VBox content = new VBox(16, story, spacer, links);
        content.setPadding(new Insets(22, 20, 18, 20));
        content.setAlignment(Pos.TOP_LEFT);
        getChildren().addAll(lobby, shade, content);
    }

    // =================================================================
    // Customer booking story
    // =================================================================

    /** Live preview while choosing: which room, where, dates, total. */
    public void showBooking(HotelData.Room room, LocalDate in, LocalDate out) {
        if (role != Role.CUSTOMER) return;
        long nights = (in != null && out != null && out.isAfter(in)) ? ChronoUnit.DAYS.between(in, out) : 0;
        if (room == null) {
            setStory("Book a room", "Your stay starts here",
                    nights > 0 ? Receipt.day(in.toString()) + "  →  " + Receipt.day(out.toString()) : "Pick your dates and a room.",
                    nights > 0 ? nights + (nights == 1 ? " night" : " nights") + " · now choose a room" : "",
                    "", "");
            return;
        }
        setStory("You're booking", "Room " + room.number,
                room.type + "  ·  " + room.location(),
                nights > 0 ? Receipt.day(in.toString()) + "  →  " + Receipt.day(out.toString())
                        + "\n" + nights + (nights == 1 ? " night" : " nights") + " × " + Ui.money(room.rate)
                        : Ui.money(room.rate) + " per night",
                nights > 0 ? Ui.money(room.rate * nights) : "",
                "Includes " + String.join(", ", room.perks().subList(4, room.perks().size())) + ".");
    }

    /** After a booking is confirmed. */
    public void showBooked(HotelData.Reservation r) {
        if (role != Role.CUSTOMER) return;
        HotelData.Room room = HotelData.findRoom(r.roomNumber);
        long nights = Receipt.nights(r);
        setStory("You're booked  ✓", "Room " + r.roomNumber + " is yours",
                room == null ? "" : room.type + "  ·  " + room.location(),
                Receipt.day(r.checkIn) + "  →  " + Receipt.day(r.checkOut) + "\n" + nights
                        + (nights == 1 ? " night" : " nights") + "  ·  Reservation #" + r.id,
                Ui.money(HotelData.getTotalBill(r.id)),
                "See you soon, " + r.guest.split(" ")[0] + "!");
    }

    /** A short helpful line under the story. */
    public void setNote(String message) {
        if (role != Role.CUSTOMER) return;
        note.setText(message == null ? "" : message);
    }

    private void setStory(String eyebrowText, String titleText, String body, String detailText, String totalText, String noteText) {
        boolean changed = !titleText.equals(title.getText()) || !eyebrowText.toUpperCase().equals(eyebrow.getText());
        eyebrow.setText(eyebrowText.toUpperCase());
        title.setText(titleText);
        text.setText(body);
        detail.setText(detailText);
        total.setText(totalText);
        note.setText(noteText);
        if (changed) {
            story.setOpacity(0);
            story.setTranslateY(18);
            FadeTransition fade = new FadeTransition(Duration.millis(380), story);
            fade.setToValue(1);
            TranslateTransition rise = new TranslateTransition(Duration.millis(480), story);
            rise.setToY(0);
            rise.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
            new ParallelTransition(fade, rise).play();
        } else {
            ScaleTransition pulse = new ScaleTransition(Duration.millis(220), total);
            pulse.setFromX(1.08);
            pulse.setFromY(1.08);
            pulse.setToX(1);
            pulse.setToY(1);
            pulse.play();
        }
    }

    // =================================================================
    // Page text
    // =================================================================

    public void update(String page) {
        if (role == Role.CUSTOMER) {
            switch (page) {
                case "Book" -> setStory("Book a room", "Your stay starts here", "Pick your dates and a room.", "", "", "");
                case "MyBooking" -> setStory("History", "Your stays",
                        "Every booking you've made, with its receipt.", "", "",
                        "Select a booking to change dates, add nights or cancel.");
                default -> setStory("Welcome", "Senior Developers Hotel", "", "", "", "");
            }
            return;
        }
        String[] copy = switch (page) {
            case "Dashboard" -> new String[]{"Hotel Overview",
                    "A quick view of room availability and recorded payments."};
            case "Reservations" -> new String[]{"Reservations",
                    "Create, review, update, and cancel guest reservations."};
            case "Reception" -> new String[]{"Reception Desk",
                    "Handle arrivals, departures, payments, and damage charges."};
            case "Reports" -> new String[]{"Reports",
                    "Current room status and recorded financial activity."};
            default -> new String[]{"Room Availability",
                    "See which rooms are free, reserved, or occupied."};
        };
        title.setText(copy[0]);
        text.setText(copy[1]);
    }
}
