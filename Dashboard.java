import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public class Dashboard extends VBox {
    private final Label totalRooms = metric("total-rooms");
    private final Label availableRooms = metric("available-rooms");
    private final Label occupiedRooms = metric("occupied-rooms");
    private final Label revenue = metric("revenue");

    public Dashboard(Main main) {
        Ui.page(this, "Dashboard");
        getChildren().add(Ui.header("Hotel Management Overview",
                "A quick view of room availability and recorded payments."));
        GridPane cards = new GridPane();
        cards.setHgap(16);
        cards.setVgap(16);
        cards.add(card("Total Rooms", totalRooms), 0, 0);
        cards.add(card("Available Rooms", availableRooms), 1, 0);
        cards.add(card("Occupied Rooms", occupiedRooms), 0, 1);
        cards.add(card("Recorded Revenue", revenue), 1, 1);
        getChildren().add(cards);
        refreshData();
    }

    private static Label metric(String id) {
        Label label = new Label("0");
        label.setId(id);
        label.getStyleClass().add("metric-value");
        return label;
    }

    private VBox card(String heading, Label value) {
        Label title = new Label(heading);
        title.getStyleClass().add("metric-heading");
        VBox card = new VBox(12, title, value);
        card.getStyleClass().add("metric-card");
        card.setMinWidth(240);
        return card;
    }

    public void refreshData() {
        totalRooms.setText(String.valueOf(HotelData.rooms.size()));
        availableRooms.setText(String.valueOf(HotelData.countRooms("Available")));
        occupiedRooms.setText(String.valueOf(HotelData.countRooms("Occupied")));
        revenue.setText(Ui.money(HotelData.getRevenue()));
    }
}
