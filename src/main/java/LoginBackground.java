import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.value.ObservableValue;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Moving background for the sign-in screen.
 *
 * Photos: put your own pictures in the resources folder named
 * login-bg-1.jpg, login-bg-2.jpg, login-bg-3.jpg ... (up to 10). They play as a
 * slideshow with a slow zoom/pan ("Ken Burns") and a soft crossfade. If none are
 * found, the built-in hotel photos are used instead.
 *
 * Animations run only while the screen is on a window, so they stop by themselves
 * after the user signs in.
 */
public class LoginBackground extends Pane {
    private static final Duration SLIDE_TIME = Duration.seconds(7);
    private static final Duration FADE_TIME = Duration.seconds(2.2);
    /** Extra hotel photos used in the sign-in slideshow after login-bg-*.jpg. */
    private static final String[] EXTRA_PHOTOS = {"/hotel-entrance.jpg", "/hotel-balcony.jpg", "/lobby.jpg"};
    /** Vertical focus of the photo: 0 = top, 0.5 = middle, 1 = bottom. */
    private static final double FOCUS_Y = 0.55;
    private static final String[] FALLBACK_PHOTOS = {"/lobby.jpg"};

    private final List<ImageView> slides = new ArrayList<>();
    private final List<Timeline> motions = new ArrayList<>();
    private final Pane sparkles = new Pane();
    /** Holds the photos; moves a little with the mouse (parallax). */
    private final Pane photoLayer = new Pane();
    /** Sign-in screen only: mouse parallax and a soft light sweep. */
    private final boolean effects;
    private final Rectangle sweep = new Rectangle();
    private double targetX, targetY, curX, curY;
    private final List<Sparkle> sparkleList = new ArrayList<>();
    private final Random random = new Random();
    private final PauseTransition slideTimer = new PauseTransition(SLIDE_TIME);
    private final AnimationTimer sparkleTimer;
    private final ObservableValue<Window> window;
    private int current;
    private boolean running;

    public LoginBackground() {
        this(new String[0]);
    }

    /** Use these photos (resource paths such as "/lobby.jpg") instead of the sign-in photos. */
    public LoginBackground(String... photos) {
        effects = photos.length == 0;
        getStyleClass().add("login-photo");
        setMouseTransparent(true);
        // Never ask for more room than the parent gives (the photos are larger than the screen).
        setMinSize(0, 0);
        setPrefSize(10, 10);

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        List<URL> chosen = new ArrayList<>();
        for (String name : photos) {
            URL url = LoginBackground.class.getResource(name);
            if (url != null) chosen.add(url);
        }
        if (chosen.isEmpty()) chosen = findPhotos();
        for (URL url : chosen) {
            Image image = new Image(url.toExternalForm(), true);
            ImageView view = new ImageView(image);
            view.setSmooth(true);
            view.setOpacity(slides.isEmpty() ? 1 : 0);
            image.progressProperty().addListener((obs, o, n) -> requestLayout());
            slides.add(view);
            motions.add(null);
        }
        photoLayer.setManaged(false);
        photoLayer.getChildren().addAll(slides);
        getChildren().add(photoLayer);

        Pane overlay = new Pane();
        overlay.getStyleClass().add("login-overlay");
        overlay.prefWidthProperty().bind(widthProperty());
        overlay.prefHeightProperty().bind(heightProperty());
        sparkles.prefWidthProperty().bind(widthProperty());
        sparkles.prefHeightProperty().bind(heightProperty());
        getChildren().add(overlay);
        if (effects) {
            // A soft band of light that sweeps across the photo every few seconds.
            sweep.setManaged(false);
            sweep.setMouseTransparent(true);
            sweep.setWidth(320);
            sweep.setRotate(18);
            sweep.setFill(new javafx.scene.paint.LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.TRANSPARENT), new Stop(0.5, Color.rgb(255, 240, 215, 0.16)), new Stop(1, Color.TRANSPARENT)));
            sweep.setOpacity(0);
            getChildren().add(sweep);
        }
        getChildren().add(sparkles);

        slideTimer.setOnFinished(e -> nextSlide());

        sparkleTimer = new AnimationTimer() {
            private long last = -1;
            @Override public void handle(long now) {
                if (last < 0) { last = now; return; }
                double dt = Math.min((now - last) / 1_000_000_000.0, 0.05);
                last = now;
                updateSparkles(dt, now / 1_000_000_000.0);
                if (effects) updateEffects(dt, now / 1_000_000_000.0);
            }
            @Override public void stop() { super.stop(); last = -1; }
        };

        // Start when the screen is shown, stop when it is replaced (e.g. after sign in).
        window = sceneProperty().flatMap(Scene::windowProperty);
        window.addListener((obs, oldWindow, newWindow) -> {
            if (newWindow != null) start(); else stop();
        });
    }

    private List<URL> findPhotos() {
        List<URL> found = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            URL url = LoginBackground.class.getResource("/login-bg-" + i + ".jpg");
            if (url == null) url = LoginBackground.class.getResource("/login-bg-" + i + ".png");
            if (url != null) found.add(url);
        }
        for (String name : EXTRA_PHOTOS) {   // more hotel photos, so the slideshow keeps changing
            URL url = LoginBackground.class.getResource(name);
            if (url != null && !found.contains(url)) found.add(url);
        }
        if (found.isEmpty()) {
            for (String name : FALLBACK_PHOTOS) {
                URL url = LoginBackground.class.getResource(name);
                if (url != null) found.add(url);
            }
        }
        return found;
    }

    public void start() {
        if (running) return;
        running = true;
        if (!slides.isEmpty()) {
            playMotion(current);
            if (slides.size() > 1) slideTimer.playFromStart();
        }
        sparkleTimer.start();
    }

    public void stop() {
        running = false;
        slideTimer.stop();
        for (Timeline t : motions) if (t != null) t.stop();
        sparkleTimer.stop();
    }

    // ---------- Slideshow ----------

    private void nextSlide() {
        if (!running || slides.size() < 2) return;
        int previous = current;
        current = (current + 1) % slides.size();
        ImageView incoming = slides.get(current);
        incoming.toFront();   // inside the photo layer, so the overlay and lights stay on top
        incoming.setOpacity(0);
        playMotion(current);

        FadeTransition fade = new FadeTransition(FADE_TIME, incoming);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_BOTH);
        fade.setOnFinished(e -> {
            slides.get(previous).setOpacity(0);
            Timeline old = motions.get(previous);
            if (old != null) old.stop();
        });
        fade.play();
        slideTimer.playFromStart();
    }

    /** Slow zoom and drift; direction changes for every slide so it never feels repetitive. */
    private void playMotion(int index) {
        ImageView view = slides.get(index);
        Timeline old = motions.get(index);
        if (old != null) old.stop();

        boolean zoomIn = random.nextBoolean();
        double startScale = zoomIn ? 1.07 : 1.17;
        double endScale = zoomIn ? 1.17 : 1.07;
        double w = getWidth() > 0 ? getWidth() : 1180;
        double h = getHeight() > 0 ? getHeight() : 760;
        // Drift stays inside the zoomed margin (plus room for the mouse parallax) so the photo always covers the screen.
        double dx = (random.nextDouble() - 0.5) * w * 0.04;
        double dy = (random.nextDouble() - 0.5) * h * 0.035;

        view.setScaleX(startScale);
        view.setScaleY(startScale);
        view.setTranslateX(-dx);
        view.setTranslateY(-dy);

        Duration length = slides.size() > 1 ? SLIDE_TIME.add(FADE_TIME).add(Duration.seconds(1)) : Duration.seconds(16);
        Timeline motion = new Timeline(new KeyFrame(length,
                new KeyValue(view.scaleXProperty(), endScale, Interpolator.EASE_BOTH),
                new KeyValue(view.scaleYProperty(), endScale, Interpolator.EASE_BOTH),
                new KeyValue(view.translateXProperty(), dx, Interpolator.EASE_BOTH),
                new KeyValue(view.translateYProperty(), dy, Interpolator.EASE_BOTH)));
        if (slides.size() == 1) {
            motion.setAutoReverse(true);
            motion.setCycleCount(Timeline.INDEFINITE);
        }
        motions.set(index, motion);
        motion.play();
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) return;
        photoLayer.resizeRelocate(0, 0, w, h);
        sweep.setHeight(h * 1.8);
        for (ImageView view : slides) {
            Image img = view.getImage();
            if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) continue;
            // "cover": fill the whole area, cropping the overflow (centred sideways, FOCUS_Y vertically).
            double scale = Math.max(w / img.getWidth(), h / img.getHeight());
            double fw = img.getWidth() * scale;
            double fh = img.getHeight() * scale;
            view.setFitWidth(fw);
            view.setFitHeight(fh);
            view.relocate((w - fw) / 2, (h - fh) * FOCUS_Y);
        }
    }

    // ---------- Mouse parallax and light sweep (sign-in screen) ----------

    /** Where the mouse is: -1 (left/top) to 1 (right/bottom). The photo drifts the other way. */
    public void pointer(double nx, double ny) {
        targetX = -Math.max(-1, Math.min(1, nx)) * 16;
        targetY = -Math.max(-1, Math.min(1, ny)) * 10;
    }

    private void updateEffects(double dt, double time) {
        double ease = Math.min(1, dt * 3.2);
        curX += (targetX - curX) * ease;
        curY += (targetY - curY) * ease;
        photoLayer.setTranslateX(curX);
        photoLayer.setTranslateY(curY);
        sparkles.setTranslateX(curX * 1.8);   // lights are "closer", so they move more
        sparkles.setTranslateY(curY * 1.8);

        double w = getWidth(), h = getHeight();
        double cycle = 9.0, pass = 2.6;
        double t = (time % cycle);
        if (t < pass) {
            double p = t / pass;
            double eased = p * p * (3 - 2 * p);
            sweep.setX(-500 + (w + 1000) * eased);
            sweep.setY(-h * 0.4);
            sweep.setOpacity(Math.sin(Math.PI * p));
        } else {
            sweep.setOpacity(0);
        }
    }

    // ---------- Floating lights ----------

    private static final class Sparkle {
        final Circle circle;
        double x, y, speed, sway, phase, baseOpacity, twinkle;
        Sparkle(Circle circle) { this.circle = circle; }
    }

    private void ensureSparkles(double w, double h) {
        int wanted = (int) Math.max(18, Math.min(60, (w * h) / 22_000));
        while (sparkleList.size() < wanted) {
            boolean bokeh = random.nextDouble() < 0.22;
            double r = bokeh ? 22 + random.nextDouble() * 40 : 1.4 + random.nextDouble() * 3.2;
            Color core = bokeh ? Color.rgb(255, 214, 160, 0.55) : Color.rgb(255, 236, 200, 0.95);
            Circle c = new Circle(r, new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, core), new Stop(bokeh ? 0.55 : 0.35, core.deriveColor(0, 1, 1, 0.45)),
                    new Stop(1, Color.TRANSPARENT)));
            c.setManaged(false);
            Sparkle s = new Sparkle(c);
            s.x = random.nextDouble() * w;
            s.y = random.nextDouble() * h;
            s.speed = bokeh ? 4 + random.nextDouble() * 8 : 10 + random.nextDouble() * 22;
            s.sway = 6 + random.nextDouble() * 18;
            s.phase = random.nextDouble() * Math.PI * 2;
            s.baseOpacity = bokeh ? 0.10 + random.nextDouble() * 0.12 : 0.25 + random.nextDouble() * 0.45;
            s.twinkle = 0.6 + random.nextDouble() * 1.6;
            sparkleList.add(s);
            sparkles.getChildren().add(c);
        }
    }

    private void updateSparkles(double dt, double time) {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) return;
        ensureSparkles(w, h);
        for (Sparkle s : sparkleList) {
            double r = s.circle.getRadius();
            s.y -= s.speed * dt;
            if (s.y < -r * 2) {
                s.y = h + r * 2;
                s.x = random.nextDouble() * w;
            }
            double x = s.x + Math.sin(time * 0.5 + s.phase) * s.sway;
            s.circle.setCenterX(x);
            s.circle.setCenterY(s.y);
            // Fade in near the bottom, out near the top, and twinkle gently.
            double edge = Math.min(1, Math.min(s.y / (h * 0.25), (h - s.y) / (h * 0.15)));
            double flicker = 0.75 + 0.25 * Math.sin(time * s.twinkle + s.phase);
            s.circle.setOpacity(Math.max(0, edge) * s.baseOpacity * flicker);
        }
    }
}
