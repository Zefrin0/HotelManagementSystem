import javafx.animation.*;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.net.URL;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Customer landing page in a clean, Apple Store-style layout: icon row, centered intro with a
 * gradient headline, a big rounded photo "stage", rounded tiles and pill buttons. Works in both light and dark mode; all colours come from
 * hotel.css (.theme-dark / .theme-light).
 *
 * Effects: photo stage that grows as you scroll, parallax, line-by-line intro, shine sweep on main buttons,
 * sections that rise in while scrolling, cards that pop in, lift, zoom their photo
 * and show a soft glow that follows the mouse.
 */
public class GuestHomePanel extends VBox {
    private static final String ANY = "Any room type";

    /** Short descriptions for the room types. Edit these to match your hotel. */
    private static final Map<String, String> TYPE_TEXT = Map.of(
            "Single", "A calm, compact room for one, with a comfortable bed and a quiet work corner.",
            "Double", "Room for two, with a larger bed, soft lighting and space to unwind.",
            "Deluxe", "Extra space, upgraded furnishings and a sitting area for longer stays.",
            "Suite", "Our most spacious option, with a separate lounge for families or special trips.");

    private final Main main;
    private final DatePicker arrival = new DatePicker();
    private final DatePicker departure = new DatePicker();
    private final ComboBox<String> type = new ComboBox<>();
    private final Label feedback = new Label();
    private final FlowPane cards = new FlowPane(22, 22);
    private final FlowPane typeTiles = new FlowPane(18, 18);
    private final List<Node> pendingReveals = new ArrayList<>();
    private boolean updating;

    // Parallax
    private Node heroPhoto;
    private Node heroText;
    private Node heroStage;
    private Node anchorNode;
    private ScrollPane scroller;
    private final ChangeListener<Number> scrollListener = (obs, o, n) -> onScroll();

    public GuestHomePanel(Main main) {
        this.main = main;
        getStyleClass().addAll("home", "apple-home");

        // ================= Icon row (like the Apple Store sub-menu) =================
        HBox iconRow = new HBox(6,
                navIcon(ICON_GRID, "All rooms", "nav-all", () -> { type.setValue(ANY); scrollTo(cardsAnchor()); }),
                navIcon(ICON_BED, "Single", "nav-single", () -> filterAndScroll("Single")),
                navIcon(ICON_BED2, "Double", "nav-double", () -> filterAndScroll("Double")),
                navIcon(ICON_STAR, "Deluxe", "nav-deluxe", () -> filterAndScroll("Deluxe")),
                navIcon(ICON_CROWN, "Suite", "nav-suite", () -> filterAndScroll("Suite")),
                navIcon(ICON_CALENDAR, "Book a room", "nav-icon-book", () -> main.bookRoom(arrival.getValue(), departure.getValue(), 0)),
                navIcon(ICON_TICKET, "History", "nav-icon-manage", () -> main.showPage("MyBooking")),
                navIcon(ICON_PHONE, "Help", "nav-help", main::openChat));
        iconRow.getStyleClass().add("icon-row");
        iconRow.setAlignment(Pos.CENTER);

        // ================= Intro (centered text on a clean background) =================
        Label eyebrow = new Label("Now taking bookings");
        eyebrow.getStyleClass().add("intro-new");
        Label brandLine = new Label("Senior Developers Hotel");
        brandLine.getStyleClass().add("intro-brand");
        Label title = new Label("Stay well. Sleep better.");
        title.getStyleClass().add("intro-title");
        title.setTextAlignment(TextAlignment.CENTER);
        title.setWrapText(true);
        double lowest = HotelData.rooms.stream().mapToDouble(r -> r.rate).min().orElse(0);
        Label sub = new Label("Rooms from " + Ui.money(lowest) + " a night. Change or cancel any time before check-in.");
        sub.getStyleClass().add("intro-sub");
        sub.setWrapText(true);
        sub.setTextAlignment(TextAlignment.CENTER);

        Button bookStay = new Button("Book");
        bookStay.setId("home-book");
        bookStay.getStyleClass().add("pill-primary-small");
        bookStay.setOnAction(e -> main.bookRoom(arrival.getValue(), departure.getValue(), 0));
        Button learn = new Button("See rooms \u203a");
        learn.setId("home-learn");
        learn.getStyleClass().add("pill-link");
        learn.setOnAction(e -> scrollTo(cardsAnchor()));
        Button manage = new Button("View history \u203a");
        manage.setId("home-manage");
        manage.getStyleClass().add("pill-link");
        manage.setOnAction(e -> main.showPage("MyBooking"));
        HBox heroButtons = new HBox(20, withShine(bookStay), learn, manage);
        heroButtons.setAlignment(Pos.CENTER);
        heroButtons.setPadding(new Insets(6, 0, 0, 0));

        VBox intro = new VBox(6, eyebrow, brandLine, title, sub, heroButtons);
        intro.setAlignment(Pos.CENTER);
        intro.setMaxWidth(820);
        VBox.setMargin(title, new Insets(4, 0, 4, 0));
        VBox introWrap = new VBox(intro);
        introWrap.setAlignment(Pos.CENTER);
        VBox.setMargin(introWrap, new Insets(54, 40, 0, 40));
        heroText = intro;

        // ================= Stage: the big rounded photo, like a product shot =================
        StackPane stage = new StackPane();
        stage.getStyleClass().add("hero-stage");
        stage.setMinHeight(440);
        stage.setPrefHeight(440);
        stage.setMaxHeight(440);
        stage.setMaxWidth(1120);
        Rectangle stageClip = new Rectangle();
        stageClip.setArcWidth(56);
        stageClip.setArcHeight(56);
        stageClip.widthProperty().bind(stage.widthProperty());
        stageClip.heightProperty().bind(stage.heightProperty());
        stage.setClip(stageClip);

        LoginBackground photo = new LoginBackground();   // same moving photo + floating lights as sign in
        heroPhoto = photo;
        Region shade = new Region();
        shade.getStyleClass().add("stage-shade");
        shade.setMouseTransparent(true);

        HBox infoStrip = new HBox(
                infoItem(ICON_CLOCK, "Check-in / check-out", "2:00 PM  \u00b7  12:00 PM"),
                infoItem(ICON_DESK, "Front desk", "Open 24 hours, every day"),
                infoItem(ICON_PHONE, "Customer support", "Ask the front desk any time"));
        infoStrip.getStyleClass().add("info-strip");
        infoStrip.setAlignment(Pos.CENTER);
        infoStrip.setMaxHeight(USE_PREF_SIZE);
        infoStrip.setMaxWidth(940);
        for (Node n : infoStrip.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
        StackPane.setAlignment(infoStrip, Pos.BOTTOM_CENTER);
        StackPane.setMargin(infoStrip, new Insets(0, 28, 24, 28));
        stage.getChildren().addAll(photo, shade, infoStrip);
        heroStage = stage;

        VBox stageWrap = new VBox(stage);
        stageWrap.setAlignment(Pos.CENTER);
        VBox.setMargin(stageWrap, new Insets(34, 48, 0, 48));

        // ================= Availability search =================
        type.setId("browse-type");
        type.setPrefWidth(190);
        type.valueProperty().addListener((obs, o, n) -> {
            if (!updating) refreshData();
        });
        arrival.setPromptText("Add date");
        arrival.setId("browse-arrival");
        arrival.setPrefWidth(170);
        departure.setPromptText("Add date");
        departure.setId("browse-departure");
        departure.setPrefWidth(170);
        arrival.valueProperty().addListener((obs, o, n) -> datesEdited());
        departure.valueProperty().addListener((obs, o, n) -> datesEdited());
        Button search = Ui.button("Check availability", "browse-search", false, this::refreshData);
        search.getStyleClass().add("pill-primary");

        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox searchBar = new HBox(field("Room type", type), divider(), field("Check-in", arrival),
                divider(), field("Check-out", departure), grow, withShine(search));
        searchBar.getStyleClass().add("search-bar");
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setMaxWidth(1060);
        VBox searchWrap = new VBox(searchBar);
        searchWrap.setAlignment(Pos.CENTER);
        VBox.setMargin(searchWrap, new Insets(40, 48, 0, 48));

        feedback.setId("browse-feedback");
        feedback.setWrapText(true);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.visibleProperty().bind(feedback.textProperty().isNotEmpty());
        feedback.setMaxWidth(1060);
        VBox.setMargin(feedback, new Insets(14, 60, 0, 60));

        // ================= Room types =================
        Node typesHeader = headline("Our rooms.", " Find the one that fits your stay.");
        VBox.setMargin(typesHeader, new Insets(72, 48, 0, 48));
        typeTiles.getStyleClass().add("type-tiles");
        VBox.setMargin(typeTiles, new Insets(26, 48, 0, 48));

        cards.setId("home-cards");
        VBox.setMargin(cards, new Insets(26, 48, 0, 48));

        // ================= Discover =================
        Node discover = discoverSection();
        VBox.setMargin(discover, new Insets(72, 48, 0, 48));

        // ================= Footer =================
        Label footerText = new Label("Senior Developers  ·  CSIT228  ·  Hotel Management System");
        footerText.getStyleClass().add("home-footer-text");
        HBox footer = new HBox(footerText);
        footer.getStyleClass().add("home-footer");
        footer.setAlignment(Pos.CENTER);
        VBox.setMargin(footer, new Insets(72, 0, 0, 0));

        setAlignment(Pos.TOP_CENTER);
        getChildren().addAll(iconRow, introWrap, stageWrap, searchWrap, feedback, typesHeader, typeTiles, cards, discover, footer);
        refreshData();

        // ---------- Animations ----------
        List<Node> heroItems = List.of(eyebrow, brandLine, title, sub, heroButtons);
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                playHeroEntrance(heroItems, infoStrip);
                javafx.application.Platform.runLater(() -> {
                    attachScroller();
                    checkReveals();
                });
            } else {
                detachScroller();
            }
        });
        for (Node n : List.of(searchWrap, typesHeader, typeTiles, cards, discover)) reveal(n);
        localToSceneTransformProperty().addListener((obs, o, n) -> checkReveals());
        heightProperty().addListener((obs, o, n) -> checkReveals());
        anchorNode = typesHeader;
    }

    // =================================================================
    // Building blocks
    // =================================================================

    /** Apple-style two-tone headline: bold first part, softer second part. */
    private static Node headline(String strong, String soft) {
        Text a = new Text(strong);
        a.getStyleClass().add("headline-strong");
        Text b = new Text(soft);
        b.getStyleClass().add("headline-soft");
        TextFlow flow = new TextFlow(a, b);
        flow.getStyleClass().add("headline");
        flow.setMaxWidth(1060);
        VBox wrap = new VBox(flow);
        wrap.setMaxWidth(1060);
        return wrap;
    }

    private static final String ICON_GRID = "M3,3 h8 v8 h-8 Z M13,3 h8 v8 h-8 Z M3,13 h8 v8 h-8 Z M13,13 h8 v8 h-8 Z";
    private static final String ICON_BED = "M2,6 h2 v7 h7 V9 h8 a3,3 0 0,1 3,3 v7 h-2 v-2 H4 v2 H2 Z M5,10.5 a2,2 0 1,0 4,0 a2,2 0 1,0 -4,0 Z";
    private static final String ICON_BED2 = "M1,6 h2 v7 h18 V11 a2,2 0 0,0 -2,-2 H5 V6 H1 Z M1,13 h22 v6 h-2 v-2 H3 v2 H1 Z "
            + "M6,10 h5 v2.5 h-5 Z M13,10 h5 v2.5 h-5 Z";
    private static final String ICON_STAR = "M12,2 l2.9,6.3 6.9,0.7 -5.2,4.6 1.5,6.8 L12,16.9 5.9,20.4 7.4,13.6 2.2,9 9.1,8.3 Z";
    private static final String ICON_CROWN = "M3,7 l4.5,4 L12,4 l4.5,7 L21,7 l-2,11 H5 Z M5,19.5 h14 v1.5 H5 Z";
    private static final String ICON_CALENDAR = "M4,5 h16 a1,1 0 0,1 1,1 v14 a1,1 0 0,1 -1,1 H4 a1,1 0 0,1 -1,-1 V6 a1,1 0 0,1 1,-1 Z "
            + "M5,10 v9 h14 v-9 Z M7,2 h2 v5 h-2 Z M15,2 h2 v5 h-2 Z M7,12 h3 v3 h-3 Z";
    private static final String ICON_TICKET = "M3,6 h18 v4 a2,2 0 0,0 0,4 v4 H3 v-4 a2,2 0 0,0 0,-4 Z M14,7 v1.5 h1 V7 Z M14,11 v2 h1 v-2 Z M14,15.5 V17 h1 v-1.5 Z";

    /** One icon + label in the icon row under the top bar. */
    private static VBox navIcon(String svg, String label, String id, Runnable action) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.setFillRule(javafx.scene.shape.FillRule.EVEN_ODD);
        icon.getStyleClass().add("nav-icon");
        icon.setScaleX(1.15);
        icon.setScaleY(1.15);
        StackPane iconBox = new StackPane(new javafx.scene.Group(icon));
        iconBox.setMinSize(40, 34);
        iconBox.setPrefSize(40, 34);
        Label text = new Label(label);
        text.getStyleClass().add("nav-icon-label");
        VBox item = new VBox(4, iconBox, text);
        item.setAlignment(Pos.CENTER);
        item.setId(id);
        item.getStyleClass().add("nav-icon-item");
        item.setOnMouseClicked(e -> action.run());
        TranslateTransition up = new TranslateTransition(Duration.millis(180), iconBox);
        item.setOnMouseEntered(e -> { up.stop(); up.setToY(-3); up.playFromStart(); });
        item.setOnMouseExited(e -> { up.stop(); up.setToY(0); up.playFromStart(); });
        return item;
    }

    private Node cardsAnchor() { return anchorNode; }

    private void filterAndScroll(String typeName) {
        if (type.getItems().contains(typeName)) type.setValue(typeName);
        scrollTo(cardsAnchor());
    }

    /** Smoothly scroll the page so {@code target} sits near the top. */
    private void scrollTo(Node target) {
        if (scroller == null || target == null || scroller.getViewportBounds() == null) return;
        double extra = getHeight() - scroller.getViewportBounds().getHeight();
        if (extra <= 0) return;
        double y = target.localToScene(0, 0).getY() - localToScene(0, 0).getY() - 24;
        double to = Math.max(0, Math.min(1, y / extra));
        Timeline glide = new Timeline(new KeyFrame(Duration.millis(700),
                new KeyValue(scroller.vvalueProperty(), to, Interpolator.SPLINE(0.3, 0.1, 0.2, 1))));
        glide.play();
    }

    private static final String ICON_CLOCK =
            "M12,2 A10,10 0 1,1 11.99,2 Z M12,4 A8,8 0 1,0 12.01,4 Z M11,7 h2 v5 l3.5,2 -1,1.7 -4.5,-2.7 Z";
    private static final String ICON_DESK =
            "M3,10 h18 v2 h-1 v8 h-2 v-8 h-12 v8 h-2 v-8 h-1 Z M8,4 h8 v4 h-8 Z";
    private static final String ICON_PHONE =
            "M6.6,10.8 c1.4,2.8 3.8,5.1 6.6,6.6 l2.2,-2.2 c0.3,-0.3 0.7,-0.4 1,-0.2 1.1,0.4 2.3,0.6 3.6,0.6 0.6,0 1,0.4 1,1 V20 c0,0.6 -0.4,1 -1,1 C10.6,21 3,13.4 3,4 c0,-0.6 0.4,-1 1,-1 h3.5 c0.6,0 1,0.4 1,1 0,1.3 0.2,2.5 0.6,3.6 0.1,0.3 0,0.7 -0.2,1 Z";

    private static HBox infoItem(String svg, String heading, String text) {
        SVGPath icon = new SVGPath();
        icon.setContent(svg);
        icon.getStyleClass().add("info-icon");
        icon.setScaleX(0.8);
        icon.setScaleY(0.8);
        StackPane iconBox = new StackPane(new javafx.scene.Group(icon));
        iconBox.getStyleClass().add("info-icon-box");
        iconBox.setMinSize(38, 38);
        iconBox.setMaxSize(38, 38);
        Label h = new Label(heading);
        h.getStyleClass().add("info-heading");
        Label t = new Label(text);
        t.getStyleClass().add("info-text");
        HBox item = new HBox(12, iconBox, new VBox(2, h, t));
        item.setAlignment(Pos.CENTER_LEFT);
        item.getStyleClass().add("info-item");
        return item;
    }

    private static VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("search-label");
        VBox box = new VBox(4, caption, control);
        box.getStyleClass().add("search-field");
        return box;
    }

    private static Region divider() {
        Region line = new Region();
        line.getStyleClass().add("search-divider");
        line.setMinWidth(1);
        line.setPrefWidth(1);
        line.setMaxWidth(1);
        line.setPrefHeight(40);
        return line;
    }

    /** A photo in a rounded frame that zooms slightly when the mouse is over {@code hoverTarget}. */
    private static StackPane photoFrame(String resource, String fallback, double height, double radius, Node hoverTarget) {
        Region pic = new Region();
        pic.getStyleClass().addAll("room-pic", "tone-1");
        URL img = GuestHomePanel.class.getResource(resource);
        if (img == null && fallback != null) img = GuestHomePanel.class.getResource(fallback);
        if (img != null) {
            pic.setStyle("-fx-background-image: url('" + img.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center;"
                    + "-fx-background-repeat: no-repeat; -fx-background-radius: 0;");
        }
        StackPane frame = new StackPane(pic);
        frame.setMinHeight(height);
        frame.setPrefHeight(height);
        frame.setMaxHeight(height);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        clip.widthProperty().bind(frame.widthProperty());
        clip.heightProperty().bind(frame.heightProperty());
        frame.setClip(clip);

        Node target = hoverTarget != null ? hoverTarget : frame;
        ScaleTransition zoom = new ScaleTransition(Duration.millis(600), pic);
        zoom.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        target.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            zoom.stop(); zoom.setToX(1.07); zoom.setToY(1.07); zoom.playFromStart();
        });
        target.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            zoom.stop(); zoom.setToX(1); zoom.setToY(1); zoom.playFromStart();
        });
        return frame;
    }

    private Node discoverSection() {
        Label eyebrow = new Label("Why stay with us");
        eyebrow.getStyleClass().add("section-eyebrow");
        Node title = headline("Calm, clean, ready.", " Settle in the moment you arrive.");
        Label p1 = new Label("Every room is cleaned and checked before you arrive, so you can settle in as soon as you get your key.");
        Label p2 = new Label("Book in a few steps, change your dates before check-in, or ask for extra nights — all from here.");
        for (Label p : List.of(p1, p2)) {
            p.getStyleClass().add("home-body");
            p.setWrapText(true);
            p.setMinHeight(USE_PREF_SIZE);
        }
        Button explore = new Button("Book a room  ›");
        explore.setId("home-explore");
        explore.getStyleClass().add("pill-link");
        explore.setOnAction(e -> main.bookRoom(arrival.getValue(), departure.getValue(), 0));
        VBox text = new VBox(16, eyebrow, title, p1, p2, explore);
        text.setPrefWidth(420);
        text.setMinWidth(300);
        HBox.setHgrow(text, Priority.ALWAYS);

        StackPane a = photoFrame("/hotel-entrance.jpg", "/lobby.jpg", 320, 18, null);
        StackPane b = photoFrame("/hotel-balcony.jpg", "/room.jpg", 320, 18, null);
        for (StackPane p : List.of(a, b)) {
            p.getStyleClass().add("discover-pic");
            p.setPrefWidth(260);
            p.setMinWidth(180);
            HBox.setHgrow(p, Priority.ALWAYS);
        }
        b.setTranslateY(28);   // staggered photos
        HBox pics = new HBox(18, a, b);
        HBox.setHgrow(pics, Priority.ALWAYS);

        HBox section = new HBox(48, text, pics);
        section.getStyleClass().add("discover-panel");
        section.setAlignment(Pos.CENTER_LEFT);
        section.setMaxWidth(1060);
        VBox wrap = new VBox(section);
        wrap.setAlignment(Pos.CENTER);
        return wrap;
    }

    // =================================================================
    // Data
    // =================================================================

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

    /** One tile per room type: name, short description, lowest nightly rate. Click to filter. */
    private void refreshTypeTiles() {
        Map<String, Double> from = new LinkedHashMap<>();
        for (HotelData.Room r : HotelData.rooms) from.merge(r.type, r.rate, Math::min);
        typeTiles.getChildren().clear();
        String selected = type.getValue();
        for (Map.Entry<String, Double> entry : from.entrySet()) {
            String typeName = entry.getKey();
            Label name = new Label(typeName);
            name.getStyleClass().add("type-name");
            Label text = new Label(TYPE_TEXT.getOrDefault(typeName, "A comfortable room for your stay."));
            text.getStyleClass().add("type-text");
            text.setWrapText(true);
            text.setMinHeight(USE_PREF_SIZE);
            Label price = new Label("From " + Ui.money(entry.getValue()) + " / night");
            price.getStyleClass().add("type-price");
            Region push = new Region();
            VBox.setVgrow(push, Priority.ALWAYS);
            VBox tile = new VBox(8, name, text, push, price);
            tile.getStyleClass().add("type-tile");
            if (typeName.equals(selected)) tile.getStyleClass().add("selected");
            tile.setId("type-" + typeName.toLowerCase().replace(' ', '-'));
            tile.setPrefWidth(250);
            tile.setMinHeight(170);
            tile.setOnMouseClicked(ev -> type.setValue(typeName.equals(type.getValue()) ? ANY : typeName));
            addHoverLift(tile, 1.03);
            addGlow(tile);
            typeTiles.getChildren().add(tile);
        }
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

    private boolean settingDates;

    /** Dates typed here also go to Book a Room. */
    private void datesEdited() {
        if (settingDates) return;
        refreshData();
        main.shareDates(this, arrival.getValue(), departure.getValue());
    }

    /** Set both dates at once (from Book a Room). */
    public void setDates(LocalDate in, LocalDate out) {
        if (java.util.Objects.equals(in, arrival.getValue()) && java.util.Objects.equals(out, departure.getValue())) return;
        settingDates = true;
        try {
            arrival.setValue(in);
            departure.setValue(out);
        } finally {
            settingDates = false;
        }
        if (getScene() != null) refreshData();   // hidden: it refreshes when you open Rooms
    }

    /** What the room cards depend on; when it hasn't changed, the cards aren't rebuilt. */
    private String lastView = "";

    private String viewSignature() {
        StringBuilder sb = new StringBuilder();
        sb.append(arrival.getValue()).append('|').append(departure.getValue()).append('|').append(type.getValue())
                .append('|').append(LocalDate.now()).append('|');
        for (HotelData.Room r : HotelData.rooms) sb.append(r.number).append(r.status).append(r.rate).append(',');
        for (HotelData.Reservation r : HotelData.reservations) {
            sb.append(r.id).append(r.status).append(r.roomNumber).append(r.checkIn).append(r.checkOut).append(';');
        }
        return sb.toString();
    }

    public void refreshData() {
        String sig = viewSignature();
        if (sig.equals(lastView) && !cards.getChildren().isEmpty()) return;   // nothing changed: keep the cards
        lastView = sig;
        syncTypes();
        refreshTypeTiles();
        LocalDate checkIn = arrival.getValue();
        LocalDate checkOut = departure.getValue();
        feedback.getStyleClass().setAll("home-feedback");
        feedback.setText("");

        ArrayList<HotelData.Room> list;
        long nights = 0;
        if (checkIn != null && checkOut != null && !checkOut.isAfter(checkIn)) {
            feedback.getStyleClass().setAll("home-feedback", "error");
            feedback.setText("Check-out must be after check-in.");
            list = currentView();
        } else if (checkIn != null && checkOut != null && checkIn.isBefore(LocalDate.now())) {
            feedback.getStyleClass().setAll("home-feedback", "error");
            feedback.setText("Check-in cannot be in the past.");
            list = currentView();
        } else if (checkIn != null && checkOut != null) {
            list = new ArrayList<>();
            for (HotelData.Room r : HotelData.getAvailableRooms(checkIn, checkOut)) {
                list.add(new HotelData.Room(r.number, r.type, r.rate, "Available"));
            }
            nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        } else {
            list = currentView();
        }

        String wanted = type.getValue();
        if (wanted != null && !wanted.equals(ANY)) list.removeIf(r -> !r.type.equals(wanted));

        cards.getChildren().clear();
        int index = 0;
        for (HotelData.Room r : list) {
            VBox roomCard = card(r, nights);
            cards.getChildren().add(roomCard);
            popIn(roomCard, index++);
        }
        if (list.isEmpty() && feedback.getText().isEmpty()) {
            feedback.setText(nights > 0
                    ? "No rooms are available for those dates. Try different dates."
                    : "No rooms match your search.");
        }
    }

    private VBox card(HotelData.Room r, long nights) {
        VBox roomCard = new VBox();
        // Photo: resources/room-<number>.jpg if present (e.g. room-104.jpg), otherwise the room type's photo.
        String typePhoto = "/room-" + r.type.toLowerCase().replace(' ', '-') + ".jpg";
        String ownPhoto = "/room-" + r.number + ".jpg";
        boolean hasOwn = GuestHomePanel.class.getResource(ownPhoto) != null;
        StackPane photo = photoFrame(hasOwn ? ownPhoto : typePhoto, "/room.jpg", 190, 16, roomCard);
        Label statusChip = new Label(r.status);
        statusChip.getStyleClass().addAll("chip", r.status.equals("Available") ? "chip-green" : "chip-amber");
        photo.getChildren().add(statusChip);
        StackPane.setAlignment(statusChip, Pos.TOP_LEFT);
        StackPane.setMargin(statusChip, new Insets(12));

        Label kind = new Label(r.type);
        kind.getStyleClass().add("room-kind");
        Label name = new Label("Room " + r.number);
        name.getStyleClass().add("room-name");
        Label where = new Label(r.location());
        where.setGraphic(RoomDetailsDrawer.icon(RoomDetailsDrawer.ICON_BUILDING, "location-icon", 0.6));
        where.setGraphicTextGap(6);
        where.getStyleClass().add("room-location");
        where.setId("room-location-" + r.number);
        String about = TYPE_TEXT.getOrDefault(r.type, "A comfortable room for your stay.");
        Label detail = new Label(nights > 0
                ? nights + (nights == 1 ? " night" : " nights") + " \u00b7 " + Ui.money(r.rate * nights) + " total"
                : about);
        detail.getStyleClass().add("room-detail");
        detail.setWrapText(true);
        detail.setMinHeight(USE_PREF_SIZE);

        // Perks preview: a few icons plus a button that opens the full list.
        List<String> perks = r.perks();
        HBox perkIcons = new HBox(6);
        perkIcons.setAlignment(Pos.CENTER_LEFT);
        for (String perk : perks.subList(Math.max(0, perks.size() - 4), perks.size())) {
            StackPane chip = new StackPane(RoomDetailsDrawer.icon(RoomDetailsDrawer.PERK_ICONS.get(perk), "perk-icon", 0.6));
            chip.getStyleClass().add("perk-chip");
            chip.setMinSize(28, 28);
            chip.setMaxSize(28, 28);
            Tooltip.install(chip, new Tooltip(perk));
            perkIcons.getChildren().add(chip);
        }
        Region perkGap = new Region();
        HBox.setHgrow(perkGap, Priority.ALWAYS);
        Button included = new Button("What's included \u203a");
        included.setId("perks-room-" + r.number);
        included.getStyleClass().add("perks-button");
        included.setOnAction(e -> main.showRoomDetails(r, arrival.getValue(), departure.getValue()));
        HBox perkRow = new HBox(perkIcons, perkGap, included);
        perkRow.setAlignment(Pos.CENTER_LEFT);
        perkRow.getStyleClass().add("perk-preview");

        Label price = new Label(Ui.money(r.rate));
        price.getStyleClass().add("room-price");
        Label perNight = new Label(" / night");
        perNight.getStyleClass().add("room-per");
        HBox priceBox = new HBox(price, perNight);
        priceBox.setAlignment(Pos.BASELINE_LEFT);
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        Button book = new Button("Book");
        book.getStyleClass().add("pill-primary-small");
        book.setId("book-room-" + r.number);
        boolean closed = r.status.equalsIgnoreCase("Maintenance") || r.status.equalsIgnoreCase("Unavailable");
        boolean bookedNow = !closed && !r.status.equals("Available");
        Label freeFrom = null;
        if (closed) {
            book.setDisable(true);
            book.setOnAction(e -> { });
        } else if (bookedNow) {
            // Reserved or occupied now: it can still be booked in advance, from the first free night.
            LocalDate free = HotelData.nextFreeDate(r.number, LocalDate.now());
            java.time.format.DateTimeFormatter shortDay = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", java.util.Locale.ENGLISH);
            book.setText("Book from " + free.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)));
            book.getStyleClass().add("book-later");
            book.setTooltip(new javafx.scene.control.Tooltip("Booked until " + free.format(shortDay) + ". Book your stay from that day."));
            freeFrom = new Label("Booked until " + free.format(shortDay) + "  \u00b7  free from then");
            freeFrom.getStyleClass().add("room-free-from");
            freeFrom.setId("room-free-from-" + r.number);
            book.setOnAction(e -> {
                LocalDate in = arrival.getValue() != null && !arrival.getValue().isBefore(free) ? arrival.getValue() : free;
                long stay = arrival.getValue() != null && departure.getValue() != null && departure.getValue().isAfter(arrival.getValue())
                        ? ChronoUnit.DAYS.between(arrival.getValue(), departure.getValue()) : 1;
                main.bookRoom(in, in.plusDays(stay), r.number);
            });
        } else {
            book.setOnAction(e -> main.bookRoom(arrival.getValue(), departure.getValue(), r.number));
        }
        HBox footer = new HBox(priceBox, grow, book);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(6, kind, name, where, detail, perkRow, footer);
        if (freeFrom != null) body.getChildren().add(3, freeFrom);
        VBox.setMargin(perkRow, new Insets(8, 0, 0, 0));
        VBox.setMargin(footer, new Insets(10, 0, 0, 0));
        body.setPadding(new Insets(16, 8, 8, 8));

        roomCard.getChildren().addAll(photo, body);
        roomCard.getStyleClass().add("room-tile");
        roomCard.setPrefWidth(330);
        roomCard.setMinWidth(280);
        addHoverLift(roomCard, 1.025);
        addHoverLift(book, 1.06);
        addGlow(roomCard);
        return roomCard;
    }

    // =================================================================
    // Effects
    // =================================================================

    /** Hero text rises in line by line; the info strip slides up. */
    private static void playHeroEntrance(List<Node> items, Node strip) {
        ParallelTransition all = new ParallelTransition();
        double delay = 0.1;
        for (Node n : items) {
            all.getChildren().add(riseIn(n, delay, 30));
            delay += 0.14;
        }
        all.getChildren().add(riseIn(strip, 0.55, 60));
        all.play();
    }

    private static Animation riseIn(Node n, double delaySeconds, double distance) {
        n.setOpacity(0);
        n.setTranslateY(distance);
        FadeTransition fade = new FadeTransition(Duration.millis(700), n);
        fade.setToValue(1);
        TranslateTransition move = new TranslateTransition(Duration.millis(800), n);
        move.setToY(0);
        move.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        ParallelTransition both = new ParallelTransition(fade, move);
        both.setDelay(Duration.seconds(delaySeconds));
        return both;
    }

    private static void popIn(Node n, int index) {
        n.setOpacity(0);
        n.setScaleX(0.94);
        n.setScaleY(0.94);
        FadeTransition fade = new FadeTransition(Duration.millis(450), n);
        fade.setToValue(1);
        ScaleTransition grow = new ScaleTransition(Duration.millis(500), n);
        grow.setToX(1);
        grow.setToY(1);
        grow.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        ParallelTransition both = new ParallelTransition(fade, grow);
        both.setDelay(Duration.millis(60L * Math.min(index, 8)));
        both.play();
    }

    /** Hide a section until it scrolls into view, then let it rise in. */
    private void reveal(Node n) {
        n.setOpacity(0);
        n.setTranslateY(40);
        pendingReveals.add(n);
    }

    private void checkReveals() {
        if (pendingReveals.isEmpty() || getScene() == null) return;
        double bottom = getScene().getHeight() - 30;
        for (Node n : List.copyOf(pendingReveals)) {
            Bounds b = n.localToScene(n.getBoundsInLocal());
            if (b.getHeight() > 0 && b.getMinY() < bottom) {
                pendingReveals.remove(n);
                riseIn(n, 0.05, 40).play();
            }
        }
    }

    /** Parallax: the banner photo moves slower than the page, and the hero text fades as you scroll. */
    private void attachScroller() {
        detachScroller();
        Parent p = getParent();
        while (p != null && !(p instanceof ScrollPane)) p = p.getParent();
        if (p instanceof ScrollPane sp) {
            scroller = sp;
            scroller.vvalueProperty().addListener(scrollListener);
            onScroll();
        }
    }

    private void detachScroller() {
        if (scroller != null) scroller.vvalueProperty().removeListener(scrollListener);
        scroller = null;
    }

    private void onScroll() {
        if (scroller == null || scroller.getViewportBounds() == null) return;
        double extra = Math.max(0, getHeight() - scroller.getViewportBounds().getHeight());
        double offset = scroller.getVvalue() * extra;
        double t = Math.min(1, offset / 320);
        double eased = 1 - Math.pow(1 - t, 3);
        heroStage.setScaleX(0.93 + 0.07 * eased);
        heroStage.setScaleY(0.93 + 0.07 * eased);
        heroPhoto.setTranslateY(Math.min(offset, 600) * 0.18);
        heroText.setTranslateY(offset * 0.2);
        heroText.setOpacity(Math.max(0, 1 - offset / 340));
    }

    /** Gentle grow on hover. */
    private static void addHoverLift(Node n, double scale) {
        if (n == null) return;
        ScaleTransition lift = new ScaleTransition(Duration.millis(180), n);
        lift.setInterpolator(Interpolator.EASE_OUT);
        lift.setOnFinished(e -> n.setCacheHint(javafx.scene.CacheHint.QUALITY));
        n.setCache(true);   // draw it once as a picture, so scaling it is cheap
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            n.setCacheHint(javafx.scene.CacheHint.SPEED);
            lift.stop(); lift.setToX(scale); lift.setToY(scale); lift.playFromStart();
        });
        n.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            n.setCacheHint(javafx.scene.CacheHint.SPEED);
            lift.stop(); lift.setToX(1); lift.setToY(1); lift.playFromStart();
        });
    }

    /** A soft light that follows the mouse across a tile (moved, not restyled, so it stays smooth). */
    private static void addGlow(Pane tile) {
        Region dot = new Region();
        dot.getStyleClass().add("tile-glow-dot");
        dot.setMouseTransparent(true);
        dot.setManaged(false);
        dot.resize(440, 440);
        Pane layer = new Pane(dot);
        layer.getStyleClass().add("tile-glow");
        layer.setMouseTransparent(true);
        layer.setManaged(false);
        layer.setOpacity(0);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(40);
        clip.setArcHeight(40);
        layer.setClip(clip);
        tile.getChildren().add(layer);
        tile.layoutBoundsProperty().addListener((obs, o, b) -> {
            layer.resizeRelocate(0, 0, b.getWidth(), b.getHeight());
            clip.setWidth(b.getWidth());
            clip.setHeight(b.getHeight());
        });
        FadeTransition fade = new FadeTransition(Duration.millis(220), layer);
        tile.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_MOVED, e -> dot.relocate(e.getX() - 220, e.getY() - 220));
        tile.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, e -> {
            fade.stop(); fade.setToValue(1); fade.playFromStart();
        });
        tile.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, e -> {
            fade.stop(); fade.setToValue(0); fade.playFromStart();
        });
    }

    /** A light sweep that glides across a button every few seconds. */
    private static StackPane withShine(Button button) {
        Region shine = new Region();
        shine.getStyleClass().add("button-shine");
        shine.setMouseTransparent(true);
        shine.setManaged(false);
        StackPane wrap = new StackPane(button, shine);
        wrap.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        wrap.setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(button.widthProperty());
        clip.heightProperty().bind(button.heightProperty());
        clip.arcWidthProperty().bind(button.heightProperty());
        clip.arcHeightProperty().bind(button.heightProperty());
        wrap.setClip(clip);
        wrap.layoutBoundsProperty().addListener((obs, o, b) -> shine.resizeRelocate(0, 0, 46, b.getHeight()));

        TranslateTransition sweep = new TranslateTransition(Duration.millis(1100), shine);
        sweep.setInterpolator(Interpolator.EASE_BOTH);
        PauseTransition rest = new PauseTransition(Duration.seconds(3.2));
        SequentialTransition loop = new SequentialTransition(sweep, rest);
        loop.setCycleCount(Animation.INDEFINITE);
        wrap.sceneProperty().addListener((obs, o, sc) -> {
            if (sc == null) { loop.stop(); return; }
            double w = Math.max(wrap.getWidth(), 200);
            sweep.setFromX(-60);
            sweep.setToX(w + 10);
            shine.setTranslateX(-60);
            loop.playFromStart();
        });
        wrap.widthProperty().addListener((obs, o, w) -> sweep.setToX(w.doubleValue() + 10));
        return wrap;
    }
}
