import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class ReportsPanel extends VBox {
    private final Label total = reportRow("total-report");
    private final Label available = reportRow("available-report");
    private final Label reserved = reportRow("reserved-report");
    private final Label occupied = reportRow("occupied-report");
    private final Label revenue = reportRow("revenue");

    public ReportsPanel(Main main) {
        Ui.page(this, "Occupancy and Revenue Reports");
        VBox report = new VBox(total, available, reserved, occupied, revenue);
        report.getStyleClass().add("report");
        getChildren().addAll(new Label("Current room status and recorded financial activity."), report);
        refreshData();
    }

    private static Label reportRow(String id) {
        Label label = new Label();
        label.setId(id);
        label.getStyleClass().add("report-row");
        return label;
    }

    public void refreshData() {
        total.setText("Total Rooms: " + HotelData.rooms.size());
        available.setText("Available Rooms: " + HotelData.countRooms("Available"));
        reserved.setText("Reserved Rooms: " + HotelData.countRooms("Reserved"));
        occupied.setText("Occupied Rooms: " + HotelData.countRooms("Occupied"));
        revenue.setText("Recorded Revenue: " + Ui.money(HotelData.getRevenue()));
        revenue.getStyleClass().add("report-revenue");
    }
}
