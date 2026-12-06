import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.layout.Pane;
import javafx.scene.shape.*;
import javafx.util.Duration;

/**
 * A small line graph with a soft fill and a dot on the last value (no axes), like the mini
 * charts in stock apps. It draws itself from left to right when shown.
 * Colour comes from CSS: .sparkline.up (green) or .sparkline.down (red).
 */
public class Sparkline extends Pane {
    private double[] values = new double[0];
    private final Path line = new Path();
    private final Path fill = new Path();
    private final Circle dot = new Circle(3.5);
    private final Rectangle reveal = new Rectangle();

    public Sparkline() {
        getStyleClass().add("sparkline");
        line.getStyleClass().add("spark-line");
        fill.getStyleClass().add("spark-fill");
        dot.getStyleClass().add("spark-dot");
        line.setStrokeWidth(2.5);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        line.setStrokeLineJoin(StrokeLineJoin.ROUND);
        fill.setStroke(null);
        getChildren().addAll(fill, line, dot);
        setClip(reveal);
        setMinHeight(54);
        setPrefHeight(54);
        widthProperty().addListener((obs, o, n) -> draw());
        heightProperty().addListener((obs, o, n) -> draw());
    }

    public void setValues(double[] newValues) {
        values = newValues == null ? new double[0] : newValues.clone();
        boolean up = values.length < 2 || values[values.length - 1] >= values[0];
        getStyleClass().removeAll("up", "down");
        getStyleClass().add(up ? "up" : "down");
        draw();
        // Draw from left to right.
        reveal.setWidth(0);
        new Timeline(new KeyFrame(Duration.millis(900),
                new KeyValue(reveal.widthProperty(), 4000, Interpolator.SPLINE(0.3, 0.8, 0.3, 1)))).play();
    }

    private void draw() {
        double w = getWidth(), h = getHeight();
        reveal.setHeight(h + 10);
        if (reveal.getWidth() > 0) reveal.setWidth(Math.max(reveal.getWidth(), w));
        line.getElements().clear();
        fill.getElements().clear();
        if (values.length == 0 || w <= 0 || h <= 0) {
            dot.setVisible(false);
            return;
        }
        double max = 0, min = Double.MAX_VALUE;
        for (double v : values) {
            max = Math.max(max, v);
            min = Math.min(min, v);
        }
        if (max == min) { max += 1; min = Math.max(0, min - 1); }
        double pad = 5;
        double step = values.length == 1 ? 0 : (w - pad * 2) / (values.length - 1);
        double x = pad, y = 0;
        for (int i = 0; i < values.length; i++) {
            x = pad + step * i;
            y = pad + (h - pad * 2) * (1 - (values[i] - min) / (max - min));
            if (i == 0) {
                line.getElements().add(new MoveTo(x, y));
                fill.getElements().addAll(new MoveTo(x, h), new LineTo(x, y));
            } else {
                line.getElements().add(new LineTo(x, y));
                fill.getElements().add(new LineTo(x, y));
            }
        }
        fill.getElements().addAll(new LineTo(x, h), new ClosePath());
        dot.setCenterX(x);
        dot.setCenterY(y);
        dot.setVisible(true);
    }
}
