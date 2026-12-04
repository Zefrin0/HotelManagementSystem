import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.net.URL;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Customer landing page: hero, floating search bar, and room cards. */
public class GuestHomePanel extends VBox {
    private static final String ANY = "Any room type";

    private final Main main;
    private final DatePicker arrival = new DatePicker();
    private final DatePicker departure = new DatePicker();
    private final ComboBox<String> type = new ComboBox<>();
    private final Label feedback = new Label();
    private final FlowPane cards = new FlowPane(22, 22);
    private boolean updating;

    public GuestHomePanel(Main main) {
        this.main = main;
        getStyleClass().add("home");

        // ---- Hero ----
        StackPane hero = new StackPane();
        hero.getStyleClass().add("home-hero");
        hero.setMinHeight(290);
        hero.setPrefHeight(290);
        hero.setMaxHeight(290);
        Region photo = new Region();
        photo.getStyleClass().add("home-photo");
        URL image = GuestHomePanel.class.getResource("/hero.jpg");
        if (image == null) image = GuestHomePanel.class.getResource("/lobby.jpg");
        if (image != null) {
            photo.setStyle("-fx-background-image: url('" + image.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center;"
                    + "-fx-background-repeat: no-repeat;");
        }
        Region shade = new Region();
        shade.getStyleClass().add("home-shade");
        Label title = new Label("A welcoming stay.\nA well-run hotel.");
        title.getStyleClass().add("home-title");
        Label sub = new Label("Find your room, explore room types, or manage an existing reservation\u2014no account required.");
        sub.getStyleClass().add("home-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(520);
        VBox heroText = new VBox(12, title, sub);
        heroText.setPadding(new Insets(40, 48, 70, 48));
        heroText.setAlignment(Pos.TOP_LEFT);
        StackPane.setAlignment(heroText, Pos.TOP_LEFT);
        hero.getChildren().addAll(photo, shade, heroText);

        // ---- Search bar ----
        type.setId("browse-type");
        type.setPrefWidth(180);
        type.valueProperty().addListener((obs, o, n) -> { if (!updating) refreshData(); });
        arrival.setPromptText("Add date");
        arrival.setId("browse-arrival");
        arrival.setPrefWidth(160);
        departure.setPromptText("Add date");
        departure.setId("browse-departure");
        departure.setPrefWidth(160);
        arrival.valueProperty().addListener((obs, o, n) -> refreshData());
        departure.valueProperty().addListener((obs, o, n) -> refreshData());
        Button search = Ui.button("Search rooms  \u2192", "browse-search", true, this::refreshData);

        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox searchBar = new HBox(field("Room type", type), divider(), field("Check-in", arrival),
                divider(), field("Check-out", departure), grow, search);
        searchBar.getStyleClass().add("search-bar");
        searchBar.setAlignment(Pos.CENTER_LEFT);
        VBox.setMargin(searchBar, new Insets(-42, 48, 0, 48));

        feedback.setId("browse-feedback");
        feedback.setWrapText(true);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.textProperty().isNotEmpty());
        VBox.setMargin(feedback, new Insets(12, 56, 0, 56));

        // ---- Section header ----
        Label sectionTitle = new Label("Featured stays & quick actions");
        sectionTitle.getStyleClass().add("home-section-title");
        Region headerGrow = new Region();
        HBox.setHgrow(headerGrow, Priority.ALWAYS);
        Button manage = new Button("Manage My Booking");
        manage.setId("home-manage");
        manage.setOnAction(e -> main.showPage("MyBooking"));
        HBox sectionHeader = new HBox(sectionTitle, headerGrow, manage);
        sectionHeader.setAlignment(Pos.CENTER_LEFT);
        VBox.setMargin(sectionHeader, new Insets(30, 48, 0, 48));

        cards.setId("home-cards");
        VBox.setMargin(cards, new Insets(18, 48, 44, 48));

        getChildren().addAll(hero, searchBar, feedback, sectionHeader, cards);
        refreshData();
    }

    private static VBox field(String label, javafx.scene.Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("search-label");
        VBox box = new VBox(2, caption, control);
        box.getStyleClass().add("search-field");
        return box;
    }

    private static Region divider() {
        Region line = new Region();
        line.getStyleClass().add("search-divider");
        line.setMinWidth(1);
        line.setPrefWidth(1);
        line.setMaxWidth(1);
        line.setPrefHeight(42);
        return line;
    }

    /** Keep the room-type list in step with the hotel's rooms. */
    private void syncTypes() {
        List<String> wanted = new ArrayList<>();
        wanted.add(ANY);
        for (HotelData.Room r : HotelData.rooms) {
            if (!wanted.contains(r.type)) wanted.add(r.type);
        }
        if (wanted.equals(type.getItems())) return;
        updating = true;
        String keep = type.getValue();
        type.getItems().setAll(wanted);
        type.setValue(keep != null && wanted.contains(keep) ? keep : ANY);
        updating = false;
    }

    /** All rooms, where an Available room booked for tonight shows as Reserved. */
    private static ArrayList<HotelData.Room> currentView() {
        ArrayList<HotelData.Room> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        ArrayList<HotelData.Room> freeTonight = HotelData.getAvailableRooms(today, today.plusDays(1));
        for (HotelData.Room r : HotelData.rooms) {
            String status = r.status;
            if (status.equals("Available")) {
                boolean free = false;
                for (HotelData.Room f : freeTonight) if (f.number == r.number) free = true;
                if (!free) status = "Reserved";
            }
            result.add(new HotelData.Room(r.number, r.type, r.rate, status));
        }
        return result;
    }

    public void refreshData() {
        syncTypes();
        LocalDate in = arrival.getValue();
        LocalDate out = departure.getValue();
        feedback.getStyleClass().setAll("subtitle");
        feedback.setText("");

        ArrayList<HotelData.Room> list;
        long nights = 0;
        if (in != null && out != null && !out.isAfter(in)) {
            feedback.getStyleClass().setAll("form-error");
            feedback.setText("Check-out must be after check-in.");
            list = currentView();
        } else if (in != null && out != null && in.isBefore(LocalDate.now())) {
            feedback.getStyleClass().setAll("form-error");
            feedback.setText("Check-in cannot be in the past.");
            list = currentView();
        } else if (in != null && out != null) {
            list = new ArrayList<>();
            for (HotelData.Room r : HotelData.getAvailableRooms(in, out)) {
                list.add(new HotelData.Room(r.number, r.type, r.rate, "Available"));
            }
            nights = ChronoUnit.DAYS.between(in, out);
        } else {
            list = currentView();
        }

        String wanted = type.getValue();
        if (wanted != null && !wanted.equals(ANY)) list.removeIf(r -> !r.type.equals(wanted));

        cards.getChildren().clear();
        for (HotelData.Room r : list) cards.getChildren().add(card(r, nights));
        if (list.isEmpty() && feedback.getText().isEmpty()) {
            feedback.setText(nights > 0
                    ? "No rooms are available for those dates. Try different dates."
                    : "No rooms match your search.");
        }
    }

    private static int tone(String roomType) {
        return Math.abs(roomType.toLowerCase().hashCode()) % 4;
    }

    private VBox card(HotelData.Room r, long nights) {
        Region pic = new Region();
        pic.getStyleClass().addAll("room-pic", "tone-" + tone(r.type));
        URL img = GuestHomePanel.class.getResource("/room-" + r.type.toLowerCase().replace(' ', '-') + ".jpg");
        if (img != null) {
            pic.setStyle("-fx-background-image: url('" + img.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center;"
                    + "-fx-background-repeat: no-repeat;");
        }
        Label price = new Label(Ui.money(r.rate) + " / night");
        price.getStyleClass().addAll("chip", "chip-price");
        HBox top = new HBox(price);
        top.setAlignment(Pos.CENTER_RIGHT);
        Label typeChip = new Label("#" + r.type);
        typeChip.getStyleClass().add("chip");
        Label statusChip = new Label(r.status);
        statusChip.getStyleClass().addAll("chip", r.status.equals("Available") ? "chip-green" : "chip-amber");
        HBox bottom = new HBox(6, typeChip, statusChip);
        bottom.setAlignment(Pos.CENTER_LEFT);
        BorderPane overlay = new BorderPane();
        overlay.setPadding(new Insets(10));
        overlay.setTop(top);
        overlay.setBottom(bottom);
        StackPane image = new StackPane(pic, overlay);
        image.setMinHeight(150);
        image.setPrefHeight(150);
        image.setMaxHeight(150);

        Label name = new Label("Room " + r.number);
        name.getStyleClass().add("room-name");
        Label detail = new Label(nights > 0
                ? nights + (nights == 1 ? " night" : " nights") + " \u00b7 " + Ui.money(r.rate * nights) + " total"
                : r.type + " room");
        detail.getStyleClass().add("subtitle");
        VBox text = new VBox(2, name, detail);
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        Button book = new Button("Book");
        book.getStyleClass().add("primary-button");
        book.setId("book-room-" + r.number);
        book.setDisable(!r.status.equals("Available"));
        book.setOnAction(e -> main.bookRoom(arrival.getValue(), departure.getValue(), r.number));
        HBox footer = new HBox(text, grow, book);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(0, 6, 4, 6));

        VBox card = new VBox(12, image, footer);
        card.getStyleClass().add("room-card");
        card.setPrefWidth(310);
        card.setMinWidth(290);
        return card;
    }
}
