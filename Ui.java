import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Shared JavaFX presentation helpers; hotel records remain in HotelData. */
public final class Ui {
    private Ui() { }

    public static String stylesheet() {
        return Objects.requireNonNull(Ui.class.getResource("/hotel.css"),
                "Missing hotel.css resource").toExternalForm();
    }

    public static void applyStyles(Scene scene) {
        scene.getStylesheets().add(stylesheet());
    }

    public static VBox header(String title, String subtitle) {
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");
        heading.setWrapText(true);
        VBox header = new VBox(6, heading);
        if (subtitle != null) {
            Label description = new Label(subtitle);
            description.getStyleClass().add("subtitle");
            header.getChildren().add(description);
        }
        return header;
    }

    public static void page(VBox page, String title) {
        page.getStyleClass().add("page");
        page.setSpacing(24);
        page.getChildren().add(header(title, null));
    }

    public static Button button(String text, String id, boolean primary, Runnable action) {
        Button button = new Button(text);
        button.setId(id);
        if (primary) button.getStyleClass().add("primary-button");
        button.setOnAction(event -> action.run());
        return button;
    }

    public static FlowPane actions(Button... buttons) {
        FlowPane actions = new FlowPane(10, 10);
        actions.getChildren().addAll(buttons);
        return actions;
    }

    public static <T> TableView<T> table(String id) {
        TableView<T> table = new TableView<>();
        table.setId(id);
        table.setEditable(false);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setPlaceholder(new Label("No records to display."));
        table.setMinHeight(340);   // always room for several rows, even on short windows
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    public static <T, V> TableColumn<T, V> column(
            String title, double width, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        // Wide enough for the header text (no "Check-..."), but still able to shrink a little.
        column.setMinWidth(Math.min(width, Math.max(70, title.length() * 8 + 30)));
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        return column;
    }

    public static <T> TableColumn<T, Double> moneyColumn(
            String title, double width, Function<T, Double> value) {
        TableColumn<T, Double> column = column(title, width, value);
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(Double amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty || amount == null ? null : money(amount));
                setGraphic(null);
            }
        });
        return column;
    }

    public static <T> TableColumn<T, String> statusColumn(
            String title, double width, Function<T, String> value) {
        TableColumn<T, String> column = column(title, width, value);
        column.setMinWidth(132);
        column.setCellFactory(ignored -> new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                setText(null);
                if (empty || status == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(status);
                String style = switch (status) {
                    case "Available", "Checked In" -> "status-green";
                    case "Reserved" -> "status-amber";
                    case "Occupied" -> "status-blue";
                    default -> "status-neutral";
                };
                badge.getStyleClass().setAll("status-badge", style);
                setGraphic(badge);
            }
        });
        return column;
    }

    /** Room statuses staff can choose from. */
    public static final String[] ROOM_STATUSES = {"Available", "Reserved", "Occupied", "Maintenance"};

    /**
     * Status column where each status tag is a small menu: click it to change the status.
     * {@code onChange} receives the row and the chosen status.
     */
    public static <T> TableColumn<T, String> editableStatusColumn(
            String title, double width, Function<T, String> value, String[] options,
            java.util.function.BiConsumer<T, String> onChange) {
        TableColumn<T, String> column = column(title, width, value);
        column.setMinWidth(150);
        column.setCellFactory(ignored -> new TableCell<>() {
            private final MenuButton menu = new MenuButton();
            {
                for (String option : options) {
                    MenuItem item = new MenuItem(option);
                    item.setOnAction(e -> {
                        T row = getTableRow() == null ? null : getTableRow().getItem();
                        if (row != null && !option.equals(getItem())) onChange.accept(row, option);
                    });
                    menu.getItems().add(item);
                }
                menu.setTooltip(new Tooltip("Click to change the status"));
            }

            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                setText(null);
                if (empty || status == null) {
                    setGraphic(null);
                    return;
                }
                menu.setText(status);
                String style = switch (status) {
                    case "Available", "Checked In" -> "status-green";
                    case "Reserved" -> "status-amber";
                    case "Occupied" -> "status-blue";
                    default -> "status-neutral";
                };
                menu.getStyleClass().setAll("menu-button", "status-badge", "status-menu", style);
                setGraphic(menu);
            }
        });
        return column;
    }

    /** Short money for small tiles: ₱547k, ₱1.2M, ₱950. */
    public static String shortMoney(double amount) {
        double a = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";
        if (a >= 1_000_000) return sign + String.format("\u20b1%.1fM", a / 1_000_000).replace(".0M", "M");
        if (a >= 10_000) return sign + String.format("\u20b1%.0fk", a / 1000);
        if (a >= 1000) return sign + String.format("\u20b1%.1fk", a / 1000).replace(".0k", "k");
        return sign + String.format("\u20b1%.0f", a);
    }

    /** Retain object selection and the user's sort order when refreshing records. */
    public static <T> void refresh(TableView<T> table, java.util.Collection<T> records) {
        T selected = table.getSelectionModel().getSelectedItem();
        table.getItems().setAll(records);
        table.sort();
        if (selected != null && records.contains(selected)) {
            table.getSelectionModel().select(selected);
        }
    }

    public static String money(double amount) {
        return String.format("₱%,.2f", amount);
    }

    public static void prepareDialog(Dialog<?> dialog, Node owner) {
        if (owner.getScene() != null && owner.getScene().getWindow() != null) {
            dialog.initOwner(owner.getScene().getWindow());
        }
        dialog.getDialogPane().getStylesheets().add(stylesheet());
        dialog.getDialogPane().getStyleClass().add("hotel-dialog");
        // Customer pages: pass the light/dark theme on, so pop-ups match the Apple-style pages.
        if (owner.getScene() != null) {
            var rootClasses = owner.getScene().getRoot().getStyleClass();
            for (String theme : new String[]{"theme-dark", "theme-light"}) {
                if (rootClasses.contains(theme)) dialog.getDialogPane().getStyleClass().addAll(theme, "apple-dialog");
            }
            // Let each button grow to fit its label instead of cutting it to "...".
            dialog.setOnShowing(e -> {
                for (ButtonType type : dialog.getDialogPane().getButtonTypes()) {
                    javafx.scene.Node b = dialog.getDialogPane().lookupButton(type);
                    if (b instanceof Button button) {
                        button.setMinWidth(Region.USE_PREF_SIZE);
                        ButtonBar.setButtonUniformSize(button, false);
                    }
                }
            });
        }
        dialog.setHeaderText(null);
    }

    public static void message(Node owner, String message) {
        // Customer pages: a notification that slides in and hides itself.
        StackPane customer = Toast.customerRoot(owner);
        if (customer != null) {
            Toast.show(customer, message);
            return;
        }
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setTitle("Hotel Management System");
        prepareDialog(alert, owner);
        boolean problem = Toast.looksLikeProblem(message);
        sheet(alert, problem ? "Please check" : "Done", message, problem ? "sheet-icon-warn" : "sheet-icon-ok", problem ? "!" : "\u2713");
        ((Button) alert.getDialogPane().lookupButton(ButtonType.OK)).getStyleClass().add("sheet-primary");
        alert.showAndWait();
    }

    /** A clean pop-up body: round icon, bold title, the message (no blue "?" picture, no header). */
    private static void sheet(Alert alert, String title, String message, String iconStyle, String iconText) {
        alert.setGraphic(null);
        alert.setHeaderText(null);
        javafx.scene.shape.SVGPath symbol = new javafx.scene.shape.SVGPath();
        symbol.setContent(switch (iconStyle) {
            case "sheet-icon-ok" -> "M9,16.2 L4.8,12 3.4,13.4 9,19 21,7 19.6,5.6 Z";
            case "sheet-icon-ask" -> "M11,17 h2 v2 h-2 Z M12,5 c2.2,0 4,1.6 4,3.7 0,1.6 -0.9,2.4 -1.9,3.1 -0.8,0.6 -1.1,0.9 -1.1,1.7 V14 h-2 v-0.7 c0,-1.5 0.7,-2.2 1.6,-2.8 0.8,-0.6 1.4,-1 1.4,-1.8 0,-1 -0.9,-1.7 -2,-1.7 -1.1,0 -2,0.8 -2,1.9 H8 C8,6.7 9.8,5 12,5 Z";
            default -> "M12,2 L23,21 H1 Z M11,9 v6 h2 V9 Z M11,17 v2 h2 v-2 Z";   // warning triangle
        });
        symbol.getStyleClass().add("sheet-symbol");
        javafx.scene.layout.StackPane icon = new javafx.scene.layout.StackPane(new javafx.scene.Group(symbol));
        icon.getStyleClass().addAll("sheet-icon", iconStyle);
        icon.setMinSize(44, 44);
        icon.setMaxSize(44, 44);
        Label heading = new Label(title);
        heading.getStyleClass().add("sheet-heading");
        Label body = new Label(message);
        body.getStyleClass().add("sheet-body");
        body.setWrapText(true);
        body.setMinHeight(Region.USE_PREF_SIZE);
        body.setMaxWidth(420);
        VBox words = new VBox(6, heading, body);
        HBox content = new HBox(14, icon, words);
        content.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        content.setPadding(new javafx.geometry.Insets(6, 4, 4, 4));
        alert.getDialogPane().setContent(content);   // getContentText() still returns the message
        alert.getDialogPane().setPrefWidth(540);
        alert.getDialogPane().getStyleClass().add("clean-sheet");
    }

    public static boolean confirm(Node owner, String title, String message) {
        return confirm(owner, title, message, null);
    }

    /** A question with an optional details box (label -> value rows), e.g. the booking being cancelled. */
    public static boolean confirm(Node owner, String title, String message, java.util.Map<String, String> details) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.setTitle(title);
        prepareDialog(alert, owner);
        String t = title.toLowerCase(java.util.Locale.ROOT);
        boolean danger = t.contains("cancel") || t.contains("delete") || t.contains("remove") || t.contains("end")
                || (t.contains("block") && !t.contains("unblock"));
        sheet(alert, title.endsWith("?") ? title : title + "?", message, danger ? "sheet-icon-danger" : "sheet-icon-ask",
                danger ? "!" : "?");
        if (details != null && !details.isEmpty()) {
            GridPane grid = new GridPane();
            grid.setHgap(18);
            grid.setVgap(6);
            int row = 0;
            for (java.util.Map.Entry<String, String> e : details.entrySet()) {
                Label k = new Label(e.getKey());
                k.getStyleClass().add("sheet-detail-key");
                k.setMinWidth(Region.USE_PREF_SIZE);   // never "Booking to..."
                Label v = new Label(e.getValue());
                v.getStyleClass().add("sheet-detail-value");
                v.setWrapText(true);
                v.setMinHeight(Region.USE_PREF_SIZE);
                grid.addRow(row++, k, v);
            }
            grid.getStyleClass().add("sheet-details");
            HBox content = (HBox) alert.getDialogPane().getContent();
            ((VBox) content.getChildren().get(1)).getChildren().add(grid);
        }
        // Clear words on the buttons: the action itself, and a way out.
        Button yes = (Button) alert.getDialogPane().lookupButton(ButtonType.YES);
        Button no = (Button) alert.getDialogPane().lookupButton(ButtonType.NO);
        yes.setText(sentence(title));
        yes.getStyleClass().add(danger ? "sheet-danger" : "sheet-primary");
        no.setText(!danger ? "Not now" : t.startsWith("cancel reservation") ? "Keep reservation" : "Go back");
        no.getStyleClass().add("sheet-secondary");
        // Way out on the left, the action on the right (like most professional apps).
        if (alert.getDialogPane().lookup(".button-bar") instanceof ButtonBar bar) bar.setButtonOrder("U+NY");
        if (danger) {   // the safe choice is the default for anything that can't be undone
            yes.setDefaultButton(false);
            no.setDefaultButton(true);
        }
        return alert.showAndWait().filter(ButtonType.YES::equals).isPresent();
    }
    /** The button text: the title itself (e.g. "Cancel Reservation", "Remove Lea Tan"). */
    private static String sentence(String title) {
        String clean = title.replace("?", "").replaceAll("\\s*#\\d+", "").trim();
        return clean.isEmpty() ? "Yes" : clean;
    }

    public static Optional<String> input(Node owner, String prompt) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Hotel Management System");
        dialog.setContentText(prompt);
        prepareDialog(dialog, owner);
        return dialog.showAndWait();
    }

    public static GridPane form() {
        GridPane form = new GridPane();
        form.setHgap(18);
        form.setVgap(14);
        form.getStyleClass().add("form");
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(120);
        form.getColumnConstraints().add(labels);
        return form;
    }

    public static void field(GridPane form, int row, String label, TextField field, String id) {
        field.setId(id);
        field.setPrefColumnCount(22);
        Label heading = new Label(label);
        heading.setLabelFor(field);
        form.addRow(row, heading, field);
        GridPane.setHgrow(field, Priority.ALWAYS);
    }

    public static boolean showForm(Node owner, String title, GridPane form) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        prepareDialog(dialog, owner);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialog.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }
}
