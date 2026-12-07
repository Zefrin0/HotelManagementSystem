import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** "Booking requested!" pop-up, with confetti shooting in from both sides of the window. */
public final class BookingCelebration {
    private BookingCelebration() { }

    private static final Color[] COLORS = {
            Color.web("#0f8c7e"), Color.web("#34c3b0"), Color.web("#ffb84d"), Color.web("#ff6b6b"),
            Color.web("#5aa9ff"), Color.web("#c38bff"), Color.web("#ffd84a")};

    /** One piece of confetti. */
    private static final class Piece {
        double x, y, vx, vy, angle, spin, w, h;
        Color color;
    }

    /**
     * A real pop-up window (always on top of the app): the card, with confetti bursting in from its
     * left and right sides.
     */
    public static void showDialog(Node owner, HotelData.Reservation r, Runnable onHistory) {
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Booking requested");
        Ui.prepareDialog(dialog, owner);
        dialog.getDialogPane().getStyleClass().add("celebrate-dialog");
        javafx.scene.control.ButtonType close = new javafx.scene.control.ButtonType("Close",
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(close);
        Node closeButton = dialog.getDialogPane().lookupButton(close);
        closeButton.setVisible(false);
        closeButton.setManaged(false);

        Button[] buttons = new Button[2];
        VBox card = card(r, buttons);
        Canvas canvas = new Canvas(560, 520);
        canvas.setMouseTransparent(true);
        StackPane box = new StackPane(card, canvas);
        box.setPrefSize(560, 520);
        dialog.getDialogPane().setContent(box);
        AnimationTimer timer = confetti(canvas, 560, 520, 110);
        buttons[1].setOnAction(e -> { timer.stop(); dialog.setResult(close); dialog.close(); });
        buttons[0].setOnAction(e -> {
            timer.stop();
            dialog.setResult(close);
            dialog.close();
            if (onHistory != null) onHistory.run();
        });
        dialog.setOnHidden(e -> timer.stop());
        javafx.application.Platform.runLater(buttons[1]::requestFocus);
        dialog.showAndWait();
    }

    /** The card: tick, title, thank-you line, booking details, View history + Done. */
    private static VBox card(HotelData.Reservation r, Button[] out) {
        Label tick = new Label("\u2713");
        tick.getStyleClass().add("celebrate-tick");
        tick.setMinSize(64, 64);
        tick.setMaxSize(64, 64);
        tick.setAlignment(Pos.CENTER);
        Label title = new Label("Booking complete!");
        title.getStyleClass().add("celebrate-title");
        Label sub = new Label("Thank you, " + r.guest.split(" ")[0] + ". Your request is sent \u2014 the front desk will approve it soon, "
                + "then you can pay from your History.");
        sub.getStyleClass().add("celebrate-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(360);
        sub.setStyle("-fx-text-alignment: center;");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
        String dates;
        long nights = 0;
        try {
            LocalDate in = LocalDate.parse(r.checkIn), outDay = LocalDate.parse(r.checkOut);
            nights = java.time.temporal.ChronoUnit.DAYS.between(in, outDay);
            dates = in.format(f) + "  \u2192  " + outDay.format(f);
        } catch (Exception ex) {
            dates = r.checkIn + " \u2192 " + r.checkOut;
        }
        GridPane info = new GridPane();
        info.setHgap(18);
        info.setVgap(6);
        info.getStyleClass().add("celebrate-info");
        String[][] rows = {{"Reservation", "#" + r.id}, {"Room", String.valueOf(r.roomNumber)},
                {"Dates", dates + "  (" + nights + (nights == 1 ? " night)" : " nights)")},
                {"Total", Ui.money(HotelData.getTotalBill(r.id))}};
        for (int i = 0; i < rows.length; i++) {
            Label k = new Label(rows[i][0]);
            k.getStyleClass().add("celebrate-key");
            k.setMinWidth(Region.USE_PREF_SIZE);
            Label v = new Label(rows[i][1]);
            v.getStyleClass().add("celebrate-value");
            info.addRow(i, k, v);
        }
        Button history = new Button("View history");
        history.getStyleClass().add("celebrate-secondary");
        Button done = new Button("Done");
        done.getStyleClass().add("celebrate-done");
        done.setId("celebrate-done");
        out[0] = history;
        out[1] = done;
        HBox buttons = new HBox(10, history, done);
        buttons.setAlignment(Pos.CENTER);
        VBox card = new VBox(14, tick, title, sub, info, buttons);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("celebrate-card");
        card.setMaxSize(440, Region.USE_PREF_SIZE);
        return card;
    }

    /** Confetti bursting in from the left and right edges of a canvas. */
    private static AnimationTimer confetti(Canvas canvas, double w, double h, int count) {
        Random rnd = new Random();
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Piece p = new Piece();
            boolean left = i % 2 == 0;
            p.x = left ? -10 : w + 10;
            p.y = h * (0.45 + rnd.nextDouble() * 0.4);
            p.vx = (left ? 1 : -1) * (4 + rnd.nextDouble() * 6);
            p.vy = -(6 + rnd.nextDouble() * 7);
            p.angle = rnd.nextDouble() * 360;
            p.spin = (rnd.nextDouble() - 0.5) * 18;
            p.w = 6 + rnd.nextDouble() * 6;
            p.h = 3 + rnd.nextDouble() * 4;
            p.color = COLORS[rnd.nextInt(COLORS.length)];
            pieces.add(p);
        }
        long start = System.nanoTime();
        AnimationTimer timer = new AnimationTimer() {
            @Override public void handle(long now) {
                double seconds = (now - start) / 1e9;
                GraphicsContext g = canvas.getGraphicsContext2D();
                g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
                double fade = seconds < 2.4 ? 1 : Math.max(0, 1 - (seconds - 2.4) / 1.2);
                g.setGlobalAlpha(fade);
                for (Piece p : pieces) {
                    p.vy += 0.25;
                    p.vx *= 0.985;
                    p.x += p.vx;
                    p.y += p.vy;
                    p.angle += p.spin;
                    g.save();
                    g.translate(p.x, p.y);
                    g.rotate(p.angle);
                    g.setFill(p.color);
                    g.fillRect(-p.w / 2, -p.h / 2, p.w, p.h * Math.abs(Math.cos(Math.toRadians(p.angle * 2))) + 1);
                    g.restore();
                }
                g.setGlobalAlpha(1);
                if (seconds > 3.7) {
                    stop();
                    g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
                }
            }
        };
        timer.start();
        return timer;
    }

    public static void show(StackPane root, HotelData.Reservation r, Runnable onHistory) {
        // ---- Dim background
        Region dim = new Region();
        dim.getStyleClass().add("celebrate-dim");

        // ---- Card
        Label tick = new Label("✓");
        tick.getStyleClass().add("celebrate-tick");
        tick.setMinSize(64, 64);
        tick.setMaxSize(64, 64);
        tick.setAlignment(Pos.CENTER);
        Label title = new Label("Booking requested!");
        title.getStyleClass().add("celebrate-title");
        Label sub = new Label("Thank you, " + r.guest.split(" ")[0] + ". The front desk will approve it soon — "
                + "then you can pay from your History.");
        sub.getStyleClass().add("celebrate-sub");
        sub.setWrapText(true);
        sub.setMaxWidth(340);
        sub.setAlignment(Pos.CENTER);
        sub.setStyle("-fx-text-alignment: center;");

        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
        String dates;
        long nights = 0;
        try {
            LocalDate in = LocalDate.parse(r.checkIn), out = LocalDate.parse(r.checkOut);
            nights = java.time.temporal.ChronoUnit.DAYS.between(in, out);
            dates = in.format(f) + "  →  " + out.format(f);
        } catch (Exception ex) {
            dates = r.checkIn + " → " + r.checkOut;
        }
        GridPane info = new GridPane();
        info.setHgap(18);
        info.setVgap(6);
        info.getStyleClass().add("celebrate-info");
        String[][] rows = {{"Reservation", "#" + r.id}, {"Room", String.valueOf(r.roomNumber)},
                {"Dates", dates + "  (" + nights + (nights == 1 ? " night)" : " nights)")},
                {"Total", Ui.money(HotelData.getTotalBill(r.id))}};
        for (int i = 0; i < rows.length; i++) {
            Label k = new Label(rows[i][0]);
            k.getStyleClass().add("celebrate-key");
            k.setMinWidth(Region.USE_PREF_SIZE);
            Label v = new Label(rows[i][1]);
            v.getStyleClass().add("celebrate-value");
            info.addRow(i, k, v);
        }

        Button history = new Button("View history");
        history.getStyleClass().add("pill-outline");
        Button done = new Button("Done");
        done.getStyleClass().add("celebrate-done");
        done.setId("celebrate-done");
        HBox buttons = new HBox(10, history, done);
        buttons.setAlignment(Pos.CENTER);

        VBox card = new VBox(14, tick, title, sub, info, buttons);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("celebrate-card");
        card.setMaxSize(440, Region.USE_PREF_SIZE);

        // ---- Confetti layer (on top, doesn't catch clicks)
        Canvas canvas = new Canvas();
        canvas.setMouseTransparent(true);
        canvas.widthProperty().bind(root.widthProperty());
        canvas.heightProperty().bind(root.heightProperty());
        Pane confettiLayer = new Pane(canvas);
        confettiLayer.setMouseTransparent(true);

        StackPane overlay = new StackPane(dim, card, confettiLayer);
        overlay.setId("booking-celebration");
        root.getChildren().add(overlay);

        // ---- Confetti: bursts from the left and right edges
        Random rnd = new Random();
        List<Piece> pieces = new ArrayList<>();
        double w = Math.max(600, root.getWidth()), h = Math.max(400, root.getHeight());
        for (int i = 0; i < 160; i++) {
            Piece p = new Piece();
            boolean left = i % 2 == 0;
            p.x = left ? -10 : w + 10;
            p.y = h * (0.55 + rnd.nextDouble() * 0.35);
            p.vx = (left ? 1 : -1) * (6 + rnd.nextDouble() * 9);
            p.vy = -(9 + rnd.nextDouble() * 9);
            p.angle = rnd.nextDouble() * 360;
            p.spin = (rnd.nextDouble() - 0.5) * 18;
            p.w = 6 + rnd.nextDouble() * 6;
            p.h = 3 + rnd.nextDouble() * 4;
            p.color = COLORS[rnd.nextInt(COLORS.length)];
            pieces.add(p);
        }
        long start = System.nanoTime();
        AnimationTimer timer = new AnimationTimer() {
            @Override public void handle(long now) {
                double seconds = (now - start) / 1e9;
                GraphicsContext g = canvas.getGraphicsContext2D();
                g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
                double fade = seconds < 2.6 ? 1 : Math.max(0, 1 - (seconds - 2.6) / 1.2);
                g.setGlobalAlpha(fade);
                for (Piece p : pieces) {
                    p.vy += 0.35;          // gravity
                    p.vx *= 0.985;         // air
                    p.x += p.vx;
                    p.y += p.vy;
                    p.angle += p.spin;
                    g.save();
                    g.translate(p.x, p.y);
                    g.rotate(p.angle);
                    g.setFill(p.color);
                    g.fillRect(-p.w / 2, -p.h / 2, p.w, p.h * Math.abs(Math.cos(Math.toRadians(p.angle * 2))) + 1);
                    g.restore();
                }
                g.setGlobalAlpha(1);
                if (seconds > 3.9) {
                    stop();
                    g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
                    confettiLayer.setVisible(false);
                }
            }
        };
        timer.start();

        // ---- Card pops in
        overlay.setOpacity(0);
        card.setScaleX(0.9);
        card.setScaleY(0.9);
        FadeTransition in = new FadeTransition(Duration.millis(220), overlay);
        in.setToValue(1);
        ScaleTransition pop = new ScaleTransition(Duration.millis(320), card);
        pop.setToX(1);
        pop.setToY(1);
        pop.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.3, 1.15));
        new ParallelTransition(in, pop).play();

        Runnable close = () -> {
            timer.stop();
            FadeTransition out = new FadeTransition(Duration.millis(180), overlay);
            out.setToValue(0);
            out.setOnFinished(e -> root.getChildren().remove(overlay));
            out.play();
        };
        done.setOnAction(e -> close.run());
        history.setOnAction(e -> { close.run(); if (onHistory != null) onHistory.run(); });
        dim.setOnMouseClicked(e -> close.run());
        javafx.application.Platform.runLater(done::requestFocus);
    }

    @SuppressWarnings("unused")
    private static Node unused() {
        return null;
    }
}
