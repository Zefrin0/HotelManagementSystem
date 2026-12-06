import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.input.ScrollEvent;
import javafx.util.Duration;

/**
 * Smooth, eased mouse-wheel scrolling for a ScrollPane: each wheel step glides to its new
 * position instead of jumping. Scrollable things inside it (text areas, lists, tables, other
 * scroll panes) keep their own normal scrolling.
 */
public final class SmoothScroll {
    private SmoothScroll() { }

    /** How far one wheel step moves, compared with normal scrolling. */
    private static final double SPEED = 1.7;
    private static final Duration GLIDE = Duration.millis(450);

    public static void apply(ScrollPane scroll) {
        double[] target = {scroll.getVvalue()};
        Timeline glide = new Timeline();

        scroll.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.getDeltaY() == 0 || insideOtherScroller(event, scroll)) return;
            Node content = scroll.getContent();
            if (content == null || scroll.getViewportBounds() == null) return;
            double extra = content.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
            if (extra <= 0) return;

            // Start from where we are now unless a glide is already on its way.
            if (glide.getStatus() != javafx.animation.Animation.Status.RUNNING) target[0] = scroll.getVvalue();
            double step = event.getDeltaY() * SPEED / extra;
            target[0] = Math.max(0, Math.min(1, target[0] - step));

            glide.stop();
            glide.getKeyFrames().setAll(new KeyFrame(GLIDE,
                    new KeyValue(scroll.vvalueProperty(), target[0], Interpolator.SPLINE(0.25, 0.8, 0.3, 1))));
            glide.play();
            event.consume();
        });
    }

    /** True when the wheel is over something inside that scrolls by itself. */
    private static boolean insideOtherScroller(ScrollEvent event, ScrollPane outer) {
        if (!(event.getTarget() instanceof Node node)) return false;
        Parent p = node instanceof Parent parent ? parent : node.getParent();
        while (p != null && p != outer) {
            if (p instanceof ScrollPane || p instanceof TextArea || p instanceof ListView || p instanceof TableView) {
                return true;
            }
            p = p.getParent();
        }
        return false;
    }
}
