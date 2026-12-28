package com.sit.campusevents.utils;

import com.sit.campusevents.models.EventStatus;
import javafx.scene.control.Alert;
import java.util.Locale;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Shared styling and alert helpers matching the frozen SIT Events interface.
 */
public final class UiHelper {

    public static final String ORANGE = "#E65B35";
    public static final String DARK_ORANGE = "#C74726";
    public static final String TEXT = "#292929";
    public static final String MUTED = "#777777";
    public static final String BORDER = "#DDDDDD";
    public static final String BACKGROUND = "#F5F5F5";

    private UiHelper() {
    }

    public static VBox createField(String labelText, Control input) {
        Label label = new Label(labelText);
        label.setStyle(
                "-fx-font-size: 12px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + TEXT + ";"
        );
        VBox field = new VBox(7, label, input);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    public static Label sectionHeading(String text) {
        Label label = new Label(text);
        label.setStyle(
                "-fx-font-size: 16px;"
                        + "-fx-font-weight: bold;"
                        + "-fx-text-fill: " + TEXT + ";"
        );
        return label;
    }

    public static Region separator() {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setMaxHeight(1);
        line.setStyle("-fx-background-color: " + BORDER + ";");
        return line;
    }

    public static void styleInput(Control input) {
        input.setStyle(
                "-fx-background-color: white;"
                        + "-fx-border-color: #BBBBBB;"
                        + "-fx-border-radius: 0;"
                        + "-fx-background-radius: 0;"
                        + "-fx-padding: 8;"
                        + "-fx-font-size: 13px;"
        );
        input.setPrefHeight(38);
        input.setMaxWidth(Double.MAX_VALUE);
    }

    public static void stylePrimaryButton(Button button) {
        button.setPrefHeight(38);
        button.setStyle(
                "-fx-background-color: " + ORANGE + ";"
                        + "-fx-text-fill: white;"
                        + "-fx-font-weight: bold;"
                        + "-fx-background-radius: 0;"
                        + "-fx-cursor: hand;"
        );
    }

    public static void styleSecondaryButton(Button button) {
        button.setPrefHeight(38);
        button.setStyle(
                "-fx-background-color: white;"
                        + "-fx-text-fill: " + TEXT + ";"
                        + "-fx-border-color: #BBBBBB;"
                        + "-fx-background-radius: 0;"
                        + "-fx-border-radius: 0;"
                        + "-fx-cursor: hand;"
        );
    }

    public static String activeNavButtonStyle() {
        return "-fx-background-color: #FFF0EA;"
                + "-fx-text-fill: " + DARK_ORANGE + ";"
                + "-fx-font-weight: bold;"
                + "-fx-border-color: transparent transparent transparent " + ORANGE + ";"
                + "-fx-border-width: 0 0 0 3;"
                + "-fx-background-radius: 0;"
                + "-fx-cursor: hand;";
    }

    public static String inactiveNavButtonStyle() {
        return "-fx-background-color: transparent;"
                + "-fx-text-fill: " + TEXT + ";"
                + "-fx-font-size: 13px;"
                + "-fx-border-color: transparent;"
                + "-fx-background-radius: 0;"
                + "-fx-cursor: hand;";
    }

    public static VBox createCard() {
        VBox card = new VBox(15);
        card.setStyle(
                "-fx-background-color: white;"
                        + "-fx-border-color: " + BORDER + ";"
                        + "-fx-background-radius: 0;"
                        + "-fx-border-radius: 0;"
        );
        return card;
    }

    public static void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static boolean confirmAction(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert.showAndWait().filter(btn -> btn == ButtonType.OK).isPresent();
    }

    public static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static Label createFieldErrorLabel() {
        Label lbl = new Label();
        lbl.setWrapText(true);
        lbl.setVisible(false);
        lbl.setManaged(false);
        lbl.setStyle("-fx-text-fill: #B42318; -fx-font-size: 11px;");
        return lbl;
    }

    public static void setFieldError(Label errorLabel, String message) {
        if (errorLabel == null) {
            return;
        }
        if (message == null || message.isBlank()) {
            errorLabel.setText("");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        } else {
            errorLabel.setText(message);
            errorLabel.setVisible(true);
            errorLabel.setManaged(true);
        }
    }

    public static VBox createField(String labelText, Control input, Label errorLabel) {
        Label label = new Label(labelText);
        label.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
        VBox field = new VBox(5, label, input, errorLabel);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    public static Label createFeedbackBanner() {
        Label banner = new Label();
        banner.setWrapText(true);
        banner.setMaxWidth(Double.MAX_VALUE);
        banner.setVisible(false);
        banner.setManaged(false);
        return banner;
    }

    public static void showErrorBanner(Label banner, String message) {
        if (banner == null) {
            return;
        }
        banner.setText(message);
        banner.setStyle(
                "-fx-background-color: #FEECEB;"
                        + "-fx-text-fill: #B42318;"
                        + "-fx-border-color: #F4C7C3;"
                        + "-fx-padding: 9 12;"
                        + "-fx-font-size: 12px;"
        );
        banner.setVisible(true);
        banner.setManaged(true);
    }

    public static void showSuccessBanner(Label banner, String message) {
        if (banner == null) {
            return;
        }
        banner.setText(message);
        banner.setStyle(
                "-fx-background-color: #EDF7EF;"
                        + "-fx-text-fill: #287343;"
                        + "-fx-border-color: #C9E4D0;"
                        + "-fx-padding: 9 12;"
                        + "-fx-font-size: 12px;"
        );
        banner.setVisible(true);
        banner.setManaged(true);
    }

    public static void clearBanner(Label banner) {
        if (banner == null) {
            return;
        }
        banner.setText("");
        banner.setVisible(false);
        banner.setManaged(false);
    }

    /**
     * Converts an internal {@link EventStatus} into its user-facing display label
     * (preserving PUBLISHED internally while showing "Announced" to users).
     */
    public static String formatEventStatus(EventStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case DRAFT -> "Draft";
            case PUBLISHED -> "Announced";
            case CANCELLED -> "Cancelled";
            case COMPLETED -> "Completed";
        };
    }

    public static String formatEventStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return "-";
        }
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        if ("ANNOUNCED".equals(normalized) || "PUBLISHED".equals(normalized)) {
            return "Announced";
        }
        try {
            return formatEventStatus(EventStatus.valueOf(normalized));
        } catch (IllegalArgumentException ex) {
            return rawStatus.trim();
        }
    }

    public static EventStatus parseEventStatusFilter(String filterLabel) {
        if (filterLabel == null || filterLabel.isBlank()) {
            return null;
        }
        String normalized = filterLabel.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(normalized)) {
            return null;
        }
        if ("ANNOUNCED".equals(normalized)) {
            return EventStatus.PUBLISHED;
        }
        return EventStatus.valueOf(normalized);
    }
}
