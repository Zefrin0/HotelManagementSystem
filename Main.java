import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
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
    /** How to build each page. Pages are built when first opened (or quietly after sign-in), not all at once. */
    private final Map<String, java.util.function.Supplier<Parent>> factories = new LinkedHashMap<>();
    private StackPane root;
    private ChatWidget chat;
    private RoomDetailsDrawer drawer;
    private boolean darkTheme = Preferences.userRoot().node("hotel-management-system").getBoolean("darkTheme", true);

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        // If something goes wrong in a button or page, keep the app usable and say what happened.
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            reportError(error);
        });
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
        StaffData.Staff desk = StaffData.forAccount(signedInUser);
        HotelData.deskUser = desk != null ? desk.name() : "";   // who gets credit for bookings and payments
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
        factories.clear();
        swapRoot(new LoginPanel(this));
    }

    /**
     * Show a new screen in the same window with a slow, smooth transition:
     * the old screen gently zooms and fades away while the new one rises into place.
     * The old screen's picture covers the new one for a moment first, so the new screen can
     * finish its first (heavy) layout without any stutter showing.
     */
    private boolean transitioning;

    private void swapRoot(Parent next) {
        Scene scene = stage.getScene();
        if (scene == null) {
            scene = new Scene(next, 1180, 760);
            Ui.applyStyles(scene);
            stage.setScene(scene);
            stage.centerOnScreen();
            return;
        }
        ImageView before = null;
        Parent old = scene.getRoot();
        if (old != null && scene.getWidth() > 0 && scene.getHeight() > 0 && next instanceof StackPane) {
            try {
                before = new ImageView(old.snapshot(null, null));
            } catch (Exception ignored) {
                before = null;   // no picture: just switch
            }
        }
        scene.setRoot(next);
        if (before == null || !(next instanceof StackPane pane) || pane.getChildren().isEmpty()) return;

        ImageView shot = before;
        shot.setManaged(false);
        shot.setMouseTransparent(true);
        // Only the picture of the old screen moves: it gently zooms and dissolves, revealing the new
        // screen underneath. The new screen itself is never scaled or re-drawn into a buffer, so its own
        // animations (room cards, lobby) don't slow the transition down.
        pane.getChildren().add(shot);
        shot.setCache(true);
        shot.setCacheHint(javafx.scene.CacheHint.SPEED);
        transitioning = true;

        Interpolator soft = Interpolator.SPLINE(0.4, 0.0, 0.2, 1.0);
        FadeTransition outFade = new FadeTransition(Duration.millis(750), shot);
        outFade.setToValue(0);
        outFade.setInterpolator(soft);
        ScaleTransition outZoom = new ScaleTransition(Duration.millis(900), shot);
        outZoom.setToX(1.05);
        outZoom.setToY(1.05);
        outZoom.setInterpolator(soft);
        ParallelTransition all = new ParallelTransition(outFade, outZoom);
        all.setOnFinished(e -> {
            pane.getChildren().remove(shot);
            transitioning = false;
        });
        // Wait two frames so the new screen is laid out under the picture, then animate.
        PauseTransition settle = new PauseTransition(Duration.millis(120));
        settle.setOnFinished(e -> all.play());
        settle.play();
    }

    /** The page with this name, built the first time it's needed. */
    private Parent page(String key) {
        Parent p = pages.get(key);
        if (p == null && factories.containsKey(key)) {
            p = factories.get(key).get();
            pages.put(key, p);
            if (p instanceof GuestBookingPanel book) book.restoreDraft();   // dates/room picked last time
        }
        return p;
    }

    /** After the first page is on screen, build the other pages one at a time, so tabs open instantly later. */
    private void buildRestLater() {
        Role forRole = role;
        java.util.List<String> keys = new java.util.ArrayList<>(factories.keySet());
        PauseTransition wait = new PauseTransition(Duration.millis(1400));   // after the sign-in transition
        wait.setOnFinished(e -> buildNext(keys, 0, forRole));
        wait.play();
    }

    private void buildNext(java.util.List<String> keys, int i, Role forRole) {
        if (role != forRole || i >= keys.size()) return;   // signed out meanwhile, or done
        try {
            page(keys.get(i));
        } catch (Exception error) {
            error.printStackTrace();
        }
        PauseTransition gap = new PauseTransition(Duration.millis(160));   // one page at a time, with room to breathe
        gap.setOnFinished(e -> buildNext(keys, i + 1, forRole));
        gap.play();
    }

    public void enterWorkspace(Role selectedRole) {
        role = selectedRole;
        pages.clear();
        factories.clear();

        if (role == Role.CUSTOMER) {
            factories.put("Rooms", () -> new GuestHomePanel(this));
            factories.put("Book", () -> new GuestBookingPanel(this));
            factories.put("MyBooking", () -> new GuestManagePanel(this));
            factories.put("Feedback", () -> new FeedbackPanel(this));
        } else if (role == Role.EMPLOYEE) {
            // Employee (staff / staff123): their own work page and messages.
            factories.put("MyWork", () -> new EmployeeHome(this));
            factories.put("Messages", () -> new MessagesPanel(this));
            factories.put("Feedback", () -> new FeedbackPanel(this));   // anonymous staff feedback
        } else {
            factories.put("Dashboard", () -> new Dashboard(this));
            Role r = role;
            factories.put("Rooms", () -> r == Role.ADMIN || r == Role.MANAGER ? new RoomsPanel(this) : new GuestRoomsPanel(this));
            if (role == Role.RECEPTIONIST) {
                factories.put("Reservations", () -> new ReservationsPanel(this));
                factories.put("Reception", () -> new ReceptionPanel(this));
                factories.put("Records", () -> new RecordsPanel(true));   // cancellations, payments, bookings
            } else {
                factories.put("Reports", () -> new ReportsPanel(this));
                factories.put("Team", () -> new TeamPanel(this));   // departments and members
                if (role == Role.MANAGER) factories.put("Manager", () -> new ManagerPanel(this));   // manager only
                else factories.put("Accounts", () -> new AccountsPanel(this));   // every login, by type
                factories.put("Records", () -> new RecordsPanel(true));     // opened from the red Records button
                factories.put("Reservations", () -> new ReservationsPanel(this));   // red Reservations button (same as front desk)
            }
            factories.put("Messages", () -> new MessagesPanel(this));
            factories.put("Feedback", () -> new FeedbackPanel(this));   // guest and staff feedback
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
            chat.enableFrontDesk(signedInUser);   // "Talk to a receptionist"
            drawer = new RoomDetailsDrawer(this);   // "What's included" side panel
            root.getChildren().addAll(chat, drawer);
        } else {
            // Staff assistant: search employees, who's on duty, monthly revenue (admin), today's bookings.
            Role staffRole = role;
            boolean admin = role == Role.ADMIN || role == Role.MANAGER;
            chat = new ChatWidget(q -> StaffAssistant.answer(q, staffRole), "HA", "Hotel Assistant",
                    "Ask about staff" + (admin ? ", revenue" : "") + " and today's bookings",
                    "Ask the hotel assistant",
                    "Hi! I can search employees, tell you who's on duty"
                            + (admin ? ", and give the revenue for any month or year." : ", and list today's arrivals and departures.")
                            + " Type a question or tap a suggestion.",
                    role == Role.MANAGER
                            ? new String[]{"Who's on duty?", "Arrivals today", "This month", "Revenue this year",
                                    "Time off", "Cancelled this month", "Customers waiting", "Feedback"}
                            : admin
                            ? new String[]{"Who's on duty?", "This month", "Cancelled this month", "Payments this month",
                                    "Revenue this year", "Time off", "Accounts", "Customers waiting", "Feedback"}
                            : staffRole == Role.RECEPTIONIST
                            ? new String[]{"Who's on duty?", "Arrivals today", "Pending requests", "Customers waiting",
                                    "This month", "Cancelled this month", "Payments this month", "Feedback"}
                            : new String[]{"Who's on duty?", "Find housekeeping", "Time off", "Group chats", "Rooms", "Feedback"});
            root.getChildren().add(chat);
        }
        applyThemeClass();
        swapRoot(root);

        if (role == Role.CUSTOMER) showPage("Rooms");
        else if (role == Role.EMPLOYEE) showPage("MyWork");
        else showPage("Dashboard");
        refreshMessageBadge();
        buildRestLater();
    }

    public void showPage(String requestedPage) {
        if (role == null || factories.isEmpty()) return;

        String page = factories.containsKey(requestedPage) ? requestedPage : factories.keySet().iterator().next();
        Parent content = page(page);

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

        if (!transitioning) animateIn(workspace.getCenter());
        if (chat != null) chat.setLauncherShown(!(content instanceof MessagesPanel));
        // Only the page you open is refreshed (the others refresh when you open them): much faster tabs.
        try {
            refreshPage(content);
        } catch (Exception error) {
            error.printStackTrace();
            reportError(error);
        }
    }

    /** New page content fades in and rises slightly. */
    private static void animateIn(Node node) {
        if (node == null) return;
        // Drawn as one cached picture while it fades in, then back to normal: smooth even on big pages.
        node.setCache(true);
        node.setCacheHint(javafx.scene.CacheHint.SPEED);
        node.setOpacity(0);
        node.setTranslateY(10);
        FadeTransition fade = new FadeTransition(Duration.millis(220), node);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(Duration.millis(260), node);
        rise.setToY(0);
        rise.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        ParallelTransition both = new ParallelTransition(fade, rise);
        both.setOnFinished(e -> node.setCache(false));
        both.play();
    }

    /** The window's top node (for pop-ups opened from a page that isn't on screen). */
    public Node screenRoot() {
        return root;
    }

    /** The admin dashboard (built if needed), whose staff rows the Team page reuses. */
    public Dashboard dashboard() {
        return page("Dashboard") instanceof Dashboard d ? d : null;
    }

    /** Refresh a page only if it was already built and is on screen. */
    private boolean refreshingOther;
    public void refreshIfBuilt(String key) {
        Parent p = pages.get(key);
        if (p == null || p.getScene() == null || refreshingOther) return;
        refreshingOther = true;
        try {
            refreshPage(p);
        } finally {
            refreshingOther = false;
        }
    }

    /** Open Messages at this conversation (a department group chat or a one-to-one chat). */
    public void openConversation(String id) {
        showPage("Messages");
        if (page("Messages") instanceof MessagesPanel panel) panel.openConversation(id);
    }

    /** Open the booking page, pre-filled from a room card on the customer home page. */
    public void bookRoom(java.time.LocalDate in, java.time.LocalDate out, int roomNumber) {
        showPage("Book");
        if (page("Book") instanceof GuestBookingPanel panel) panel.prefill(in, out, roomNumber);
    }

    /** Show a short "something went wrong" note (the full details are printed in the terminal). */
    private boolean reporting;
    private void reportError(Throwable error) {
        if (reporting) return;
        reporting = true;
        try {
            String what = error.getClass().getSimpleName() + (error.getMessage() == null ? "" : ": " + error.getMessage());
            System.err.println("[Hotel] Problem: " + what);
            if (root != null && root.getStyleClass().contains("customer-root")) {
                Toast.show(root, "Could not finish that (" + what + "). Details are in the terminal.");
            }
        } catch (Exception ignored) {
            // never fail while reporting a failure
        } finally {
            reporting = false;
        }
    }

    /** Rooms and Book a Room show the same dates: a change on one page is copied to the other. */
    private boolean sharingDates;
    public void shareDates(Object from, java.time.LocalDate in, java.time.LocalDate out) {
        if (sharingDates) return;
        sharingDates = true;
        try {
            for (Parent page : pages.values()) {
                if (page == from) continue;
                if (page instanceof GuestHomePanel home) home.setDates(in, out);
                else if (page instanceof GuestBookingPanel book) book.setDates(in, out);
            }
        } finally {
            sharingDates = false;
        }
    }

    public void refreshAll() {
        for (Parent page : pages.values()) {
            // One page failing to refresh must never stop the others (or the tabs) from working.
            try {
                refreshPage(page);
            } catch (Exception error) {
                error.printStackTrace();
                reportError(error);
            }
        }
    }

    private void refreshPage(Parent page) {
        {
            if (page instanceof Dashboard p) p.refreshData();
            else if (page instanceof RoomsPanel p) p.refreshTable();
            else if (page instanceof ReservationsPanel p) p.refreshTable();
            else if (page instanceof ReceptionPanel p) p.refreshTable();
            else if (page instanceof ReportsPanel p) p.refreshData();
            else if (page instanceof ManagerPanel p) p.refreshData();
            else if (page instanceof FeedbackPanel p) p.refreshData();
            else if (page instanceof GuestRoomsPanel p) p.refreshData();
            else if (page instanceof GuestHomePanel p) p.refreshData();
            else if (page instanceof GuestManagePanel p) p.refreshData();
            else if (page instanceof EmployeeHome p) p.refreshData();
            else if (page instanceof MessagesPanel p) p.refreshData();
            else if (page instanceof TeamPanel p) p.refreshData();
            else if (page instanceof AccountsPanel p) p.refreshData();
            else if (page instanceof RecordsPanel p) p.refreshData();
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
