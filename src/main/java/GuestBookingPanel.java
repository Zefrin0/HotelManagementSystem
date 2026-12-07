import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Book a Room, Apple-style: three numbered steps on the left (dates, room, your details) and a
 * live summary on the right that shows the chosen room, where it is, what's included, and the
 * price. After booking, the page turns into a receipt that can be saved or printed.
 */
public class GuestBookingPanel extends VBox {
    private final Main main;
    private final DatePicker arrival = new DatePicker();
    private final DatePicker departure = new DatePicker();
    private final ComboBox<HotelData.Room> room = new ComboBox<>();
    private final TextField name = new TextField();
    private final TextField email = new TextField();
    private final TextField phone = new TextField();
    private final CheckBox consent = new CheckBox("I agree to share my contact details with the hotel.");
    private final Label feedback = new Label();
    private final VBox summary = new VBox();
    private final VBox details = new VBox(12);
    private final Label heroEyebrow = new Label();
    private final Label heroTitle = new Label();
    private final Label heroSub = new Label();
    private final VBox heroText = new VBox(4, heroEyebrow, heroTitle, heroSub);
    private final Button book = new Button("Request booking");
    private final StackPane stack = new StackPane();
    private final FlowPane roomTiles = new FlowPane(10, 10);
    private final Label roomCount = new Label();
    private final TextArea requestsText = new TextArea();
    private final FlowPane requestChips = new FlowPane(6, 6);
    private String typeFilter = "All";
    /** The room the guest picked (on Rooms or here). Kept while dates change, and saved for next time. */
    private int chosenRoom = 0;
    private Node step2Node;
    private final java.util.List<FlowPane> filterRows = new java.util.ArrayList<>();
    private boolean settingDates;
    private String buildingFilter = "Any building";
    private final Node formView;

    /** Pre-fill dates and room when a guest picks a room on the home page. */
    public void prefill(LocalDate in, LocalDate out, int roomNumber) {
        showForm();
        if (roomNumber > 0) chosenRoom = roomNumber;
        boolean datesOk = in != null && out != null && out.isAfter(in) && !in.isBefore(LocalDate.now());
        if (datesOk) setDates(in, out);
        datesChanged();
        saveDraft();
        if (roomNumber > 0 && room.getValue() != null && room.getValue().number == roomNumber) {
            lightUpChips(room.getValue());
            main.sideNote("Room " + roomNumber + " is added to step 2." + (datesOk ? "" : " Choose your dates in step 1 to book it."));
            javafx.application.Platform.runLater(() -> javafx.application.Platform.runLater(this::scrollToRoom));
        } else if (roomNumber <= 0 && !datesOk) {
            main.sideNote("Let's start with your dates!");
        }
    }

    /** Select the type and building chips of the added room (e.g. Single + Garden Wing). */
    private void lightUpChips(HotelData.Room r) {
        typeFilter = r.type;
        buildingFilter = r.building();
        for (FlowPane row : filterRows) {
            for (Node n : row.getChildren()) {
                if (!(n instanceof ToggleButton chip)) continue;
                boolean match = chip.getText().equals(r.type) || chip.getText().equals(r.building());
                chip.setSelected(match);
            }
        }
        rebuildTiles();
    }

    /** Scroll so step 2 is in view, and give the chosen tile a little pulse. */
    private void scrollToRoom() {
        if (step2Node == null) return;
        Node p = step2Node.getParent();
        while (p != null && !(p instanceof ScrollPane)) p = p.getParent();
        if (p instanceof ScrollPane scroll && scroll.getContent() != null) {
            double contentH = scroll.getContent().getBoundsInLocal().getHeight();
            double viewH = scroll.getViewportBounds().getHeight();
            javafx.geometry.Bounds b = scroll.getContent().sceneToLocal(step2Node.localToScene(step2Node.getBoundsInLocal()));
            if (contentH > viewH && b != null) {
                double target = Math.max(0, Math.min(1, (b.getMinY() - 20) / (contentH - viewH)));
                Timeline glide = new Timeline(new KeyFrame(Duration.millis(450),
                        new KeyValue(scroll.vvalueProperty(), target, Interpolator.EASE_BOTH)));
                glide.play();
            }
        }
        for (Node n : roomTiles.getChildren()) {
            if (n.getStyleClass().contains("selected")) {
                ScaleTransition pulse = new ScaleTransition(Duration.millis(220), n);
                pulse.setFromX(1);
                pulse.setFromY(1);
                pulse.setToX(1.04);
                pulse.setToY(1.04);
                pulse.setAutoReverse(true);
                pulse.setCycleCount(2);
                pulse.setDelay(Duration.millis(350));
                pulse.play();
            }
        }
    }

    /** Set both dates at once (used by the Rooms page so both pages show the same dates). */
    public void setDates(LocalDate in, LocalDate out) {
        if (java.util.Objects.equals(in, arrival.getValue()) && java.util.Objects.equals(out, departure.getValue())) return;
        settingDates = true;
        try {
            arrival.setValue(in);
            departure.setValue(out);
        } finally {
            settingDates = false;
        }
        datesChanged();
    }

    /** The saved room choice (0 = none). */
    public int chosenRoom() {
        return chosenRoom;
    }

    // ---------- Saved choice (dates + room), kept per account until the booking is sent ----------

    private java.util.prefs.Preferences draftNode() {
        if (Boolean.getBoolean("hotel.noPersist")) return null;
        String user = main.getSignedInUser();
        if (user == null || user.isBlank()) return null;
        return java.util.prefs.Preferences.userRoot().node("hotel-management-system").node("draft").node(user);
    }

    private void saveDraft() {
        java.util.prefs.Preferences node = draftNode();
        if (node == null) return;
        node.put("in", arrival.getValue() == null ? "" : arrival.getValue().toString());
        node.put("out", departure.getValue() == null ? "" : departure.getValue().toString());
        node.putInt("room", chosenRoom);
    }

    private void clearDraft() {
        java.util.prefs.Preferences node = draftNode();
        if (node == null) return;
        try {
            node.clear();
        } catch (java.util.prefs.BackingStoreException ignored) {
            // nothing saved, nothing to clear
        }
    }

    /** Bring back the dates and room the guest picked last time (called after sign-in). */
    public void restoreDraft() {
        java.util.prefs.Preferences node = draftNode();
        if (node == null) return;
        chosenRoom = node.getInt("room", 0);
        try {
            LocalDate in = node.get("in", "").isEmpty() ? null : LocalDate.parse(node.get("in", ""));
            LocalDate out = node.get("out", "").isEmpty() ? null : LocalDate.parse(node.get("out", ""));
            if (in != null && in.isBefore(LocalDate.now())) {   // old dates: keep only the room
                in = null;
                out = null;
            }
            setDates(in, out);
            main.shareDates(this, in, out);
        } catch (Exception ignored) {
            datesChanged();
        }
    }

    private static String describe(HotelData.Room r) {
        return "Room " + r.number + "  ·  " + r.type + "  ·  " + r.location() + "  ·  " + Ui.money(r.rate) + " / night";
    }

    /** A button cell that shows the chosen room, or the given hint when nothing is selected. */
    private static ListCell<HotelData.Room> buttonCell(String hint) {
        return new ListCell<>() {
            @Override protected void updateItem(HotelData.Room r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? hint : describe(r));
            }
        };
    }

    public GuestBookingPanel(Main main) {
        this.main = main;
        getStyleClass().add("apple-page");
        setSpacing(22);

        // ---------- Header ----------
        Text strong = new Text("Book a room.");
        strong.getStyleClass().add("headline-strong");
        Text soft = new Text(" Three quick steps and you're in.");
        soft.getStyleClass().add("headline-soft");
        TextFlow header = new TextFlow(strong, soft);

        // ---------- Step 1: dates ----------
        arrival.setId("booking-arrival");
        departure.setId("booking-departure");
        arrival.setPromptText("Check-in");
        departure.setPromptText("Check-out");
        arrival.setMaxWidth(Double.MAX_VALUE);
        departure.setMaxWidth(Double.MAX_VALUE);
        arrival.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isBefore(LocalDate.now()));
            }
        });
        departure.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                LocalDate earliest = (arrival.getValue() == null ? LocalDate.now() : arrival.getValue()).plusDays(1);
                setDisable(empty || date.isBefore(earliest));
            }
        });
        VBox inBox = labelled("Check-in *", arrival);
        VBox outBox = labelled("Check-out *", departure);
        HBox.setHgrow(inBox, Priority.ALWAYS);
        HBox.setHgrow(outBox, Priority.ALWAYS);
        HBox dates = new HBox(14, inBox, outBox);
        Node step1 = step("1", "When are you staying?", dates);

        // ---------- Step 2: room ----------
        room.setId("booking-room");
        room.setMaxWidth(Double.MAX_VALUE);
        room.setConverter(new StringConverter<>() {
            @Override public String toString(HotelData.Room r) { return r == null ? "" : describe(r); }
            @Override public HotelData.Room fromString(String s) { return null; }
        });
        room.setButtonCell(buttonCell("Choose your dates first"));
        // The combo box keeps the chosen room; customers pick with the tiles below instead.
        room.setVisible(false);
        room.setManaged(false);

        // Tap a type to show only that type; tap it again to show every room.
        FlowPane typeChips = chips(new String[]{"Single", "Double", "Deluxe", "Suite"}, "type-filter", v -> {
            typeFilter = v == null ? "All" : v;
            rebuildTiles();
        }, false);
        // Same for buildings: tap one to filter, tap again to show both.
        FlowPane buildingChips = chips(new String[]{"Garden Wing", "Sky Tower"}, "building-filter", v -> {
            buildingFilter = v == null ? "Any building" : v;
            rebuildTiles();
        }, false);
        roomCount.getStyleClass().add("summary-muted");
        roomCount.setId("room-count");
        roomTiles.setId("room-tiles");
        roomTiles.setPrefWrapLength(560);
        roomTiles.setMaxWidth(580);
        roomTiles.setAlignment(Pos.TOP_LEFT);
        filterRows.add(typeChips);
        filterRows.add(buildingChips);
        VBox picker = new VBox(10, typeChips, buildingChips, roomCount, roomTiles, room);
        Node step2 = step("2", "Choose your room", picker);
        step2Node = step2;

        // ---------- Step 3: details ----------
        name.setId("booking-name");
        email.setId("booking-email");
        phone.setId("booking-phone");
        name.setPromptText("Full name");
        email.setPromptText("For reservation updates from the hotel");
        phone.setPromptText("Optional");
        VBox nameBox = labelled("Full name *", name);
        VBox emailBox = labelled("Email address *", email);
        VBox phoneBox = labelled("Phone", phone);
        HBox.setHgrow(emailBox, Priority.ALWAYS);
        HBox.setHgrow(phoneBox, Priority.ALWAYS);
        HBox contact = new HBox(14, emailBox, phoneBox);
        consent.setId("booking-consent");
        consent.getStyleClass().add("apple-check");
        consent.setWrapText(true);
        Node step3 = step("3", "Your details", new VBox(12, nameBox, contact, consent));

        // ---------- Step 4: special requests (optional) ----------
        for (String option : new String[]{"Early check-in", "Late check-out", "Extra pillows", "Extra bed",
                "Baby crib", "High floor", "Quiet room", "Airport pick-up", "Celebrating something"}) {
            ToggleButton chip = new ToggleButton(option);
            chip.getStyleClass().add("filter-chip");
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setId("request-" + option.toLowerCase().replace(' ', '-'));
            requestChips.getChildren().add(chip);
        }
        requestsText.setId("booking-requests");
        requestsText.setPromptText("Anything else? e.g. arriving around 11 PM, allergic to feathers\u2026");
        requestsText.setWrapText(true);
        requestsText.setPrefRowCount(3);
        requestsText.getStyleClass().add("requests-area");
        Label requestHint = new Label("Optional. The front desk sees these when it approves your booking.");
        requestHint.getStyleClass().add("summary-muted");
        Node step4 = step("4", "Requests", new VBox(10, requestChips, requestsText, requestHint));

        feedback.setId("booking-feedback");
        feedback.setWrapText(true);
        feedback.setMinHeight(USE_PREF_SIZE);
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());

        book.setId("review-booking");
        book.getStyleClass().add("pill-primary");
        book.setMaxWidth(Double.MAX_VALUE);
        book.setOnAction(e -> confirm());

        VBox formCard = new VBox(22, step1, step2, step3, step4, feedback, book);
        formCard.getStyleClass().add("apple-card");
        HBox.setHgrow(formCard, Priority.ALWAYS);

        // "Your stay" card: moving hotel lobby on top with "You're booking Room ..." over it.
        LoginBackground lobby = new LoginBackground("/lobby.jpg", "/login-bg-1.jpg");
        Region lobbyShade = new Region();
        lobbyShade.getStyleClass().add("stay-hero-shade");
        lobbyShade.setMouseTransparent(true);
        heroEyebrow.getStyleClass().add("lobby-eyebrow");
        heroTitle.getStyleClass().add("stay-hero-title");
        heroSub.getStyleClass().add("stay-hero-sub");
        heroTitle.setWrapText(true);
        heroSub.setWrapText(true);
        heroText.setPadding(new Insets(0, 22, 20, 22));
        heroText.setMaxHeight(USE_PREF_SIZE);
        StackPane.setAlignment(heroText, Pos.BOTTOM_LEFT);
        StackPane hero = new StackPane(lobby, lobbyShade, heroText);
        hero.setMinHeight(250);
        hero.setPrefHeight(250);
        hero.setMaxHeight(250);
        Rectangle heroClip = new Rectangle();
        heroClip.setArcWidth(44);
        heroClip.setArcHeight(44);
        heroClip.widthProperty().bind(hero.widthProperty());
        heroClip.heightProperty().bind(hero.heightProperty().add(44));   // round only the top corners
        hero.setClip(heroClip);
        details.setPadding(new Insets(20, 24, 24, 24));
        summary.getChildren().addAll(hero, details);
        summary.getStyleClass().addAll("apple-card", "booking-summary");
        summary.setPrefWidth(400);
        summary.setMinWidth(340);
        summary.setMaxWidth(420);
        summary.setMaxHeight(USE_PREF_SIZE);

        HBox columns = new HBox(24, formCard, summary);
        columns.setAlignment(Pos.TOP_LEFT);
        columns.setFillHeight(false);   // the card is only as tall as its content
        formView = new VBox(22, header, columns);
        stack.getChildren().add(formView);
        getChildren().add(stack);

        // ---------- Live updates ----------
        arrival.valueProperty().addListener((obs, o, n) -> datesChanged());
        departure.valueProperty().addListener((obs, o, n) -> datesChanged());
        room.valueProperty().addListener((obs, o, n) -> {
            if (n != null && n.number != chosenRoom) {
                chosenRoom = n.number;
                saveDraft();
            }
            refreshSummary();
            highlightTiles();
            main.previewBooking(n, arrival.getValue(), departure.getValue());
        });
        refreshSummary();
        rebuildTiles();
    }

    // =================================================================
    // Steps and fields
    // =================================================================

    private static Node step(String number, String title, Node content) {
        Label badge = new Label(number);
        badge.getStyleClass().add("step-badge");
        badge.setMinSize(28, 28);
        badge.setAlignment(Pos.CENTER);
        Label heading = new Label(title);
        heading.getStyleClass().add("step-title");
        HBox top = new HBox(12, badge, heading);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(12, top, content);
        VBox.setMargin(content, new Insets(0, 0, 0, 40));
        return box;
    }

    /** Red "*" next to a field's label, shown only when what was typed is wrong or missing. */
    private final java.util.Map<Node, Label> stars = new java.util.HashMap<>();

    private VBox labelled(String caption, Node control) {
        Label label = new Label(caption.replace(" *", ""));
        label.getStyleClass().add("field-label");
        Label star = new Label("*");
        star.getStyleClass().add("field-star");
        star.setVisible(false);
        stars.put(control, star);
        // Typing or picking again clears the red mark for that field.
        Runnable clear = () -> {
            star.setVisible(false);
            control.getStyleClass().remove("field-wrong");
        };
        if (control instanceof javafx.scene.control.TextInputControl t) t.textProperty().addListener((o, a, b) -> clear.run());
        if (control instanceof DatePicker d) d.valueProperty().addListener((o, a, b) -> clear.run());
        HBox head = new HBox(3, label, star);
        head.setAlignment(Pos.CENTER_LEFT);
        return new VBox(6, head, control);
    }

    /** Show or hide the red "*" and red outline for one field. */
    private void mark(Node control, boolean wrong) {
        Label star = stars.get(control);
        if (star != null) star.setVisible(wrong);
        control.getStyleClass().remove("field-wrong");
        if (wrong) control.getStyleClass().add("field-wrong");
    }

    /** Check every field; mark the wrong ones. Returns true when all are fine. */
    private boolean markFields() {
        boolean nameBad = name.getText() == null || name.getText().isBlank();
        boolean emailBad = !email.getText().trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
        String digits = phone.getText() == null ? "" : phone.getText().replaceAll("[^0-9]", "");
        boolean phoneBad = !phone.getText().isBlank() && (digits.length() < 7 || !phone.getText().matches("[0-9 +()\\-]+"));
        boolean inBad = arrival.getValue() == null || arrival.getValue().isBefore(LocalDate.now());
        boolean outBad = departure.getValue() == null || arrival.getValue() != null && !departure.getValue().isAfter(arrival.getValue());
        boolean consentBad = !consent.isSelected();
        mark(name, nameBad);
        mark(email, emailBad);
        mark(phone, phoneBad);
        mark(arrival, inBad);
        mark(departure, outBad);
        consent.getStyleClass().remove("field-wrong-text");
        if (consentBad) {
            consent.getStyleClass().add("field-wrong-text");
            consent.selectedProperty().addListener((o, a, b) -> consent.getStyleClass().remove("field-wrong-text"));
        }
        return !(nameBad || emailBad || phoneBad || inBad || outBad || consentBad || room.getValue() == null);
    }

    private void datesChanged() {
        if (settingDates) return;   // both dates are being set; run once after
        main.shareDates(this, arrival.getValue(), departure.getValue());
        saveDraft();
        HotelData.Room keep = room.getValue();
        int wanted = keep != null ? keep.number : chosenRoom;
        room.getItems().clear();
        room.setValue(null);
        LocalDate in = arrival.getValue(), out = departure.getValue();
        if (in == null || out == null || !out.isAfter(in)) {
            room.setButtonCell(buttonCell("Choose your dates first"));
            if (wanted > 0) room.setValue(HotelData.findRoom(wanted));   // added from the Rooms page
            refreshSummary();
            rebuildTiles();
            main.previewBooking(null, in, out);
            if (in != null && out == null) main.sideNote("Now pick your check-out date.");
            return;
        }
        room.getItems().setAll(HotelData.getAvailableRooms(in, out));
        room.setButtonCell(buttonCell(room.getItems().isEmpty()
                ? "No rooms available for those dates" : "Select a room"));
        if (wanted > 0) {
            for (HotelData.Room r : room.getItems()) if (r.number == wanted) room.setValue(r);
            if (room.getValue() != null) showChosenTile(room.getValue());
        }
        rebuildTiles();
        if (wanted > 0 && room.getValue() == null) {
            LocalDate free = HotelData.nextFreeDate(wanted, in);
            main.sideNote("Room " + wanted + " is booked on those dates (free from "
                    + free.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", java.util.Locale.ENGLISH))
                    + "). It's still saved; pick other dates or another room.");
        } else if (room.getValue() == null) {
            main.previewBooking(null, in, out);
            main.sideNote(room.getItems().isEmpty()
                    ? "Everything is taken for those dates. Try other dates."
                    : room.getItems().size() + " rooms are free for your dates.");
        }
        refreshSummary();
    }

    // =================================================================
    // Room picker (filter chips + tiles)
    // =================================================================

    /** A row of pill-shaped filter chips; exactly one is selected. */
    /**
     * A row of pill-shaped filter chips. With {@code keepOne}, one chip always stays selected;
     * without it, tapping the selected chip again clears it (and {@code onPick} receives null).
     */
    private static FlowPane chips(String[] values, String idPrefix, java.util.function.Consumer<String> onPick, boolean keepOne) {
        ToggleGroup group = new ToggleGroup();
        FlowPane row = new FlowPane(6, 6);   // wraps to a new line instead of squeezing the chips
        row.setAlignment(Pos.CENTER_LEFT);
        for (String v : values) {
            ToggleButton chip = new ToggleButton(v);
            chip.setToggleGroup(group);
            chip.getStyleClass().add("filter-chip");
            chip.setMinWidth(Region.USE_PREF_SIZE);   // never shorten the text to "..."
            chip.setId(idPrefix + "-" + v.toLowerCase().replace(' ', '-'));
            chip.setOnAction(e -> {
                if (keepOne && !chip.isSelected()) chip.setSelected(true);   // keep one selected
                onPick.accept(chip.isSelected() ? v : null);
            });
            row.getChildren().add(chip);
        }
        if (keepOne) ((ToggleButton) row.getChildren().get(0)).setSelected(true);
        return row;
    }

    /** Show the free rooms that match the filters as small clickable tiles, cheapest first. */
    private void rebuildTiles() {
        roomTiles.getChildren().clear();
        if (room.getItems().isEmpty()) {
            boolean datesReady = arrival.getValue() != null && departure.getValue() != null
                    && departure.getValue().isAfter(arrival.getValue());
            if (!datesReady && room.getValue() != null) {
                // A room added from the Rooms page before any dates: show it here, ready.
                roomCount.setText("Room " + room.getValue().number + " is added. Choose your dates in step 1 to book it.");
                roomTiles.getChildren().add(roomTile(room.getValue()));
                highlightTiles();
                return;
            }
            roomCount.setText(datesReady ? "No rooms are free for those dates. Try other dates."
                    : "Choose your dates first to see the free rooms.");
            return;
        }
        java.util.List<HotelData.Room> shown = new java.util.ArrayList<>();
        for (HotelData.Room r : room.getItems()) {
            if (!typeFilter.equals("All") && !r.type.equals(typeFilter)) continue;
            if (!buildingFilter.equals("Any building") && !r.building().equals(buildingFilter)) continue;
            shown.add(r);
        }
        shown.sort(java.util.Comparator.comparingDouble((HotelData.Room r) -> r.rate).thenComparingInt(r -> r.number));
        roomCount.setText(shown.isEmpty()
                ? "No free rooms match those filters."
                : shown.size() + (shown.size() == 1 ? " room" : " rooms") + " free · tap one to choose it");
        int i = 0;
        for (HotelData.Room r : shown) {
            Node tile = roomTile(r);
            roomTiles.getChildren().add(tile);
            tile.setOpacity(0);
            tile.setScaleX(0.92);
            tile.setScaleY(0.92);
            FadeTransition f = new FadeTransition(Duration.millis(260), tile);
            f.setToValue(1);
            ScaleTransition g = new ScaleTransition(Duration.millis(300), tile);
            g.setToX(1);
            g.setToY(1);
            ParallelTransition both = new ParallelTransition(f, g);
            both.setDelay(Duration.millis(25L * Math.min(i++, 12)));
            both.play();
        }
        highlightTiles();
    }

    /** If the filters would hide the chosen room, clear them so its tile shows as selected. */
    private void showChosenTile(HotelData.Room r) {
        boolean hidden = !typeFilter.equals("All") && !r.type.equals(typeFilter)
                || !buildingFilter.equals("Any building") && !r.building().equals(buildingFilter);
        if (!hidden) return;
        typeFilter = "All";
        buildingFilter = "Any building";
        for (FlowPane row : filterRows) {
            for (Node n : row.getChildren()) if (n instanceof ToggleButton t) t.setSelected(false);
        }
    }

    private Node roomTile(HotelData.Room r) {
        Label number = new Label("Room " + r.number);
        number.getStyleClass().add("tile-room");
        Label kind = new Label(r.type);
        kind.getStyleClass().add("room-kind");
        Label where = new Label(r.building() + " \u00b7 Floor " + r.floor());
        where.getStyleClass().add("tile-where");
        Label price = new Label(Ui.money(r.rate));
        price.getStyleClass().add("tile-price");
        Label per = new Label(" / night");
        per.getStyleClass().add("room-per");
        HBox priceRow = new HBox(price, per);
        priceRow.setAlignment(Pos.BASELINE_LEFT);
        VBox tile = new VBox(2, kind, number, where, priceRow);
        VBox.setMargin(priceRow, new Insets(6, 0, 0, 0));
        tile.getStyleClass().add("room-pick");
        tile.setUserData(r.number);
        tile.setId("pick-room-" + r.number);
        tile.setPrefWidth(172);
        tile.setMinWidth(172);
        tile.setMaxWidth(172);
        tile.setMinHeight(96);
        tile.setPrefHeight(96);
        tile.setMaxHeight(96);
        tile.setOnMouseClicked(e -> room.setValue(r));
        ScaleTransition lift = new ScaleTransition(Duration.millis(160), tile);
        tile.setOnMouseEntered(e -> { lift.stop(); lift.setToX(1.04); lift.setToY(1.04); lift.playFromStart(); });
        tile.setOnMouseExited(e -> { lift.stop(); lift.setToX(1); lift.setToY(1); lift.playFromStart(); });
        return tile;
    }

    private void highlightTiles() {
        HotelData.Room chosen = room.getValue();
        for (Node n : roomTiles.getChildren()) {
            n.getStyleClass().remove("selected");
            if (chosen != null && Integer.valueOf(chosen.number).equals(n.getUserData())) n.getStyleClass().add("selected");
        }
    }

    // =================================================================
    // Summary card (right)
    // =================================================================

    private void refreshSummary() {
        HotelData.Room r = room.getValue();
        LocalDate in = arrival.getValue(), out = departure.getValue();
        long nights = (in != null && out != null && out.isAfter(in)) ? ChronoUnit.DAYS.between(in, out) : 0;

        // ---- Text over the moving lobby ----
        if (r == null) {
            setHero("Your stay", "Your stay starts here",
                    nights > 0 ? nights + (nights == 1 ? " night" : " nights") + " \u00b7 now choose a room" : "Pick your dates and a room.");
        } else {
            setHero("You're booking", "Room " + r.number, r.type + "  \u00b7  " + r.location());
        }

        // ---- Details under the lobby ----
        details.getChildren().clear();
        if (r == null) {
            Label empty = new Label(nights > 0
                    ? "Choose a room in step 2 to see what's included and the price."
                    : "Your room, what's included and the total will appear here as you choose.");
            empty.getStyleClass().add("summary-muted");
            empty.setWrapText(true);
            empty.setMinHeight(USE_PREF_SIZE);
            details.getChildren().add(empty);
            if (nights > 0) details.getChildren().add(line("Dates", Receipt.day(in.toString()) + " \u2192 "
                    + Receipt.day(out.toString())));
            book.setText("Request booking");
            return;
        }

        Label roomName = new Label("Room " + r.number);
        roomName.setId("summary-room");
        roomName.setManaged(false);
        roomName.setVisible(false);

        // What's included
        Label incTitle = new Label("What's included");
        incTitle.getStyleClass().add("summary-section");
        FlowPane perks = new FlowPane(6, 6);
        for (String perk : r.perks()) {
            Label chip = new Label(perk);
            chip.setGraphic(RoomDetailsDrawer.icon(RoomDetailsDrawer.PERK_ICONS.get(perk), "perk-icon", 0.55));
            chip.setGraphicTextGap(5);
            chip.getStyleClass().add("receipt-perk");
            Tooltip.install(chip, new Tooltip(HotelData.perkDetail(perk)));
            perks.getChildren().add(chip);
        }

        // Price
        Label priceTitle = new Label("Price");
        priceTitle.getStyleClass().add("summary-section");
        VBox price = new VBox(6);
        if (nights > 0) {
            price.getChildren().addAll(
                    line("Dates", Receipt.day(in.toString()) + " \u2192 " + Receipt.day(out.toString())),
                    line(Ui.money(r.rate) + " \u00d7 " + nights + (nights == 1 ? " night" : " nights"), Ui.money(r.rate * nights)));
            Label totalLabel = new Label("Total");
            totalLabel.getStyleClass().add("summary-total-label");
            Label total = new Label(Ui.money(r.rate * nights));
            total.getStyleClass().add("summary-total");
            total.setId("summary-total");
            Region g = new Region();
            HBox.setHgrow(g, Priority.ALWAYS);
            HBox totalRow = new HBox(totalLabel, g, total);
            totalRow.setAlignment(Pos.BASELINE_LEFT);
            Label pay = new Label("Nothing to pay now. After the front desk approves, pay online or at the desk.");
            pay.getStyleClass().add("summary-muted");
            price.getChildren().addAll(totalRow, pay);
            book.setText("Request booking  \u00b7  " + Ui.money(r.rate * nights));
        } else {
            price.getChildren().add(line("Per night", Ui.money(r.rate)));
            book.setText("Request booking");
        }

        details.getChildren().addAll(roomName, incTitle, perks, divider(), priceTitle, price);
        details.setOpacity(0.3);
        FadeTransition fade = new FadeTransition(Duration.millis(300), details);
        fade.setToValue(1);
        fade.play();
    }

    /** Update the text on the moving lobby; slides in when the room changes. */
    private void setHero(String eyebrowText, String titleText, String subText) {
        boolean changed = !titleText.equals(heroTitle.getText());
        heroEyebrow.setText(eyebrowText.toUpperCase());
        heroTitle.setText(titleText);
        heroSub.setText(subText);
        if (changed) {
            heroText.setOpacity(0);
            heroText.setTranslateY(14);
            FadeTransition f = new FadeTransition(Duration.millis(350), heroText);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(450), heroText);
            t.setToY(0);
            t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
            new ParallelTransition(f, t).play();
        }
    }

    private static HBox line(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("summary-label");
        Label v = new Label(value);
        v.getStyleClass().add("summary-value");
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox row = new HBox(8, l, g, v);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Region divider() {
        Region r = new Region();
        r.getStyleClass().add("drawer-line");
        r.setMinHeight(1);
        r.setPrefHeight(1);
        return r;
    }

    // =================================================================
    // Confirm, receipt
    // =================================================================

    private void confirm() {
        feedback.getStyleClass().setAll("form-error");
        markFields();   // red * on anything wrong or missing
        if (name.getText().isBlank() || !email.getText().trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || room.getValue() == null || arrival.getValue() == null || departure.getValue() == null
                || !consent.isSelected()) {
            feedback.setText("Complete the required fields and accept the consent checkbox.");
            main.sideNote("Almost there! A few required fields are still empty.");
            shake(book);
            return;
        }
        if (!departure.getValue().isAfter(arrival.getValue())) {
            feedback.setText("Check-out must be after check-in.");
            return;
        }
        if (arrival.getValue().isBefore(LocalDate.now())) {
            feedback.setText("Check-in cannot be in the past.");
            return;
        }

        if (!markFields()) {
            feedback.setText("Please fix the fields marked with a red *.");
            shake(book);
            return;
        }
        // Pop-up: check the booking, then confirm it.
        if (!Boolean.getBoolean("hotel.noPersist") && !askToConfirm()) return;

        // Stores the booking in HotelData and re-checks for overlapping bookings.
        HotelData.Reservation reservation = HotelData.createReservation(
                name.getText().trim(), phone.getText().trim(), email.getText().trim(),
                room.getValue().number, arrival.getValue().toString(), departure.getValue().toString());
        if (reservation == null) {
            feedback.setText("Sorry, that room was just booked for those dates, or the booking could not be saved. "
                    + "Please choose another room.");
            datesChanged();
            return;
        }
        reservation.account = main.getSignedInUser();
        reservation.approved = false;          // the front desk approves customer requests
        reservation.requests = collectRequests();
        chosenRoom = 0;
        clearDraft();
        DataStore.save();
        feedback.getStyleClass().setAll("success-note");
        feedback.setText("Booking request sent. Your reservation ID is " + reservation.id + ".");
        // 2. The receipt replaces the form underneath.
        try {
            showReceipt(reservation);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        main.showBooked(reservation);
        feedback.setText("");   // the pop-up says it clearly instead
        // Pop-up: "Booking complete!" with confetti from both sides.
        if (!Boolean.getBoolean("hotel.noPersist")) {
            BookingCelebration.showDialog(this, reservation, () -> main.showPage("MyBooking"));
        }
    }

    /** "Confirm booking" pop-up, laid out like a receipt: hotel header, details, line items, total. */
    private boolean askToConfirm() {
        HotelData.Room r = room.getValue();
        long nights = java.time.temporal.ChronoUnit.DAYS.between(arrival.getValue(), departure.getValue());
        double total = r.rate * nights;
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy", java.util.Locale.ENGLISH);

        // ---- Header: logo, hotel name, "Booking summary", today's date
        Label logo = new Label("SD");
        logo.getStyleClass().add("rc-logo");
        logo.setMinSize(40, 40);
        logo.setMaxSize(40, 40);
        logo.setAlignment(Pos.CENTER);
        Label hotel = new Label("Senior Developers Hotel");
        hotel.getStyleClass().add("rc-hotel");
        Label kind = new Label("Booking summary  \u00b7  not yet sent");
        kind.getStyleClass().add("rc-muted");
        Region g0 = new Region();
        HBox.setHgrow(g0, Priority.ALWAYS);
        Label today = new Label(LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)));
        today.getStyleClass().add("rc-muted");
        HBox head = new HBox(12, logo, new VBox(1, hotel, kind), g0, today);
        head.setAlignment(Pos.CENTER_LEFT);

        // ---- Room line with a small photo
        Region pic = new Region();
        java.net.URL url = RoomDetailsDrawer.photoFor(r);
        if (url != null) {
            pic.setStyle("-fx-background-image: url('" + url.toExternalForm() + "');"
                    + "-fx-background-size: cover; -fx-background-position: center center; -fx-background-repeat: no-repeat;");
        }
        pic.getStyleClass().add("rc-photo");
        pic.setMinSize(78, 58);
        pic.setMaxSize(78, 58);
        Rectangle clip = new Rectangle(78, 58);
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        pic.setClip(clip);
        Label roomName = new Label("Room " + r.number + "  \u00b7  " + r.type);
        roomName.getStyleClass().add("rc-bold");
        Label where = new Label(r.location());
        where.getStyleClass().add("rc-muted");
        HBox roomLine = new HBox(12, pic, new VBox(2, roomName, where));
        roomLine.setAlignment(Pos.CENTER_LEFT);

        // ---- Details
        GridPane details = new GridPane();
        details.setHgap(16);
        details.setVgap(7);
        String[][] rows = {
                {"Guest", name.getText().trim()},
                {"Email", email.getText().trim()},
                {"Phone", phone.getText().isBlank() ? "\u2014" : phone.getText().trim()},
                {"Check-in", arrival.getValue().format(f) + "  \u00b7  from 2:00 PM"},
                {"Check-out", departure.getValue().format(f) + "  \u00b7  by 12:00 PM"},
                {"Requests", collectRequests().isBlank() ? "None" : collectRequests()}};
        for (int i = 0; i < rows.length; i++) {
            Label k = new Label(rows[i][0]);
            k.getStyleClass().add("rc-key");
            k.setMinWidth(Region.USE_PREF_SIZE);
            Label v = new Label(rows[i][1]);
            v.getStyleClass().add("rc-value");
            v.setWrapText(true);
            v.setMaxWidth(330);
            details.addRow(i, k, v);
        }

        // ---- Line items and total
        VBox items = new VBox(6,
                item("Room " + r.number + "  (" + Ui.money(r.rate) + " \u00d7 " + nights + (nights == 1 ? " night)" : " nights)"), Ui.money(total)),
                item("Taxes and service charge", "Included"),
                item("Paid now", Ui.money(0)));
        Label totalLabel = new Label("TOTAL");
        totalLabel.getStyleClass().add("rc-total-label");
        Label totalValue = new Label(Ui.money(total));
        totalValue.getStyleClass().add("rc-total");
        Region g1 = new Region();
        HBox.setHgrow(g1, Priority.ALWAYS);
        HBox totalRow = new HBox(10, totalLabel, g1, totalValue);
        totalRow.setAlignment(Pos.CENTER_LEFT);
        Label note = new Label("Nothing to pay now. The front desk approves your request first, then you can pay online or at the desk.");
        note.getStyleClass().add("rc-muted");
        note.setWrapText(true);
        note.setMaxWidth(440);
        Label thanks = new Label("Thank you for choosing us!");
        thanks.getStyleClass().add("rc-thanks");

        VBox paper = new VBox(14, head, dash(), roomLine, details, dash(), items, dash(), totalRow, note, thanks);
        paper.getStyleClass().add("rc-paper");
        paper.setPrefWidth(500);
        VBox.setMargin(thanks, new Insets(4, 0, 0, 0));
        thanks.setMaxWidth(Double.MAX_VALUE);
        thanks.setAlignment(Pos.CENTER);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Confirm your booking");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("confirm-booking-dialog");
        dialog.getDialogPane().setContent(paper);
        ButtonType back = new ButtonType("Edit details", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType go = new ButtonType("Confirm booking  \u00b7  " + Ui.money(total), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(back, go);
        if (dialog.getDialogPane().lookup(".button-bar") instanceof ButtonBar bar) bar.setButtonOrder("U+CO");
        ((Button) dialog.getDialogPane().lookupButton(go)).getStyleClass().add("confirm-go");
        ((Button) dialog.getDialogPane().lookupButton(back)).getStyleClass().add("confirm-back");
        return dialog.showAndWait().filter(b -> b == go).isPresent();
    }

    private static Region dash() {
        Region line = new Region();
        line.getStyleClass().add("rc-dash");
        line.setMinHeight(1);
        line.setPrefHeight(1);
        return line;
    }

    private static HBox item(String what, String amount) {
        Label l = new Label(what);
        l.getStyleClass().add("rc-value");
        Label a = new Label(amount);
        a.getStyleClass().add("rc-value");
        a.setMinWidth(Region.USE_PREF_SIZE);
        Region g = new Region();
        HBox.setHgrow(g, Priority.ALWAYS);
        HBox row = new HBox(10, l, g, a);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static VBox dateBlock(String caption, String dayText, String yearText) {
        Label c = new Label(caption);
        c.getStyleClass().add("confirm-caption");
        Label d = new Label(dayText);
        d.getStyleClass().add("confirm-date");
        Label y = new Label(yearText);
        y.getStyleClass().add("confirm-muted");
        VBox box = new VBox(2, c, d, y);
        box.setMinWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Label sectionLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("confirm-caption");
        return l;
    }

    private static Label boldLine(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("confirm-bold");
        return l;
    }

    private static Label mutedLine(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("confirm-muted");
        l.setWrapText(true);
        return l;
    }

    private String collectRequests() {
        java.util.List<String> parts = new java.util.ArrayList<>();
        for (Node n : requestChips.getChildren()) {
            if (n instanceof ToggleButton t && t.isSelected()) parts.add(t.getText());
        }
        String extra = requestsText.getText() == null ? "" : requestsText.getText().trim();
        if (!extra.isEmpty()) parts.add(extra);
        return String.join(" \u00b7 ", parts);
    }

    private void showReceipt(HotelData.Reservation reservation) {
        Node tick = Receipt.successTick();
        Label done = new Label("Request sent!");
        done.getStyleClass().add("receipt-done");
        Label sub = new Label("Reservation #" + reservation.id + " is waiting for the front desk to approve it. "
                + "Once approved, you can pay from this receipt in your History.");
        sub.getStyleClass().add("summary-muted");
        sub.setWrapText(true);
        sub.setMaxWidth(560);
        StackPane card = Receipt.live(reservation);

        Button save = new Button("Save receipt");
        save.setId("receipt-save");
        save.getStyleClass().add("pill-primary-small");
        save.setOnAction(e -> Receipt.save(this, reservation));
        Button print = new Button("Print");
        print.setId("receipt-print");
        print.getStyleClass().add("pill-outline");
        print.setOnAction(e -> Receipt.print(this, card));
        Button history = new Button("View history ›");
        history.getStyleClass().add("pill-link");
        history.setOnAction(e -> main.showPage("MyBooking"));
        Button another = new Button("Book another room ›");
        another.setId("book-another");
        another.getStyleClass().add("pill-link");
        another.setOnAction(e -> { resetForm(); showForm(); });
        HBox actions = new HBox(12, save, print, history, another);
        actions.setAlignment(Pos.CENTER);

        VBox receiptView = new VBox(14, tick, done, sub, card, actions);
        receiptView.setAlignment(Pos.TOP_CENTER);
        receiptView.setId("receipt-view");
        stack.getChildren().setAll(receiptView);

        card.setOpacity(0);
        card.setTranslateY(40);
        FadeTransition f = new FadeTransition(Duration.millis(500), card);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(650), card);
        t.setToY(0);
        t.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
        ParallelTransition in = new ParallelTransition(f, t);
        in.setDelay(Duration.millis(250));
        in.play();
    }

    private void showForm() {
        if (!stack.getChildren().contains(formView)) stack.getChildren().setAll(formView);
    }

    private void resetForm() {
        chosenRoom = 0;
        clearDraft();
        name.clear();
        email.clear();
        phone.clear();
        arrival.setValue(null);
        departure.setValue(null);
        consent.setSelected(false);
        requestsText.clear();
        for (Node n : requestChips.getChildren()) if (n instanceof ToggleButton t) t.setSelected(false);
        feedback.setText("");
        refreshSummary();
        rebuildTiles();
        main.previewBooking(null, null, null);
    }

    private static void shake(Node n) {
        TranslateTransition shake = new TranslateTransition(Duration.millis(60), n);
        shake.setFromX(0);
        shake.setByX(8);
        shake.setAutoReverse(true);
        shake.setCycleCount(6);
        shake.setOnFinished(e -> n.setTranslateX(0));
        shake.play();
    }
}
