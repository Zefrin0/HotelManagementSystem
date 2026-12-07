import javafx.animation.*;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Top navigation bar, the same modern design for customers and staff:
 * logo + name on the left, tabs in a rounded segmented bar exactly in the middle (with a
 * highlight that slides to the current page), and theme / Book now / Sign out on the right.
 * Staff see their own tabs, their role, and no "Book now".
 */
public class TopBar extends HBox {
    private final Main main;
    private final Map<String, Button> tabs = new LinkedHashMap<>();
    private Button themeButton;

    // Customer layout pieces
    private HBox leftSide;
    private HBox rightSide;
    private HBox segment;
    private StackPane segmentWrap;
    private final Region indicator = new Region();
    private Button recordsButton;   // admin and front desk
    private Button reservationsButton;   // admin only
    private final DoubleProperty indicatorWidth = new SimpleDoubleProperty(0);
    private Timeline slide;
    private String activePage;

    private static final String SUN = "M12,7 A5,5 0 1,1 11.99,7 Z M11,1 h2 v3 h-2 Z M11,20 h2 v3 h-2 Z M1,11 h3 v2 h-3 Z M20,11 h3 v2 h-3 Z "
            + "M4.2,5.6 l1.4,-1.4 2.1,2.1 -1.4,1.4 Z M16.3,17.7 l1.4,-1.4 2.1,2.1 -1.4,1.4 Z M4.2,18.4 l2.1,-2.1 1.4,1.4 -2.1,2.1 Z M16.3,6.3 l2.1,-2.1 1.4,1.4 -2.1,2.1 Z";
    private static final String MOON = "M15,2 A10,10 0 1,0 22,15 A8,8 0 1,1 15,2 Z";
    private static final String ICON_PLUS = "M11,4 h2 v7 h7 v2 h-7 v7 h-2 v-7 H4 v-2 h7 Z";
    private static final String ICON_EXIT = "M10,17 l1.4,1.4 L17.8,12 11.4,5.6 10,7 l4,4 H3 v2 h11 Z M19,3 h-7 v2 h7 v14 h-7 v2 h7 a2,2 0 0,0 2,-2 V5 a2,2 0 0,0 -2,-2 Z";
    private static final String ICON_ROOMS = "M2,6 h2 v7 h7 V9 h8 a3,3 0 0,1 3,3 v7 h-2 v-2 H4 v2 H2 Z M5,10.5 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z";
    private static final String ICON_BOOK = "M4,5 h16 a1,1 0 0,1 1,1 v14 a1,1 0 0,1 -1,1 H4 a1,1 0 0,1 -1,-1 V6 a1,1 0 0,1 1,-1 Z "
            + "M5,10 v9 h14 v-9 Z M7,2 h2 v5 h-2 Z M15,2 h2 v5 h-2 Z M7,12 h3 v3 h-3 Z";
    private static final String ICON_DASH = "M3,3 h8 v10 h-8 Z M13,3 h8 v6 h-8 Z M13,11 h8 v10 h-8 Z M3,15 h8 v6 h-8 Z";
    private static final String ICON_CASE = "M9,3 h6 a2,2 0 0,1 2,2 v2 h3 a2,2 0 0,1 2,2 v10 a2,2 0 0,1 -2,2 H4 a2,2 0 0,1 -2,-2 V9 a2,2 0 0,1 2,-2 h3 V5 a2,2 0 0,1 2,-2 Z M9,5 v2 h6 V5 Z M2,12 h20 v1.6 H2 Z";
    private static final String ICON_STAR = "M12,2.5 l2.9,6 6.6,0.9 -4.8,4.6 1.2,6.5 L12,17.4 6.1,20.5 7.3,14 2.5,9.4 9.1,8.5 Z";
    private static final String ICON_KEY = "M15,2 a6,6 0 1,1 -5.2,9 L3,17.8 V21 h3.5 v-2 h2 v-2 h2 l1.3,-1.3 A6,6 0 0,1 15,2 Z "
            + "M16,5 a2,2 0 1,0 0.01,0 Z";
    private static final String ICON_ACCOUNT =
            "M12,2 a5,5 0 1,1 -0.01,0 Z M3,21 c0,-4.4 4,-7.5 9,-7.5 s9,3.1 9,7.5 Z M17.5,4.5 h4 v1.6 h-4 Z M17.5,8 h4 v1.6 h-4 Z";
    private static final String ICON_CHEVRON = "M6.4,8.6 L12,14.2 17.6,8.6 19,10 12,17 5,10 Z";
    private static final String ICON_TEAM =
            "M9,11 a3.5,3.5 0 1,1 0.01,0 Z M17,11 a2.8,2.8 0 1,1 0.01,0 Z M2,20 c0,-3.5 3.2,-6 7,-6 s7,2.5 7,6 Z M15.5,20 c0,-2 -0.8,-3.8 -2.1,-5.1 0.9,-0.4 2,-0.6 3.1,-0.6 3.1,0 5.5,2 5.5,5.7 Z";
    private static final String ICON_CHART = "M4,20 V10 h3 v10 Z M10.5,20 V4 h3 v16 Z M17,20 v-7 h3 v7 Z";
    private static final String ICON_CHAT =
            "M12,3 C6.5,3 2,6.9 2,11.6 c0,2.6 1.4,5 3.6,6.5 L5,22 l4.1,-2.2 c0.9,0.2 1.9,0.4 2.9,0.4 5.5,0 10,-3.9 10,-8.6 S17.5,3 12,3 Z";
    private static final String ICON_HISTORY = "M12,2 A10,10 0 1,1 11.99,2 Z M12,4 A8,8 0 1,0 12.01,4 Z M11,7 h2 v5 l3.5,2 -1,1.7 -4.5,-2.7 Z";

    public TopBar(Main main) {
        this.main = main;
        getStyleClass().add("top-bar");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(4);
        // Customers and staff share the same modern bar; only the tabs and buttons differ.
        getStyleClass().add("top-bar-dark");
        buildCustomerBar();
    }

    // =================================================================
    // Customer
    // =================================================================

    /** Name shown top-left: the team member's name, or the customer's username. */
    private String displayName() {
        String user = main.getSignedInUser() == null ? "" : main.getSignedInUser().trim();
        StaffData.Staff person = StaffData.forAccount(user);
        if (person != null) return person.name();
        StaffData.Account account = StaffData.CREATED.get(user.toLowerCase());
        if (account != null && account.name != null && !account.name.isBlank()) return account.name;
        if (user.equalsIgnoreCase("customer")) return "Demo customer";
        if (!user.isEmpty()) return user;
        return "Senior Developers";
    }

    private void buildCustomerBar() {
        // ---- Left: logo mark + two-line name ----
        // The signed-in person's name and initials (staff: their team name; customers: their username).
        String who = displayName();
        String[] parts = who.trim().split("\\s+");
        String initials = (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
        Label mark = new Label(initials);
        mark.getStyleClass().add("brand-mark");
        mark.setMinSize(34, 34);
        mark.setPrefSize(34, 34);
        mark.setAlignment(Pos.CENTER);
        Label name = new Label(who);
        name.getStyleClass().add("brand-name");
        name.setId("brand-user-name");
        name.setMaxWidth(190);   // long names end with "…" instead of pushing the tabs
        name.setTooltip(new Tooltip(who));
        Label sub = new Label("HOTEL");
        sub.getStyleClass().add("brand-sub");
        VBox words = new VBox(0, name, sub);
        words.setAlignment(Pos.CENTER_LEFT);
        HBox brand = new HBox(10, mark, words);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setCursor(javafx.scene.Cursor.HAND);
        brand.setOnMouseClicked(e -> main.showPage(main.getRole() == Role.CUSTOMER ? "Rooms"
                : main.getRole() == Role.EMPLOYEE ? "MyWork" : "Dashboard"));
        leftSide = new HBox(brand);
        leftSide.setAlignment(Pos.CENTER_LEFT);

        // ---- Middle: segmented tabs with a sliding highlight ----
        boolean customer = main.getRole() == Role.CUSTOMER;
        if (customer) sub.setText("CUSTOMER");
        if (!customer) sub.setText(switch (main.getRole()) {
            case ADMIN -> "ADMINISTRATOR";
            case MANAGER -> "MANAGER";
            case EMPLOYEE -> "STAFF";
            default -> "FRONT DESK";
        });
        segment = new HBox(2);
        if (customer) {
            segment.getChildren().addAll(
                    addTab("Rooms", "Rooms", "rooms", ICON_ROOMS),
                    addTab("Book a Room", "Book", "book", ICON_BOOK),
                    addTab("History", "MyBooking", "my-booking", ICON_HISTORY),
                    addTab("Feedback", "Feedback", "feedback", ICON_STAR));
        } else if (main.getRole() == Role.EMPLOYEE) {
            segment.getChildren().addAll(
                    addTab("My work", "MyWork", "my-work", ICON_DASH),
                    addTab("Messages", "Messages", "messages", ICON_CHAT),
                    addTab("Feedback", "Feedback", "feedback", ICON_STAR));
        } else {
            segment.getChildren().addAll(
                    addTab("Dashboard", "Dashboard", "dashboard", ICON_DASH),
                    addTab("Rooms", "Rooms", "rooms", ICON_ROOMS));
            if (main.getRole() == Role.RECEPTIONIST) {
                segment.getChildren().addAll(
                        addTab("Reservations", "Reservations", "reservations", ICON_BOOK),
                        addTab("Check-in / out", "Reception", "reception", ICON_KEY),
                        addTab("Feedback", "Feedback", "feedback", ICON_STAR));
            } else if (main.getRole() == Role.MANAGER) {
                segment.getChildren().addAll(addTab("Manager hub", "Manager", "manager", ICON_CASE),
                        addTab("Reports", "Reports", "reports", ICON_CHART),
                        addTab("Team", "Team", "team", ICON_TEAM));
            } else {
                segment.getChildren().addAll(addTab("Reports", "Reports", "reports", ICON_CHART),
                        addTab("Team", "Team", "team", ICON_TEAM),
                        addTab("Accounts", "Accounts", "accounts", ICON_ACCOUNT));
            }
            segment.getChildren().add(addTab("Messages", "Messages", "messages", ICON_CHAT));
        }
        segment.setAlignment(Pos.CENTER);
        indicator.getStyleClass().add("nav-indicator");
        indicator.setManaged(false);
        indicator.setMouseTransparent(true);
        indicatorWidth.addListener((obs, o, w) -> indicator.resize(w.doubleValue(), indicator.getHeight()));
        segmentWrap = new StackPane(indicator, segment);
        if (segment.getChildren().size() >= 5) segmentWrap.getStyleClass().add("many-tabs");   // tighter tabs
        if (segment.getChildren().size() >= 6) segmentWrap.getStyleClass().add("six-tabs");    // admin: tighter still
        segmentWrap.getStyleClass().add("nav-segment");
        segmentWrap.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        segmentWrap.setMinWidth(USE_PREF_SIZE);

        // ---- Right: theme, Book now, Sign out ----
        themeButton = new Button();
        themeButton.setId("nav-theme");
        themeButton.getStyleClass().add("theme-toggle");
        themeButton.setMinSize(32, 32);
        themeButton.setPrefSize(32, 32);
        themeButton.setMaxSize(32, 32);
        themeButton.setOnAction(e -> {
            main.toggleTheme();
            Node icon = themeButton.getGraphic();
            RotateTransition spin = new RotateTransition(Duration.millis(550), icon);
            spin.setFromAngle(-120);
            spin.setToAngle(0);
            spin.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
            ScaleTransition pop = new ScaleTransition(Duration.millis(550), icon);
            pop.setFromX(0.4);
            pop.setFromY(0.4);
            pop.setToX(1);
            pop.setToY(1);
            pop.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
            new ParallelTransition(spin, pop).play();
        });
        updateThemeButton();

        Button book = new Button("Book now");
        book.setId("nav-book-now");
        book.getStyleClass().add("top-cta");
        book.setGraphic(barIcon(ICON_PLUS, "top-cta-icon", 0.5));
        book.setGraphicTextGap(6);
        book.setMinHeight(32);
        book.setPrefHeight(32);
        book.setMinWidth(Region.USE_PREF_SIZE);
        book.setOnAction(e -> main.showPage("Book"));

        Button back = new Button("Sign out");
        back.setId("nav-back");
        back.getStyleClass().add("top-signout");
        back.setGraphic(barIcon(ICON_EXIT, "top-signout-icon", 0.5));
        back.setGraphicTextGap(6);
        back.setMinHeight(32);
        back.setPrefHeight(32);
        back.setMinWidth(Region.USE_PREF_SIZE);   // never "Si..."
        back.setOnAction(e -> main.showLogin());

        if (customer) {
            rightSide = new HBox(8, themeButton, book, back);
        } else {
            // Staff: no "Book now"; Sign out keeps the id the tests use.
            back.setId("nav-logout");
            // The logo already says FRONT DESK / ADMINISTRATOR / STAFF, so no name label here
            // (it got cut off when there are five tabs). Hover the logo to see who is signed in.
            StaffData.Staff person = StaffData.forAccount(main.getSignedInUser());
            Tooltip.install(brand, new Tooltip("Signed in as " + (person != null
                    ? person.name() + " (" + person.job() + ")" : main.getRole().label)));
            if (main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER || main.getRole() == Role.RECEPTIONIST) {
                // Records sits right of the light/dark button and opens its own page.
                recordsButton = new Button("Records");
                recordsButton.setId("nav-records");
                recordsButton.getStyleClass().add("records-top");
                recordsButton.setGraphic(barIcon(ICON_CHART, "records-top-icon", 0.55));
                recordsButton.setGraphicTextGap(6);
                recordsButton.setMinWidth(Region.USE_PREF_SIZE);
                recordsButton.setOnAction(e -> main.showPage("Records"));
                hoverGrow(recordsButton, 1.04);
                recordsButton.setVisible(false);
                recordsButton.setManaged(false);
                if (main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER) {
                    // Admin and manager: one small menu (like a "more" menu) instead of two big buttons.
                    MenuButton more = new MenuButton();
                    more.setId("nav-more");
                    more.getStyleClass().add("top-more");
                    more.setGraphic(barIcon(ICON_CHEVRON, "top-more-icon", 0.7));
                    more.setTooltip(new Tooltip("Reservations, Records and Feedback"));
                    MenuItem reservations = new MenuItem("Reservations", barIcon(ICON_BOOK, "menu-icon", 0.6));
                    reservations.setId("nav-admin-reservations");
                    reservations.setOnAction(e -> main.showPage("Reservations"));
                    MenuItem records = new MenuItem("Records", barIcon(ICON_CHART, "menu-icon", 0.6));
                    records.setId("nav-admin-records");
                    records.setOnAction(e -> main.showPage("Records"));
                    MenuItem feedback = new MenuItem("Feedback", barIcon(ICON_STAR, "menu-icon", 0.6));
                    feedback.setId("nav-admin-feedback");
                    feedback.setOnAction(e -> main.showPage("Feedback"));
                    more.getItems().addAll(reservations, records, feedback);
                    recordsButton = null;
                    rightSide = new HBox(8, themeButton, more, back);
                } else {
                    rightSide = new HBox(8, themeButton, recordsButton, back);
                }
            } else {
                rightSide = new HBox(8, themeButton, back);
            }
        }
        rightSide.setAlignment(Pos.CENTER_RIGHT);
        for (Node n : new Node[]{themeButton, book, back}) hoverGrow(n, 1.04);

        // Left and right share the spare space equally, so the tabs sit exactly in the middle.
        for (HBox side : new HBox[]{leftSide, rightSide}) {
            HBox.setHgrow(side, Priority.ALWAYS);
            side.setPrefWidth(0);
        }
        getChildren().addAll(leftSide, segmentWrap, rightSide);
        widthProperty().addListener((obs, o, w) -> balanceSides());
        Platform.runLater(this::balanceSides);
    }

    /** Make both sides equally wide when there is room, so the tabs are centred. */
    private void balanceSides() {
        if (leftSide == null) return;
        double leftNeed = leftSide.prefWidth(-1);
        double rightNeed = rightSide.prefWidth(-1);
        double room = getWidth() - segmentWrap.prefWidth(-1) - snappedLeftInset() - snappedRightInset() - getSpacing() * 2;
        double equal = Math.max(leftNeed, rightNeed);
        boolean fits = room >= equal * 2;
        leftSide.setMinWidth(fits ? equal : leftNeed);
        rightSide.setMinWidth(fits ? equal : rightNeed);
        Platform.runLater(() -> moveIndicator(false));
    }

    // =================================================================
    // Tabs
    // =================================================================

    private Button addTab(String title, String page, String id, String svg) {
        Button button = new Button(title);
        button.setId("nav-" + id);
        button.getStyleClass().add("top-tab");
        if (svg != null) {
            button.setGraphic(barIcon(svg, "tab-icon", 0.62));
            button.setGraphicTextGap(7);
        }
        button.setOnAction(e -> main.showPage(page));
        tabs.put(page, button);
        if (main.getRole() == Role.CUSTOMER) {
            button.widthProperty().addListener((obs, o, w) -> { if (page.equals(activePage)) moveIndicator(false); });
        }
        return button;
    }

    /** Show a count on a tab, e.g. "Messages (2)" for unread messages. */
    public void setTabCount(String page, int count) {
        Button tab = tabs.get(page);
        if (tab == null) return;
        String base = tab.getText().replaceAll("\\s*\\(\\d+\\)$", "");
        tab.setText(count > 0 ? base + " (" + count + ")" : base);
        tab.getStyleClass().remove("has-unread");
        if (count > 0) tab.getStyleClass().add("has-unread");
    }

    public void setActive(String page) {
        activePage = page;
        if (recordsButton != null) {
            recordsButton.getStyleClass().remove("active");
            if ("Records".equals(page)) recordsButton.getStyleClass().add("active");
            // Front desk: on Reservations and Records.
            boolean show = "Reservations".equals(page) || "Records".equals(page);
            recordsButton.setVisible(show);
            recordsButton.setManaged(show);
            if (reservationsButton != null) {
                reservationsButton.getStyleClass().remove("active");
                if ("Reservations".equals(page)) reservationsButton.getStyleClass().add("active");
                reservationsButton.setVisible(show);
                reservationsButton.setManaged(show);
            }
            Platform.runLater(this::balanceSides);
        }
        tabs.forEach((name, button) -> {
            button.getStyleClass().remove("active");
            if (name.equals(page)) button.getStyleClass().add("active");
        });
        if (segment != null) Platform.runLater(() -> moveIndicator(true));
    }

    /** Slide the highlight pill under the current tab. */
    private void moveIndicator(boolean animate) {
        if (segment == null) return;
        Button active = tabs.get(activePage);
        if (active == null || active.getWidth() <= 0) {
            indicator.setVisible(false);
            return;
        }
        indicator.setVisible(true);
        Bounds b = active.getBoundsInParent();
        double x = segment.getLayoutX() + b.getMinX();
        double y = segment.getLayoutY() + b.getMinY();
        double w = b.getWidth();
        double h = b.getHeight();
        indicator.setLayoutX(0);
        indicator.setLayoutY(y);
        if (slide != null) slide.stop();
        if (!animate || indicatorWidth.get() <= 0) {
            // First time (or a resize): jump straight there.
            indicator.setTranslateX(x);
            indicatorWidth.set(w);
            indicator.resize(w, h);
            return;
        }
        indicator.resize(indicatorWidth.get(), h);
        Interpolator ease = Interpolator.SPLINE(0.3, 0.9, 0.25, 1);
        slide = new Timeline(new KeyFrame(Duration.millis(380),
                new KeyValue(indicator.translateXProperty(), x, ease),
                new KeyValue(indicatorWidth, w, ease)));
        slide.play();
    }

    // =================================================================
    // Theme button
    // =================================================================

    /** Icon only: a sun in dark mode (tap for light), a moon in light mode (tap for dark). */
    public void updateThemeButton() {
        if (themeButton == null) return;
        boolean dark = main.isDarkTheme();
        SVGPath icon = new SVGPath();
        icon.setContent(dark ? SUN : MOON);
        icon.getStyleClass().add("theme-icon");
        icon.setScaleX(0.62);
        icon.setScaleY(0.62);
        themeButton.setGraphic(new Group(icon));
        themeButton.setText(null);
        themeButton.setTooltip(new Tooltip(dark ? "Switch to light mode" : "Switch to dark mode"));
    }

    // ---------- helpers ----------

    private static Node barIcon(String svg, String styleClass, double scale) {
        SVGPath p = new SVGPath();
        p.setContent(svg);
        p.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        p.getStyleClass().add(styleClass);
        p.setScaleX(scale);
        p.setScaleY(scale);
        return new Group(p);
    }

    private static void hoverGrow(Node n, double scale) {
        ScaleTransition grow = new ScaleTransition(Duration.millis(140), n);
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, ev -> {
            grow.stop(); grow.setToX(scale); grow.setToY(scale); grow.playFromStart();
        });
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, ev -> {
            grow.stop(); grow.setToX(1); grow.setToY(1); grow.playFromStart();
        });
    }
}
