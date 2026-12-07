import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Announcement bar under the top bar on every staff page. The administrator writes the text
 * ("Edit"); everyone else reads it and can hide it for now. Saved by DataStore.
 */
public class AnnouncementBar extends StackPane {
    private final Main main;
    private final Label text = new Label();
    private final Label meta = new Label();
    private final HBox bar;
    private boolean hidden;

    private static final String MEGAPHONE = "M3,10 v4 a1,1 0 0,0 1,1 h2 l1.5,5 h2.5 l-1.5,-5 h1.5 l7,4 V5 l-7,4 H4 a1,1 0 0,0 -1,1 Z "
            + "M20,9 a3,3 0 0,1 0,6 Z";

    public AnnouncementBar(Main main) {
        this.main = main;
        getStyleClass().add("announcement");
        boolean admin = main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER;

        SVGPath icon = new SVGPath();
        icon.setContent(MEGAPHONE);
        icon.getStyleClass().add("announce-icon");
        icon.setScaleX(0.75);
        icon.setScaleY(0.75);
        StackPane badge = new StackPane(new Group(icon));
        badge.getStyleClass().add("announce-badge");
        badge.setMinSize(30, 30);
        badge.setMaxSize(30, 30);

        Label eyebrow = new Label("ANNOUNCEMENT");
        eyebrow.getStyleClass().add("announce-eyebrow");
        text.getStyleClass().add("announce-text");
        text.setWrapText(true);
        text.setId("announcement-text");
        meta.getStyleClass().add("announce-meta");
        HBox line = new HBox(10, eyebrow, meta);
        line.setAlignment(Pos.CENTER_LEFT);
        VBox words = new VBox(2, line, text);
        HBox.setHgrow(words, Priority.ALWAYS);

        bar = new HBox(12, badge, words);
        bar.setAlignment(Pos.CENTER_LEFT);
        if (admin) {
            Button edit = new Button("Edit");
            edit.getStyleClass().add("announce-button");
            edit.setId("announcement-edit");
            edit.setOnAction(e -> edit());
            bar.getChildren().add(edit);
        } else {
            Button close = new Button("✕");
            close.getStyleClass().add("announce-close");
            close.setTooltip(new Tooltip("Hide for now"));
            close.setOnAction(e -> hide());
            bar.getChildren().add(close);
        }
        bar.setPadding(new Insets(10, 24, 10, 24));
        getChildren().add(bar);
        refresh();
    }

    private void refresh() {
        String msg = StaffData.announcement == null ? "" : StaffData.announcement.trim();
        boolean admin = main.getRole() == Role.ADMIN || main.getRole() == Role.MANAGER;
        boolean show = !hidden && (!msg.isEmpty() || admin);
        setVisible(show);
        setManaged(show);
        text.setText(msg.isEmpty() ? "No announcement right now. Click Edit to post one for all staff." : msg);
        text.getStyleClass().remove("empty");
        if (msg.isEmpty()) text.getStyleClass().add("empty");
        String when = "";
        try {
            when = LocalDate.parse(StaffData.announcementAt).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
        } catch (Exception ignored) {
            // no date
        }
        meta.setText(msg.isEmpty() ? "" : "Posted by " + StaffData.announcementBy + (when.isEmpty() ? "" : "  ·  " + when));
    }

    private void hide() {
        FadeTransition fade = new FadeTransition(Duration.millis(220), this);
        fade.setToValue(0);
        fade.setOnFinished(e -> {
            hidden = true;
            refresh();
            setOpacity(1);
        });
        fade.play();
    }

    /** Admin: write or clear the announcement. */
    private void edit() {
        TextArea area = new TextArea(StaffData.announcement);
        area.setWrapText(true);
        area.setPrefRowCount(4);
        area.setPromptText("e.g. Staff meeting on Friday at 3 PM in the lobby.");
        area.setId("announcement-input");
        Label title = new Label("Announcement for all staff");
        title.getStyleClass().add("sheet-title");
        Label hint = new Label("Shown at the top of every staff page. Leave it empty to remove it.");
        hint.getStyleClass().add("sheet-sub");
        hint.setWrapText(true);
        VBox content = new VBox(12, title, hint, area);
        content.setPrefWidth(480);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Announcement");
        Ui.prepareDialog(dialog, this);
        dialog.getDialogPane().getStyleClass().add("sheet");
        dialog.getDialogPane().setContent(content);
        ButtonType post = new ButtonType("Post", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE), post);
        if (dialog.showAndWait().filter(b -> b == post).isEmpty()) return;

        StaffData.announcement = area.getText() == null ? "" : area.getText().trim();
        StaffData.Staff me = StaffData.forAccount(main.getSignedInUser());
        StaffData.announcementBy = me != null ? me.name() : "Administrator";
        StaffData.announcementAt = LocalDate.now().toString();
        DataStore.save();
        refresh();
        // A little flash so it's clear it changed.
        bar.setOpacity(0.3);
        FadeTransition fade = new FadeTransition(Duration.millis(400), bar);
        fade.setToValue(1);
        fade.play();
    }
}
