import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.prefs.Preferences;

public class Main extends Application {
    private Stage stage;
    private Role role;
    private String signedInUser = "";
    private BorderPane workspace;
    private TopBar topBar;
    private SidePanel sidePanel;
    private final Map<String, Parent> pages = new LinkedHashMap<>();
    private StackPane root;
    private ChatWidget chat;
    private RoomDetailsDrawer drawer;
    private boolean darkTheme = Preferences.userRoot().node("hotel-management-system").getBoolean("darkTheme", true);

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        DataStore.load();   // bring back bookings, rooms and accounts from last time
        HotelData.ensureSampleHistory();   // past stays so the admin's yearly reports have data
        stage.setTitle("Hotel Management System");
        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        showLogin();
        stage.show();
    }

    /** Username of the signed-in customer (bookings are saved to this account). */
    public String getSignedInUser() {
        return signedInUser;
    }

    public void setSignedInUser(String username) {
        signedInUser = username == null ? "" : username.trim().toLowerCase();
    }

    /** Show the number of unread staff messages on the Messages tab. */
    public void refreshMessageBadge() {
        if (topBar == null || role == null || role == Role.CUSTOMER) return;
        StaffData.Staff me = StaffData.forAccount(signedInUser);
        if (me == null) return;
        topBar.setTabCount("Messages", MessageStore.unreadTotal(me.name()));
    }

    /** A short helpful line on the lobby panel (customer pages). */
    public void sideNote(String message) {
        if (sidePanel != null) sidePanel.setNote(message);
    }

    /** Live "You're booking Room ..." text on the lobby panel. */
    public void previewBooking(HotelData.Room room, java.time.LocalDate in, java.time.LocalDate out) {
        if (sidePanel != null) sidePanel.showBooking(room, in, out);
    }

    /** "You're booked" text on the lobby panel after confirming. */
    public void showBooked(HotelData.Reservation reservation) {
        if (sidePanel != null) sidePanel.showBooked(reservation);
    }

    /** Slides in the "What's included" panel for a room (customer pages). */
    public void showRoomDetails(HotelData.Room room, java.time.LocalDate in, java.time.LocalDate out) {
        if (drawer != null && room != null) drawer.show(room, in, out);
    }

    /** Opens the customer chat window (used by the Help icon). */
    public void openChat() {
        if (chat != null) chat.open();
    }

    public boolean isDarkTheme() {
        return darkTheme;
    }

    /** Switch light/dark mode with a short crossfade. The choice is remembered for next time. */
    public void toggleTheme() {
        darkTheme = !darkTheme;
        Preferences.userRoot().node("hotel-management-system").putBoolean("darkTheme", darkTheme);
        if (root == null) return;
        ImageView before = null;
        if (root.getWidth() > 0 && root.getHeight() > 0) {
            WritableImage shot = root.snapshot(null, null);
            before = new ImageView(shot);
            before.setManaged(false);
            before.setMouseTransparent(true);
            root.getChildren().add(before);
        }
        applyThemeClass();
        if (topBar != null) topBar.updateThemeButton();
        if (before != null) {
            ImageView old = before;
            FadeTransition fade = new FadeTransition(Duration.millis(450), old);
            fade.setFromValue(1);
            fade.setToValue(0);
            fade.setInterpolator(Interpolator.EASE_BOTH);
            fade.setOnFinished(e -> root.getChildren().remove(old));
            fade.play();
        }
    }

    private void applyThemeClass() {
        if (root == null) return;
        root.getStyleClass().removeAll("theme-dark", "theme-light", "customer-root", "staff-root");
        // Customers and staff both get the light/dark design.
        if (role != null) {
            root.getStyleClass().add(darkTheme ? "theme-dark" : "theme-light");
            root.getStyleClass().add(role == Role.CUSTOMER ? "customer-root" : "staff-root");
        }
    }

    public Role getRole() {
        return role;
    }

    public void showLogin() {
        if (role != null) DataStore.save();   // signing out saves everything
        role = null;
        root = null;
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
            pages.put("Book", new GuestBookingPanel(this));
            pages.put("MyBooking", new GuestManagePanel(this));
        } else if (role == Role.EMPLOYEE) {
            // Employee (staff / staff123): their own work page and messages.
            pages.put("MyWork", new EmployeeHome(this));
            pages.put("Messages", new MessagesPanel(this));
        } else {
            pages.put("Dashboard", new Dashboard(this));
            pages.put("Rooms", role == Role.ADMIN ? new RoomsPanel(this) : new GuestRoomsPanel(this));
            if (role == Role.RECEPTIONIST) {
                pages.put("Reservations", new ReservationsPanel(this));
                pages.put("Reception", new ReceptionPanel(this));
            } else {
                pages.put("Reports", new ReportsPanel(this));
            }
            pages.put("Messages", new MessagesPanel(this));
        }

        workspace = new BorderPane();
        workspace.getStyleClass().add(role == Role.CUSTOMER ? "customer-theme" : "staff-theme");
        topBar = new TopBar(this);
        sidePanel = new SidePanel(this);
        if (role == Role.CUSTOMER) {
            workspace.setTop(topBar);
        } else {
            // Staff: announcement bar under the top bar (the admin can edit it).
            workspace.setTop(new VBox(topBar, new AnnouncementBar(this)));
        }
        workspace.setLeft(sidePanel);
        // The root StackPane carries the light/dark class and hosts the crossfade when switching themes.
        root = new StackPane(workspace);
        chat = null;
        drawer = null;
        if (role == Role.CUSTOMER) {
            chat = new ChatWidget();          // Messenger-style chat button in the corner
            drawer = new RoomDetailsDrawer(this);   // "What's included" side panel
            root.getChildren().addAll(chat, drawer);
        } else {
            // Staff assistant: search employees, who's on duty, monthly revenue (admin), today's bookings.
            Role staffRole = role;
            boolean admin = role == Role.ADMIN;
            chat = new ChatWidget(q -> StaffAssistant.answer(q, staffRole), "HA", "Hotel Assistant",
                    "Ask about staff" + (admin ? ", revenue" : "") + " and today's bookings",
                    "Ask the hotel assistant",
                    "Hi! I can search employees, tell you who's on duty"
                            + (admin ? ", and give the revenue for any month or year." : ", and list today's arrivals and departures.")
                            + " Type a question or tap a suggestion.",
                    admin
                            ? new String[]{"Who's on duty?", "Revenue last month", "Revenue this year", "Find receptionist", "Pending requests"}
                            : new String[]{"Who's on duty?", "Find housekeeping", "Arrivals today", "Pending requests", "Rooms"});
            root.getChildren().add(chat);
        }
        applyThemeClass();
        Scene scene = new Scene(root, 1180, 760);
        Ui.applyStyles(scene);
        stage.setScene(scene);
        stage.centerOnScreen();

        if (role == Role.CUSTOMER) showPage("Rooms");
        else if (role == Role.EMPLOYEE) showPage("MyWork");
        else showPage("Dashboard");
        refreshMessageBadge();
    }

    public void showPage(String requestedPage) {
        if (role == null || pages.isEmpty()) return;

        String page = pages.containsKey(requestedPage) ? requestedPage : pages.keySet().iterator().next();
        Parent content = pages.get(page);

        topBar.setActive(page);
        sidePanel.update(page);
        boolean home = content instanceof GuestHomePanel;
        // Every page now uses the full width (the old photo side panel is no longer shown).
        boolean wide = role != Role.CUSTOMER || home || content instanceof GuestBookingPanel
                || content instanceof GuestManagePanel;
        sidePanel.setVisible(!wide);
        sidePanel.setManaged(!wide);

        if (content instanceof GuestHomePanel homePanel) {
            ScrollPane scroll = new ScrollPane(homePanel);
            SmoothScroll.apply(scroll);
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
            SmoothScroll.apply(scroll);
            scroll.setFitToWidth(true);
            scroll.setFitToHeight(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("workspace-scroll");
            workspace.setCenter(scroll);
        } else {
            workspace.setCenter(content);
        }

        animateIn(workspace.getCenter());
        refreshAll();
    }

    /** New page content fades in and rises slightly. */
    private static void animateIn(Node node) {
        if (node == null) return;
        node.setOpacity(0);
        node.setTranslateY(14);
        FadeTransition fade = new FadeTransition(Duration.millis(320), node);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(Duration.millis(380), node);
        rise.setToY(0);
        rise.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        new ParallelTransition(fade, rise).play();
    }

    /** Open the booking page, pre-filled from a room card on the customer home page. */
    public void bookRoom(java.time.LocalDate in, java.time.LocalDate out, int roomNumber) {
        showPage("Book");
        if (pages.get("Book") instanceof GuestBookingPanel panel) panel.prefill(in, out, roomNumber);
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
            else if (page instanceof GuestManagePanel p) p.refreshData();
            else if (page instanceof EmployeeHome p) p.refreshData();
            else if (page instanceof MessagesPanel p) p.refreshData();
        }
    }

    /** Closing the window (or Exit) also saves. */
    @Override
    public void stop() {
        DataStore.save();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
