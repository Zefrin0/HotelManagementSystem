import javafx.animation.*;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * A friendly hotel robot drawn entirely with JavaFX shapes (no image files), with a speech
 * bubble. It dances gently all the time, blinks, waves, and does a happy dance when
 * {@link #celebrate()} is called (faster moves and a few jumps). Colours come from hotel.css (.bot-*) so it suits light and dark mode.
 */
public class HotelBot extends VBox {
    private final Label bubble = new Label();
    private final List<Animation> dance = new ArrayList<>();
    private final Group upper = new Group();
    private final Group whole = new Group();
    private final Rotate leftArm = new Rotate(0, 47, 130);
    private final Rotate rightArm = new Rotate(0, 153, 130);
    private Timeline typing;

    public HotelBot() {
        getStyleClass().add("hotel-bot");
        setAlignment(Pos.CENTER);
        setSpacing(10);

        bubble.getStyleClass().add("bot-bubble");
        bubble.setWrapText(true);
        bubble.setMaxWidth(240);
        bubble.setMinHeight(USE_PREF_SIZE);

        // ---------- Robot ----------
        Line stick = new Line(100, 24, 100, 42);
        stick.getStyleClass().add("bot-line");
        stick.setStrokeWidth(3);
        Circle light = new Circle(100, 19, 6);
        light.getStyleClass().add("bot-light");
        light.setEffect(new DropShadow(12, Color.web("#5fd6c6")));

        Rectangle head = rounded(55, 40, 90, 72, 34, "bot-shell");
        Rectangle visor = rounded(63, 55, 74, 38, 22, "bot-visor");
        Ellipse eyeL = new Ellipse(85, 73, 7, 8);
        Ellipse eyeR = new Ellipse(115, 73, 7, 8);
        for (Ellipse eye : List.of(eyeL, eyeR)) {
            eye.getStyleClass().add("bot-eye");
            eye.setEffect(new DropShadow(10, Color.web("#5fd6c6")));
        }
        Arc smile = new Arc(100, 82, 9, 5, 200, 140);
        smile.setType(ArcType.OPEN);
        smile.getStyleClass().add("bot-smile");
        smile.setStrokeWidth(2.5);
        smile.setFill(null);
        Circle earL = new Circle(53, 76, 8);
        Circle earR = new Circle(147, 76, 8);
        earL.getStyleClass().add("bot-accent");
        earR.getStyleClass().add("bot-accent");
        Group headGroup = new Group(stick, light, earL, earR, head, visor, eyeL, eyeR, smile);
        Rotate tilt = new Rotate(0, 100, 110);
        headGroup.getTransforms().add(tilt);

        Rectangle neck = rounded(91, 110, 18, 12, 6, "bot-limb");
        Rectangle body = rounded(60, 120, 80, 86, 30, "bot-shell");
        Rectangle chest = rounded(78, 138, 44, 30, 10, "bot-visor");
        Circle heart = new Circle(100, 153, 6);
        heart.getStyleClass().add("bot-light");
        heart.setEffect(new DropShadow(10, Color.web("#5fd6c6")));
        Rectangle belt = rounded(72, 182, 56, 6, 6, "bot-accent");

        Group armL = new Group(rounded(38, 124, 18, 62, 18, "bot-shell"), circle(47, 192, 9, "bot-accent"));
        Group armR = new Group(rounded(144, 124, 18, 62, 18, "bot-shell"), circle(153, 192, 9, "bot-accent"));
        armL.getTransforms().add(leftArm);
        armR.getTransforms().add(rightArm);

        Group legL = new Group(rounded(73, 202, 20, 44, 14, "bot-limb"), rounded(66, 242, 32, 12, 12, "bot-shell"));
        Group legR = new Group(rounded(107, 202, 20, 44, 14, "bot-limb"), rounded(102, 242, 32, 12, 12, "bot-shell"));

        upper.getChildren().addAll(armL, armR, neck, body, chest, heart, belt, headGroup);
        Ellipse shadow = new Ellipse(100, 262, 50, 8);
        shadow.getStyleClass().add("bot-shadow");
        whole.getChildren().addAll(shadow, legL, legR, upper);

        Pane stage = new Pane(whole);
        stage.setPrefSize(200, 275);
        stage.setMinSize(200, 275);
        stage.setMaxSize(200, 275);

        getChildren().addAll(bubble, stage);

        // ---------- Dance moves ----------
        Duration beat = Duration.millis(560);
        Timeline bob = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(upper.translateYProperty(), 0)),
                new KeyFrame(beat.divide(2), new KeyValue(upper.translateYProperty(), -7, Interpolator.EASE_OUT)),
                new KeyFrame(beat, new KeyValue(upper.translateYProperty(), 0, Interpolator.EASE_IN)));
        Timeline arms = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(leftArm.angleProperty(), 25), new KeyValue(rightArm.angleProperty(), 10)),
                new KeyFrame(beat, new KeyValue(leftArm.angleProperty(), -10, Interpolator.EASE_BOTH),
                        new KeyValue(rightArm.angleProperty(), -25, Interpolator.EASE_BOTH)));
        arms.setAutoReverse(true);
        Timeline headTilt = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(tilt.angleProperty(), -7)),
                new KeyFrame(beat.multiply(2), new KeyValue(tilt.angleProperty(), 7, Interpolator.EASE_BOTH)));
        headTilt.setAutoReverse(true);
        Timeline steps = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(legL.translateYProperty(), 0), new KeyValue(legR.translateYProperty(), -5)),
                new KeyFrame(beat, new KeyValue(legL.translateYProperty(), -5, Interpolator.EASE_BOTH),
                        new KeyValue(legR.translateYProperty(), 0, Interpolator.EASE_BOTH)));
        steps.setAutoReverse(true);
        Timeline sway = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(whole.rotateProperty(), -3)),
                new KeyFrame(beat.multiply(2), new KeyValue(whole.rotateProperty(), 3, Interpolator.EASE_BOTH)));
        sway.setAutoReverse(true);
        Timeline shadowPulse = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(shadow.scaleXProperty(), 1)),
                new KeyFrame(beat.divide(2), new KeyValue(shadow.scaleXProperty(), 0.85, Interpolator.EASE_OUT)),
                new KeyFrame(beat, new KeyValue(shadow.scaleXProperty(), 1, Interpolator.EASE_IN)));
        Timeline glow = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(light.opacityProperty(), 1), new KeyValue(heart.scaleXProperty(), 1),
                        new KeyValue(heart.scaleYProperty(), 1)),
                new KeyFrame(beat, new KeyValue(light.opacityProperty(), 0.35), new KeyValue(heart.scaleXProperty(), 1.3),
                        new KeyValue(heart.scaleYProperty(), 1.3)));
        glow.setAutoReverse(true);
        Timeline blink = new Timeline(
                new KeyFrame(Duration.seconds(3.0), new KeyValue(eyeL.scaleYProperty(), 1), new KeyValue(eyeR.scaleYProperty(), 1)),
                new KeyFrame(Duration.seconds(3.08), new KeyValue(eyeL.scaleYProperty(), 0.1), new KeyValue(eyeR.scaleYProperty(), 0.1)),
                new KeyFrame(Duration.seconds(3.18), new KeyValue(eyeL.scaleYProperty(), 1), new KeyValue(eyeR.scaleYProperty(), 1)));
        for (Timeline t : List.of(bob, arms, headTilt, steps, sway, shadowPulse, glow, blink)) {
            t.setCycleCount(Animation.INDEFINITE);
            dance.add(t);
        }

        // Dance only while visible on screen.
        sceneProperty().addListener((obs, o, sc) -> {
            if (sc != null) dance.forEach(Animation::play); else dance.forEach(Animation::stop);
        });
    }

    /** Show a message in the speech bubble with a quick typing effect. */
    public void say(String message) {
        if (typing != null) typing.stop();
        bubble.setText("");
        typing = new Timeline();
        for (int i = 1; i <= message.length(); i++) {
            String part = message.substring(0, i);
            typing.getKeyFrames().add(new KeyFrame(Duration.millis(18L * i), e -> bubble.setText(part)));
        }
        ScaleTransition pop = new ScaleTransition(Duration.millis(220), bubble);
        pop.setFromX(0.85);
        pop.setFromY(0.85);
        pop.setToX(1);
        pop.setToY(1);
        pop.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.2, 1));
        pop.play();
        typing.play();
    }

    /** A happy, faster dance with a jump and both arms up. */
    public void celebrate() {
        dance.forEach(a -> a.setRate(2.0));
        TranslateTransition jump = new TranslateTransition(Duration.millis(260), whole);
        jump.setFromY(0);
        jump.setToY(-26);
        jump.setAutoReverse(true);
        jump.setCycleCount(6);
        jump.setInterpolator(Interpolator.EASE_OUT);
        jump.setOnFinished(e -> {
            whole.setTranslateY(0);
            dance.forEach(a -> a.setRate(1.0));
        });
        jump.play();
    }

    // ---------- shape helpers ----------

    private static Rectangle rounded(double x, double y, double w, double h, double arc, String styleClass) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setArcWidth(arc);
        r.setArcHeight(arc);
        r.getStyleClass().add(styleClass);
        return r;
    }

    private static Circle circle(double x, double y, double radius, String styleClass) {
        Circle c = new Circle(x, y, radius);
        c.getStyleClass().add(styleClass);
        return c;
    }
}
