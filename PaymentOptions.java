import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Random;

/**
 * "Pay now" box on the receipt. Shown only after the front desk has approved the booking.
 * Methods: card, QR code (e-wallet), bank transfer, or pay at the front desk.
 *
 * DEMO ONLY: nothing is charged and no money moves. Only the last four card digits are kept.
 */
public final class PaymentOptions {
    private PaymentOptions() { }

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    static Node build(HotelData.Reservation r, double balance, Runnable onChange) {
        // Not approved yet: explain, no payment buttons.
        if (!r.approved) {
            Label title = new Label("Waiting for approval");
            title.getStyleClass().add("pay-title");
            Label text = new Label("The front desk will review your booking request. Payment options "
                    + "(card, QR code, bank transfer) appear here once it's approved.");
            text.getStyleClass().add("receipt-muted");
            text.setWrapText(true);
            text.setMinHeight(Region.USE_PREF_SIZE);
            ProgressIndicator spinner = new ProgressIndicator();
            spinner.setPrefSize(22, 22);
            HBox row = new HBox(12, spinner, new VBox(2, title, text));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().addAll("pay-box", "pay-pending");
            row.setId("payment-pending");
            return row;
        }
        // Approved and fully paid.
        if (balance <= 0) {
            Label title = new Label("Paid in full  ✓");
            title.getStyleClass().add("pay-title");
            Label text = new Label(r.paymentMethod == null || r.paymentMethod.isBlank()
                    ? "Nothing left to pay. See you soon!"
                    : "Paid with " + r.paymentMethod + ". See you soon!");
            text.getStyleClass().add("receipt-muted");
            VBox box = new VBox(2, title, text);
            box.getStyleClass().addAll("pay-box", "pay-done");
            box.setId("payment-done");
            return box;
        }

        // Approved with a balance: choose a method.
        Label title = new Label("Pay now  ·  " + Ui.money(balance));
        title.getStyleClass().add("pay-title");
        Label demo = new Label("Demo only — no real money is charged.");
        demo.getStyleClass().add("receipt-muted");

        StackPane panel = new StackPane();
        ToggleGroup group = new ToggleGroup();
        FlowPane methods = new FlowPane(6, 6);
        String[][] options = {
                {"Card", "pay-card"}, {"QR code", "pay-qr"}, {"Bank transfer", "pay-bank"}, {"At the front desk", "pay-desk"}};
        for (String[] option : options) {
            ToggleButton b = new ToggleButton(option[0]);
            b.setId(option[1]);
            b.setToggleGroup(group);
            b.getStyleClass().add("filter-chip");
            b.setMinWidth(Region.USE_PREF_SIZE);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true);
                Node content = switch (option[0]) {
                    case "Card" -> cardForm(r, balance, onChange);
                    case "QR code" -> qrPanel(r, balance, onChange);
                    case "Bank transfer" -> bankPanel(r, balance, onChange);
                    default -> deskPanel();
                };
                panel.getChildren().setAll(content);
                content.setOpacity(0);
                content.setTranslateY(8);
                FadeTransition f = new FadeTransition(Duration.millis(220), content);
                f.setToValue(1);
                TranslateTransition t = new TranslateTransition(Duration.millis(260), content);
                t.setToY(0);
                new ParallelTransition(f, t).play();
            });
            methods.getChildren().add(b);
        }
        ((ToggleButton) methods.getChildren().get(0)).fire();

        VBox box = new VBox(10, title, demo, methods, panel);
        box.getStyleClass().add("pay-box");
        box.setId("payment-options");
        return box;
    }

    // =================================================================
    // Methods
    // =================================================================

    private static Node cardForm(HotelData.Reservation r, double balance, Runnable onChange) {
        TextField number = field("Card number", "1234 5678 9012 3456", "card-number");
        TextField name = field("Name on card", "As shown on the card", "card-name");
        TextField expiry = field("Expiry", "MM/YY", "card-expiry");
        TextField cvc = field("CVC", "123", "card-cvc");
        // Group the card number in fours as the guest types.
        number.textProperty().addListener((obs, o, n) -> {
            String digits = n.replaceAll("\\D", "");
            if (digits.length() > 19) digits = digits.substring(0, 19);
            String grouped = digits.replaceAll("(.{4})(?!$)", "$1 ");
            if (!grouped.equals(n)) number.setText(grouped);
        });
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        Button pay = new Button("Pay " + Ui.money(balance));
        pay.getStyleClass().add("pill-primary-small");
        pay.setId("card-pay");
        pay.setOnAction(e -> {
            String digits = number.getText().replaceAll("\\D", "");
            if (digits.length() < 13 || !luhn(digits)) { error.setText("Check the card number."); return; }
            if (name.getText().isBlank()) { error.setText("Enter the name on the card."); return; }
            if (!validExpiry(expiry.getText().trim())) { error.setText("Use a future expiry date, like 08/29."); return; }
            if (!cvc.getText().trim().matches("\\d{3,4}")) { error.setText("The CVC is 3 or 4 digits."); return; }
            processing(pay, () -> record(r, balance, "Card ending " + digits.substring(digits.length() - 4), onChange));
        });

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(labelled("Card number", number), 0, 0, 2, 1);
        grid.add(labelled("Name on card", name), 0, 1, 2, 1);
        grid.add(labelled("Expiry", expiry), 0, 2);
        grid.add(labelled("CVC", cvc), 1, 2);
        ColumnConstraints c = new ColumnConstraints();
        c.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c, c);
        return new VBox(10, grid, error, pay);
    }

    private static Node qrPanel(HotelData.Reservation r, double balance, Runnable onChange) {
        Canvas qr = demoQr(r.id, 168);
        StackPane qrBox = new StackPane(qr);
        qrBox.getStyleClass().add("qr-box");
        qrBox.setMaxSize(188, 188);
        Label how = new Label("Scan with your e-wallet app (GCash, Maya, or your bank app), pay "
                + Ui.money(balance) + ", then tap “I've paid”.");
        how.getStyleClass().add("receipt-muted");
        how.setWrapText(true);
        how.setMinHeight(Region.USE_PREF_SIZE);
        Label note = new Label("Sample code for the demo — it won't charge anything.");
        note.getStyleClass().add("receipt-muted");
        Button paid = new Button("I've paid");
        paid.getStyleClass().add("pill-primary-small");
        paid.setId("qr-paid");
        paid.setOnAction(e -> processing(paid, () -> record(r, balance, "QR code (e-wallet)", onChange)));
        VBox text = new VBox(8, how, note, paid);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(16, qrBox, text);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node bankPanel(HotelData.Reservation r, double balance, Runnable onChange) {
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(6);
        String[][] rows = {
                {"Account name", "Senior Developers Hotel"},
                {"Account number", "0000-0000-0000 (sample)"},
                {"Amount", Ui.money(balance)},
                {"Reference", "HMS-" + r.id}};
        for (int i = 0; i < rows.length; i++) {
            Label k = new Label(rows[i][0]);
            k.getStyleClass().add("receipt-label");
            Label v = new Label(rows[i][1]);
            v.getStyleClass().add("receipt-value");
            g.addRow(i, k, v);
        }
        Label hint = new Label("Put the reference in your transfer so we can match it to your booking.");
        hint.getStyleClass().add("receipt-muted");
        hint.setWrapText(true);
        Button sent = new Button("I've sent the transfer");
        sent.getStyleClass().add("pill-primary-small");
        sent.setId("bank-sent");
        sent.setOnAction(e -> processing(sent, () -> record(r, balance, "Bank transfer (ref HMS-" + r.id + ")", onChange)));
        return new VBox(10, g, hint, sent);
    }

    private static Node deskPanel() {
        Label text = new Label("Prefer to pay in person? Pay by cash or card at the front desk when you check in. "
                + "Nothing else to do now.");
        text.getStyleClass().add("receipt-muted");
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE);
        return text;
    }

    // =================================================================
    // Helpers
    // =================================================================

    /** Short "Processing..." moment, then run the payment. */
    private static void processing(Button button, Runnable then) {
        button.setDisable(true);
        String old = button.getText();
        button.setText("Processing…");
        PauseTransition wait = new PauseTransition(Duration.millis(900));
        wait.setOnFinished(e -> {
            button.setText(old);
            then.run();
        });
        wait.play();
    }

    private static void record(HotelData.Reservation r, double amount, String method, Runnable onChange) {
        r.payment += amount;
        r.paymentMethod = method;
        r.paidAt = LocalDateTime.now().format(WHEN);
        DataStore.save();
        onChange.run();
    }

    private static TextField field(String name, String prompt, String id) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        f.setId(id);
        f.getStyleClass().add("pay-field");
        f.setAccessibleText(name);
        return f;
    }

    private static VBox labelled(String caption, Node control) {
        Label l = new Label(caption);
        l.getStyleClass().add("field-label");
        return new VBox(4, l, control);
    }

    /** Standard card-number checksum. */
    static boolean luhn(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    static boolean validExpiry(String text) {
        if (!text.matches("(0[1-9]|1[0-2])/\\d{2}")) return false;
        YearMonth ym = YearMonth.of(2000 + Integer.parseInt(text.substring(3)), Integer.parseInt(text.substring(0, 2)));
        return !ym.isBefore(YearMonth.now());
    }

    /** A QR-style picture for the demo (not a real, scannable payment code). */
    private static Canvas demoQr(int seed, double size) {
        int n = 25;
        double cell = size / n;
        Canvas canvas = new Canvas(size, size);
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, size, size);
        Random random = new Random(seed * 7919L);
        g.setFill(Color.web("#111111"));
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                boolean finder = (x < 8 && y < 8) || (x >= n - 8 && y < 8) || (x < 8 && y >= n - 8);
                if (!finder && random.nextDouble() < 0.48) g.fillRect(x * cell, y * cell, cell, cell);
            }
        }
        for (int[] corner : new int[][]{{0, 0}, {n - 7, 0}, {0, n - 7}}) {
            double x = corner[0] * cell, y = corner[1] * cell;
            g.fillRect(x, y, 7 * cell, 7 * cell);
            g.setFill(Color.WHITE);
            g.fillRect(x + cell, y + cell, 5 * cell, 5 * cell);
            g.setFill(Color.web("#111111"));
            g.fillRect(x + 2 * cell, y + 2 * cell, 3 * cell, 3 * cell);
        }
        return canvas;
    }
}
