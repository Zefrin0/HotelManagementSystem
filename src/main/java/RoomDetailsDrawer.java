import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.net.URL;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Side panel that slides in from the right when a customer clicks "What's included" on a room:
 * photo, building and floor, price, and every perk that comes with the stay (pool, breakfast
 * buffet, gym, ...). Perks come from {@link HotelData#perksFor}.
 */
public class RoomDetailsDrawer extends StackPane {
    private static final double WIDTH = 430;

    // ---------- Icons (24 x 24 SVG paths) ----------
    static final String ICON_BUILDING = "M4,21 V3 h10 v4 h6 v14 Z M7,6 h2 v2 H7 Z M11,6 h2 v2 h-2 Z M7,10 h2 v2 H7 Z "
            + "M11,10 h2 v2 h-2 Z M7,14 h2 v2 H7 Z M11,14 h2 v2 h-2 Z M16,11 h2 v2 h-2 Z M16,15 h2 v2 h-2 Z";
    private static final String CLOSE = "M5.3,4 L12,10.7 18.7,4 20,5.3 13.3,12 20,18.7 18.7,20 12,13.3 5.3,20 4,18.7 10.7,12 4,5.3 Z";
    private static final String CLOCK = "M12,2 A10,10 0 1,1 11.99,2 Z M12,4 A8,8 0 1,0 12.01,4 Z M11,7 h2 v5 l3.5,2 -1,1.7 -4.5,-2.7 Z";

    static final Map<String, String> PERK_ICONS = Map.ofEntries(
            Map.entry(HotelData.WIFI, "M12,17 a1.8,1.8 0 1,0 0.01,0 Z M7.8,14.6 l1.4,1.4 a4,4 0 0,1 5.6,0 l1.4,-1.4 a6,6 0 0,0 -8.4,0 Z "
                    + "M4.9,11.7 l1.4,1.4 a8,8 0 0,1 11.4,0 l1.4,-1.4 a10,10 0 0,0 -14.2,0 Z M2,8.8 l1.4,1.4 a12,12 0 0,1 17.2,0 L22,8.8 a14,14 0 0,0 -20,0 Z"),
            Map.entry(HotelData.AIRCON, "M11,2 h2 v20 h-2 Z M2,11 h20 v2 H2 Z M4.9,6.3 l1.4,-1.4 12.8,12.8 -1.4,1.4 Z M4.9,17.7 L17.7,4.9 l1.4,1.4 L6.3,19.1 Z"),
            Map.entry(HotelData.TV, "M3,5 h18 v12 H3 Z M5,7 v8 h14 V7 Z M8,19 h8 v2 H8 Z"),
            Map.entry(HotelData.HOUSEKEEPING, "M12,2 l2,6 6,2 -6,2 -2,6 -2,-6 -6,-2 6,-2 Z M19,15 l1,2.5 2.5,1 -2.5,1 -1,2.5 -1,-2.5 -2.5,-1 2.5,-1 Z"),
            Map.entry(HotelData.POOL, "M8,3 h2 v11 H8 Z M14,3 h2 v11 h-2 Z M8,6 h8 v1.5 H8 Z M8,10 h8 v1.5 H8 Z "
                    + "M2,16 q2,-2 4,0 t4,0 t4,0 t4,0 t4,0 v2 q-2,-2 -4,0 t-4,0 t-4,0 t-4,0 t-4,0 Z "
                    + "M2,20 q2,-2 4,0 t4,0 t4,0 t4,0 t4,0 v2 q-2,-2 -4,0 t-4,0 t-4,0 t-4,0 t-4,0 Z"),
            Map.entry(HotelData.BREAKFAST, "M3,17 h18 v2 H3 Z M4,16 a8,8 0 0,1 16,0 Z M11,5 h2 v3 h-2 Z"),
            Map.entry(HotelData.GYM, "M2,10 h2 v4 H2 Z M5,7 h3 v10 H5 Z M8,11 h8 v2 H8 Z M16,7 h3 v10 h-3 Z M20,10 h2 v4 h-2 Z"),
            Map.entry(HotelData.MINIBAR, "M6,3 h12 l-5,7 v7 h3 v2 H8 v-2 h3 v-7 Z"),
            Map.entry(HotelData.BATHTUB, "M2,11 h20 v2 h-1 l-1,5 H4 l-1,-5 H2 Z M5,5 h4 v2 H7 v4 H5 Z"),
            Map.entry(HotelData.LOUNGE, "M4,9 a2,2 0 0,1 2,-2 h12 a2,2 0 0,1 2,2 v2 a2,2 0 0,0 -2,2 v1 H6 v-1 a2,2 0 0,0 -2,-2 Z "
                    + "M2,12 a1.5,1.5 0 0,1 3,0 v3 h14 v-3 a1.5,1.5 0 0,1 3,0 v6 h-2 v2 h-2 v-2 H6 v2 H4 v-2 H2 Z"),
            Map.entry(HotelData.SPA, "M12,3 C7,7 5,11 7,15 c1.5,3 3.5,4 5,6 c1.5,-2 3.5,-3 5,-6 c2,-4 0,-8 -5,-12 Z"),
            Map.entry(HotelData.LATE_CHECKOUT, CLOCK),
            Map.entry(HotelData.PICKUP, "M5,11 l2,-5 h10 l2,5 h1 a1,1 0 0,1 1,1 v5 h-2 v2 h-3 v-2 H8 v2 H5 v-2 H3 v-5 a1,1 0 0,1 1,-1 Z "
                    + "M7.5,11 h9 l-1.3,-3.5 H8.8 Z M5,14 a1.2,1.2 0 1,0 2.4,0 a1.2,1.2 0 1,0 -2.4,0 Z M16.6,14 a1.2,1.2 0 1,0 2.4,0 a1.2,1.2 0 1,0 -2.4,0 Z"),
            Map.entry(HotelData.CITY_VIEW, "M3,21 V9 h5 v12 Z M9,21 V3 h6 v18 Z M16,21 V12 h5 v9 Z"),
            Map.entry(HotelData.GARDEN_VIEW, "M12,2 a6,6 0 0,1 6,6 a5,5 0 0,1 -5,5 v8 h-2 v-8 a5,5 0 0,1 -5,-5 a6,6 0 0,1 6,-6 Z"),
            Map.entry(HotelData.PARKING, "M4,3 h16 v18 H4 Z M9,7 v10 h2 v-3 h2.5 a3.5,3.5 0 0,0 0,-7 Z M11,9 h2.5 a1.5,1.5 0 0,1 0,3 H11 Z"));

    /** A small perk/feature icon, coloured by CSS class {@code styleClass}. */
    static Node icon(String svg, String styleClass, double scale) {
        SVGPath p = new SVGPath();
        p.setContent(svg == null ? CLOCK : svg);
        p.setFillRule(FillRule.EVEN_ODD);
        p.getStyleClass().add(styleClass);
        p.setScaleX(scale);
        p.setScaleY(scale);
        return new Group(p);
    }

    /** resources/room-<number>.jpg if present, otherwise the room type's photo, otherwise room.jpg. */
    static URL photoFor(HotelData.Room room) {
        URL url = RoomDetailsDrawer.class.getResource("/room-" + room.number + ".jpg");
        if (url == null) url = RoomDetailsDrawer.class.getResource("/room-" + room.type.toLowerCase().replace(' ', '-') + ".jpg");
        if (url == null) url = RoomDetailsDrawer.class.getResource("/room.jpg");
        return url;
    }

    private final Main main;
    private final Region backdrop = new Region();
    private final VBox panel = new VBox();
    private boolean open;

    public RoomDetailsDrawer(Main main) {
        this.main = main;
        getStyleClass().add("room-drawer");
        setPickOnBounds(false);
        setVisible(false);

        backdrop.getStyleClass().add("drawer-backdrop");
        backdrop.setOnMouseClicked(e -> close());

        panel.getStyleClass().add("drawer-panel");
        panel.setPrefWidth(WIDTH);
        panel.setMaxWidth(WIDTH);
        panel.setMinWidth(WIDTH);
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        panel.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) close(); });

        getChildren().addAll(backdrop, panel);
    }

    // =================================================================
    // Open / close
    // =================================================================

    public void show(HotelData.Room room, LocalDate checkIn, LocalDate checkOut) {
        build(room, checkIn, checkOut);
        setVisible(true);
        setPickOnBounds(true);
        open = true;
        backdrop.setOpacity(0);
        panel.setTranslateX(WIDTH + 40);
        Interpolator ease = Interpolator.SPLINE(0.2, 0.9, 0.2, 1);
        new Timeline(new KeyFrame(Duration.millis(420),
                new KeyValue(backdrop.opacityProperty(), 1, ease),
                new KeyValue(panel.translateXProperty(), 0, ease))).play();
        panel.requestFocus();
    }

    public void close() {
        if (!open) return;
        open = false;
        Timeline hide = new Timeline(new KeyFrame(Duration.millis(260),
                new KeyValue(backdrop.opacityProperty(), 0, Interpolator.EASE_IN),
                new KeyValue(panel.translateXProperty(), WIDTH + 40, Interpolator.EASE_IN)));
        hide.setOnFinished(e -> {
            setVisible(false);
            setPickOnBounds(false);
        });
        hide.play();
    }

    // =================================================================
    // Content
    // =================================================================

    private void build(HotelData.Room room, LocalDate checkIn, LocalDate checkOut) {
        // ---- Photo with close button ----
        Region pic = new Region();
        URL url = photoFor(room);
        if (url != null) {
            pic.setStyle("-fx-background-image: url('" + url.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center; -fx-background-repeat: no-repeat;");
        }
        pic.getStyleClass().add("drawer-photo");
        Button close = new Button();
        close.setGraphic(icon(CLOSE, "drawer-close-icon", 0.7));
        close.getStyleClass().add("drawer-close");
        close.setId("drawer-close");
        close.setMinSize(36, 36);
        close.setMaxSize(36, 36);
        close.setOnAction(e -> close());
        StackPane photo = new StackPane(pic, close);
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        StackPane.setMargin(close, new Insets(14));
        photo.setMinHeight(230);
        photo.setPrefHeight(230);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(photo.widthProperty());
        clip.heightProperty().bind(photo.heightProperty());
        photo.setClip(clip);
        ScaleTransition settle = new ScaleTransition(Duration.millis(1400), pic);
        settle.setFromX(1.12);
        settle.setFromY(1.12);
        settle.setToX(1);
        settle.setToY(1);
        settle.setInterpolator(Interpolator.SPLINE(0.2, 0.8, 0.2, 1));
        settle.play();

        // ---- Title block ----
        Label kind = new Label(room.type + " room");
        kind.getStyleClass().add("room-kind");
        Label name = new Label("Room " + room.number);
        name.getStyleClass().add("drawer-title");
        Label where = new Label(room.location());
        where.setGraphic(icon(ICON_BUILDING, "location-icon", 0.62));
        where.setGraphicTextGap(6);
        where.getStyleClass().add("room-location");
        Label price = new Label(Ui.money(room.rate));
        price.getStyleClass().add("room-price");
        Label per = new Label(" / night");
        per.getStyleClass().add("room-per");
        HBox priceRow = new HBox(price, per);
        priceRow.setAlignment(Pos.BASELINE_LEFT);
        VBox titleBox = new VBox(4, kind, name, where, priceRow);
        VBox.setMargin(priceRow, new Insets(6, 0, 0, 0));

        // ---- Perks ----
        List<String> perks = room.perks();
        Label perksTitle = new Label("What's included");
        perksTitle.getStyleClass().add("drawer-section");
        Label perksCount = new Label(perks.size() + " perks with every stay in this room");
        perksCount.getStyleClass().add("drawer-hint");
        VBox perkList = new VBox(4);
        int i = 0;
        for (String perk : perks) {
            Node row = perkRow(perk);
            perkList.getChildren().add(row);
            row.setOpacity(0);
            row.setTranslateX(24);
            FadeTransition f = new FadeTransition(Duration.millis(350), row);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(420), row);
            t.setToX(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
            ParallelTransition both = new ParallelTransition(f, t);
            both.setDelay(Duration.millis(220 + 45L * i++));
            both.play();
        }

        // ---- Good to know ----
        Label knowTitle = new Label("Good to know");
        knowTitle.getStyleClass().add("drawer-section");
        Label know = new Label("Check-in from 2:00 PM · Check-out until 12:00 PM\n"
                + "Change or cancel any time before check-in from “History”.");
        know.getStyleClass().add("drawer-hint");
        know.setWrapText(true);
        know.setMinHeight(Region.USE_PREF_SIZE);

        VBox body = new VBox(14, titleBox, separator(), perksTitle, perksCount, perkList, separator(), knowTitle, know);
        body.setPadding(new Insets(20, 24, 24, 24));
        VBox content = new VBox(photo, body);

        ScrollPane scroll = new ScrollPane(content);
        SmoothScroll.apply(scroll);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("drawer-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        // ---- Sticky footer with Book button ----
        Label total = new Label();
        total.getStyleClass().add("drawer-hint");
        if (checkIn != null && checkOut != null && checkOut.isAfter(checkIn)) {
            long nights = java.time.temporal.ChronoUnit.DAYS.between(checkIn, checkOut);
            total.setText(nights + (nights == 1 ? " night · " : " nights · ") + Ui.money(room.rate * nights) + " total");
        } else {
            total.setText("Choose your dates on the next step");
        }
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        Button book = new Button("Book this room");
        book.getStyleClass().add("pill-primary");
        book.setId("drawer-book");
        book.setDisable(!room.status.equals("Available"));
        book.setOnAction(e -> {
            close();
            main.bookRoom(checkIn, checkOut, room.number);
        });
        HBox footer = new HBox(12, total, grow, book);
        footer.getStyleClass().add("drawer-footer");
        footer.setAlignment(Pos.CENTER_LEFT);

        panel.getChildren().setAll(scroll, footer);
    }

    private static Node perkRow(String perk) {
        StackPane iconBox = new StackPane(icon(PERK_ICONS.get(perk), "perk-icon", 0.85));
        iconBox.getStyleClass().add("perk-icon-box");
        iconBox.setMinSize(40, 40);
        iconBox.setMaxSize(40, 40);
        Label title = new Label(perk);
        title.getStyleClass().add("perk-title");
        Label detail = new Label(HotelData.perkDetail(perk));
        detail.getStyleClass().add("perk-detail");
        detail.setWrapText(true);
        detail.setMinHeight(Region.USE_PREF_SIZE);
        VBox text = new VBox(1, title, detail);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(12, iconBox, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("perk-row");
        return row;
    }

    private static Region separator() {
        Region line = new Region();
        line.getStyleClass().add("drawer-line");
        line.setMinHeight(1);
        line.setPrefHeight(1);
        return line;
    }
}
