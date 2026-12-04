import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Map;

public class Main extends Application {
    private Stage stage;
    private Role role;
    private BorderPane workspace;
    private TopBar topBar;
    private SidePanel sidePanel;
    private final Map<String, Parent> pages = new LinkedHashMap<>();

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        stage.setTitle("Hotel Management System");
        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        showLogin();
        stage.show();
    }

    public Role getRole() {
        return role;
    }

    public void showLogin() {
        role = null;
        pages.clear();
        Scene scene = new Scene(new LoginPanel(this), 1180, 760);
        Ui.applyStyles(scene);
        stage.setScene(scene);
        stage.centerOnScreen();
    }

    public void enterWorkspace(Role selectedRole) {
        role = selectedRole;
        pages.clear();

        if (role == Role.CUSTOMER) {
            pages.put("Rooms", new GuestHomePanel(this));
            pages.put("Book", new GuestBookingPanel());
            pages.put("MyBooking", new GuestManagePanel());
        } else {
            pages.put("Dashboard", new Dashboard(this));
            pages.put("Rooms", role == Role.ADMIN ? new RoomsPanel(this) : new GuestRoomsPanel(this));
            if (role == Role.RECEPTIONIST) {
                pages.put("Reservations", new ReservationsPanel(this));
                pages.put("Reception", new ReceptionPanel(this));
            } else {
                pages.put("Reports", new ReportsPanel(this));
            }
        }

        workspace = new BorderPane();
        topBar = new TopBar(this);
        sidePanel = new SidePanel(this);
        workspace.setTop(topBar);
        workspace.setLeft(sidePanel);
        Scene scene = new Scene(workspace, 1180, 760);
        Ui.applyStyles(scene);
        stage.setScene(scene);
        stage.centerOnScreen();

        if (role == Role.CUSTOMER) showPage("Rooms");
        else showPage("Dashboard");
    }

    public void showPage(String requestedPage) {
        if (role == null || pages.isEmpty()) return;

        String page = pages.containsKey(requestedPage) ? requestedPage : "Rooms";
        Parent content = pages.get(page);

        topBar.setActive(page);
        sidePanel.update(page);
        boolean home = content instanceof GuestHomePanel;
        sidePanel.setVisible(!home);
        sidePanel.setManaged(!home);

        if (content instanceof GuestHomePanel homePanel) {
            ScrollPane scroll = new ScrollPane(homePanel);
            scroll.setFitToWidth(true);
            scroll.setFitToHeight(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("workspace-scroll");
            workspace.setCenter(scroll);
        } else if (content instanceof VBox box) {
            VBox.setVgrow(box, javafx.scene.layout.Priority.ALWAYS);
            VBox shell = new VBox(box);
            shell.getStyleClass().add("page-shell");
            ScrollPane scroll = new ScrollPane(shell);
            scroll.setFitToWidth(true);
            scroll.setFitToHeight(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("workspace-scroll");
            workspace.setCenter(scroll);
        } else {
            workspace.setCenter(content);
        }

        refreshAll();
    }

    /** Open the booking page, pre-filled from a room card on the customer home page. */
    public void bookRoom(java.time.LocalDate in, java.time.LocalDate out, int roomNumber) {
        if (pages.get("Book") instanceof GuestBookingPanel panel) panel.prefill(in, out, roomNumber);
        showPage("Book");
    }

    public void refreshAll() {
        for (Parent page : pages.values()) {
            if (page instanceof Dashboard p) p.refreshData();
            else if (page instanceof RoomsPanel p) p.refreshTable();
            else if (page instanceof ReservationsPanel p) p.refreshTable();
            else if (page instanceof ReceptionPanel p) p.refreshTable();
            else if (page instanceof ReportsPanel p) p.refreshData();
            else if (page instanceof GuestRoomsPanel p) p.refreshData();
            else if (page instanceof GuestHomePanel p) p.refreshData();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
