import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.util.Locale;

/**
 * Apple-style notification that slides down from the top of the window, then hides itself.
 * Used for customer messages instead of a pop-up box that has to be clicked away.
 */
public final class Toast {
    private Toast() { }

    private static final String CHECK = "M9,16.2 L4.8,12 3.4,13.4 9,19 21,7 19.6,5.6 Z";
    private static final String ALERT = "M11,6 h2 v8 h-2 Z M11,16 h2 v2 h-2 Z";

    /** Problems ("Could not...", "Please...") get an orange icon; everything else gets a green tick. */
    static boolean looksLikeProblem(String message) {
        String m = message.toLowerCase(Locale.ROOT);
        return m.startsWith("could not") || m.startsWith("please") || m.startsWith("no ") || m.contains("cannot")
                || m.contains("can't") || m.contains("not available") || m.contains("select ") || m.contains("enter ");
    }

    /** Show {@code message} on top of {@code root}. */
    static void show(StackPane root, String message) {
        boolean problem = looksLikeProblem(message);

        SVGPath icon = new SVGPath();
        icon.setContent(problem ? ALERT : CHECK);
        icon.getStyleClass().add("toast-icon");
        StackPane badge = new StackPane(new Group(icon));
        badge.getStyleClass().addAll("toast-badge", problem ? "problem" : "ok");
        badge.setMinSize(30, 30);
        badge.setMaxSize(30, 30);

        Label text = new Label(message);
        text.getStyleClass().add("toast-text");
        text.setWrapText(true);
        text.setMaxWidth(420);

        HBox toast = new HBox(12, badge, text);
        toast.getStyleClass().add("toast");
        toast.setAlignment(Pos.CENTER_LEFT);
        toast.setMaxSize(StackPane.USE_PREF_SIZE, StackPane.USE_PREF_SIZE);
        toast.setMouseTransparent(false);
        toast.setId("toast");
        StackPane.setAlignment(toast, Pos.TOP_CENTER);
        StackPane.setMargin(toast, new Insets(64, 0, 0, 0));

        // Only one at a time: replace any toast that is still showing.
        root.getChildren().removeIf(n -> "toast".equals(n.getId()));
        root.getChildren().add(toast);

        toast.setOpacity(0);
        toast.setTranslateY(-30);
        toast.setScaleX(0.92);
        toast.setScaleY(0.92);
        Interpolator ease = Interpolator.SPLINE(0.2, 0.9, 0.2, 1);
        Timeline in = new Timeline(new KeyFrame(Duration.millis(380),
                new KeyValue(toast.opacityProperty(), 1, ease),
                new KeyValue(toast.translateYProperty(), 0, ease),
                new KeyValue(toast.scaleXProperty(), 1, ease),
                new KeyValue(toast.scaleYProperty(), 1, ease)));
        ScaleTransition pop = new ScaleTransition(Duration.millis(420), badge);
        pop.setFromX(0.3);
        pop.setFromY(0.3);
        pop.setToX(1);
        pop.setToY(1);
        pop.setDelay(Duration.millis(120));
        pop.setInterpolator(Interpolator.SPLINE(0.3, 1.6, 0.5, 1));

        Timeline out = new Timeline(new KeyFrame(Duration.millis(260),
                new KeyValue(toast.opacityProperty(), 0, Interpolator.EASE_IN),
                new KeyValue(toast.translateYProperty(), -20, Interpolator.EASE_IN)));
        out.setOnFinished(e -> root.getChildren().remove(toast));
        PauseTransition stay = new PauseTransition(Duration.seconds(problem ? 4.0 : 2.8));
        stay.setOnFinished(e -> out.play());
        toast.setOnMouseClicked(e -> { stay.stop(); out.play(); });   // click to dismiss early

        in.play();
        pop.play();
        stay.play();
    }

    /** The themed customer root (the StackPane that carries theme-dark / theme-light), or null. */
    static StackPane customerRoot(javafx.scene.Node owner) {
        if (owner == null || owner.getScene() == null) return null;
        Parent root = owner.getScene().getRoot();
        // Customers only: staff keep normal pop-ups (the staff tests answer them).
        if (root instanceof StackPane sp && sp.getStyleClass().contains("customer-root")) {
            return sp;
        }
        return null;
    }
}
