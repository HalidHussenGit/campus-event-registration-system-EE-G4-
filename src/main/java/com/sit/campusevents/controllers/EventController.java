package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.services.EventManager;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class EventController {

    private static final String ORANGE = "#E65B35";
    private static final String TEXT = "#292929";
    private static final String BORDER = "#DDDDDD";

    private final long organizerId;

    private final EventManager eventManager = new EventManager();
    private final CampusLocationDAO locationDAO = new CampusLocationDAO();

private final BorderPane root = new BorderPane();
    private final TextField titleField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();

    private final TextArea descriptionArea = new TextArea();

    private final TextField capacityField = new TextField();

    private final DatePicker startDatePicker = new DatePicker();
    private final DatePicker endDatePicker = new DatePicker();
    private final DatePicker deadlineDatePicker = new DatePicker();

    private final TextField startTimeField = new TextField();
    private final TextField endTimeField = new TextField();
    private final TextField deadlineTimeField = new TextField();

    private final ListView<CampusLocation> locationList =
            new ListView<>();

    public EventController(long organizerId) {

    this.organizerId = organizerId;

    root.setStyle("-fx-background-color: #F5F5F5;");

    // Main content that will scroll
    VBox pageContent = new VBox(20);
    pageContent.setPadding(new Insets(30));

    pageContent.getChildren().addAll(
            createHeader(),
            createEventForm()
    );

    ScrollPane scrollPane = new ScrollPane(pageContent);

    scrollPane.setFitToWidth(true);
    scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    scrollPane.setPannable(true);

    scrollPane.setStyle(
            "-fx-background: #F5F5F5;" +
            "-fx-background-color: #F5F5F5;"
    );

    root.setCenter(scrollPane);

    // Keep the action buttons visible at the bottom
    HBox actions = createActionButtons();

    actions.setPadding(new Insets(12, 30, 16, 30));
    actions.setAlignment(Pos.CENTER_LEFT);

    actions.setStyle(
            "-fx-background-color: white;" +
            "-fx-border-color: #DDDDDD transparent transparent transparent;"
    );

    root.setBottom(actions);

    loadCampusLocations();
}

    public Parent getView() {
        return root;
    }

    // PAGE HEADER
    private VBox createHeader() {

        Label heading = new Label("Create New Event");

        heading.setStyle(
                "-fx-font-size: 25px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        Label subtitle = new Label(
                "Create and schedule an event at Shaggar Institute of Technology."
        );

        subtitle.setStyle(
                "-fx-text-fill: #777777;" +
                "-fx-font-size: 13px;"
        );

        return new VBox(6, heading, subtitle);
    }

    // EVENT FORM
    private VBox createEventForm() {

        VBox form = new VBox(17);

        form.setPadding(new Insets(25));

        form.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: " + BORDER + ";"
        );

        Label basicHeading = sectionHeading("Event Information");

        titleField.setPromptText("Enter event title");
        styleInput(titleField);

        categoryBox.setItems(FXCollections.observableArrayList(
                "Academic",
                "Technology",
                "Workshop",
                "Seminar",
                "Conference",
                "Cultural",
                "Sports",
                "Other"
        ));

        categoryBox.setPromptText("Select event category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        styleInput(categoryBox);

        HBox basicRow = new HBox(
                20,
                createField("Event Title", titleField),
                createField("Category", categoryBox)
        );

        HBox.setHgrow(basicRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(basicRow.getChildren().get(1), Priority.ALWAYS);

        descriptionArea.setPromptText(
                "Describe the event, its purpose and activities..."
        );

        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);
        styleInput(descriptionArea);

        Label scheduleHeading = sectionHeading("Event Schedule");

        startDatePicker.setPromptText("Start date");
        endDatePicker.setPromptText("End date");
        deadlineDatePicker.setPromptText("Registration deadline");

        startTimeField.setPromptText("09:00");
        endTimeField.setPromptText("17:00");
        deadlineTimeField.setPromptText("23:59");

        styleInput(startDatePicker);
        styleInput(endDatePicker);
        styleInput(deadlineDatePicker);

        styleInput(startTimeField);
        styleInput(endTimeField);
        styleInput(deadlineTimeField);

        HBox startRow = new HBox(
                15,
                createField("Start Date", startDatePicker),
                createField("Start Time (HH:mm)", startTimeField)
        );

        HBox endRow = new HBox(
                15,
                createField("End Date", endDatePicker),
                createField("End Time (HH:mm)", endTimeField)
        );

        HBox deadlineRow = new HBox(
                15,
                createField("Registration Deadline", deadlineDatePicker),
                createField("Deadline Time (HH:mm)", deadlineTimeField)
        );

        for (HBox row : List.of(startRow, endRow, deadlineRow)) {
            HBox.setHgrow(row.getChildren().get(0), Priority.ALWAYS);
            HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
        }

        Label capacityHeading = sectionHeading("Registration Capacity");

        capacityField.setPromptText("Maximum number of attendees");
        styleInput(capacityField);

        VBox capacitySection = createField(
                "Maximum Event Capacity",
                capacityField
        );

        Label venueHeading = sectionHeading("SIT Campus Locations");

        Label venueDescription = new Label(
                "Select one or more locations for this event. "
                + "You can select multiple locations."
        );

        venueDescription.setStyle("-fx-text-fill: #777777;");

        locationList.getSelectionModel().setSelectionMode(
                SelectionMode.MULTIPLE
        );

       locationList.setPrefHeight(230);
        locationList.setMinHeight(160);
        locationList.setMaxHeight(230);
        locationList.setStyle(
                "-fx-border-color: " + BORDER + ";" +
                "-fx-background-radius: 0;"
        );

        VBox locationSection = new VBox(
                8,
                venueDescription,
                locationList
        );

        form.getChildren().addAll(
                basicHeading,
                basicRow,
                createField("Description", descriptionArea),

                separator(),
                scheduleHeading,
                startRow,
                endRow,
                deadlineRow,

                separator(),
                capacityHeading,
                capacitySection,

                separator(),
                venueHeading,
                locationSection
        );

        return form;
    }

    // LOAD REAL CAMPUS LOCATIONS
    private void loadCampusLocations() {

        try {

            List<CampusLocation> locations =
                    locationDAO.getAllActiveLocations();

            locationList.getItems().setAll(locations);

            if (locations.isEmpty()) {

                locationList.setPlaceholder(
                        new Label("No active SIT locations found.")
                );
            }

        } catch (SQLException exception) {

            locationList.setPlaceholder(
                    new Label("Unable to load campus locations.")
            );

            showAlert(
                    Alert.AlertType.ERROR,
                    "Could not retrieve SIT campus locations:\n"
                            + exception.getMessage()
            );
        }
    }

    // SAVE BUTTONS
    private HBox createActionButtons() {

        Button draftButton = new Button("Save as Draft");
        Button publishButton = new Button("Publish Event");

        styleSecondaryButton(draftButton);
        stylePrimaryButton(publishButton);

        draftButton.setOnAction(event ->
                saveEvent(EventStatus.DRAFT)
        );

        publishButton.setOnAction(event ->
                saveEvent(EventStatus.PUBLISHED)
        );

        HBox buttons = new HBox(
                12,
                draftButton,
                publishButton
        );

        buttons.setPadding(new Insets(0, 0, 25, 0));

        return buttons;
    }

    // CREATE EVENT
    private void saveEvent(EventStatus status) {

        try {

            if (startDatePicker.getValue() == null ||
                    endDatePicker.getValue() == null ||
                    deadlineDatePicker.getValue() == null) {

                throw new IllegalArgumentException(
                        "Please select all event dates."
                );
            }

            int capacity;

            try {
                capacity = Integer.parseInt(
                        capacityField.getText().trim()
                );
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(
                        "Enter a valid event capacity."
                );
            }

            LocalDateTime start = LocalDateTime.of(
                    startDatePicker.getValue(),
                    LocalTime.parse(startTimeField.getText().trim())
            );

            LocalDateTime end = LocalDateTime.of(
                    endDatePicker.getValue(),
                    LocalTime.parse(endTimeField.getText().trim())
            );

            LocalDateTime deadline = LocalDateTime.of(
                    deadlineDatePicker.getValue(),
                    LocalTime.parse(deadlineTimeField.getText().trim())
            );

            List<Long> selectedLocationIds = new ArrayList<>();

            for (CampusLocation location :
                    locationList.getSelectionModel().getSelectedItems()) {

                selectedLocationIds.add(location.getLocationId());
            }

            Event event = new Event(
                    organizerId,
                    titleField.getText(),
                    descriptionArea.getText(),
                    categoryBox.getValue(),
                    start,
                    end,
                    deadline,
                    capacity
            );

            event.setLocationIds(selectedLocationIds);
            event.setEventStatus(status);

            eventManager.createEvent(event);

            showAlert(
                    Alert.AlertType.INFORMATION,
                    "Event created successfully!\n"
                            + "Event ID: " + event.getEventId()
                            + "\nStatus: " + status
            );

            clearForm();

        } catch (IllegalArgumentException exception) {

            showAlert(
                    Alert.AlertType.WARNING,
                    exception.getMessage()
            );

        } catch (SQLException exception) {

            showAlert(
                    Alert.AlertType.ERROR,
                    "Could not save the event:\n"
                            + exception.getMessage()
            );

            exception.printStackTrace();

        } catch (java.time.format.DateTimeParseException exception) {

            showAlert(
                    Alert.AlertType.WARNING,
                    "Enter times in HH:mm format, for example 09:30."
            );
        }
    }

    // RESET FORM
    private void clearForm() {

        titleField.clear();
        descriptionArea.clear();
        capacityField.clear();

        categoryBox.setValue(null);

        startDatePicker.setValue(null);
        endDatePicker.setValue(null);
        deadlineDatePicker.setValue(null);

        startTimeField.clear();
        endTimeField.clear();
        deadlineTimeField.clear();

        locationList.getSelectionModel().clearSelection();
    }

    // UI HELPERS
    private VBox createField(String labelText, Control input) {

        Label label = new Label(labelText);

        label.setStyle(
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        VBox field = new VBox(7, label, input);

        HBox.setHgrow(field, Priority.ALWAYS);

        return field;
    }

    private Label sectionHeading(String text) {

        Label label = new Label(text);

        label.setStyle(
                "-fx-font-size: 16px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        return label;
    }

    private Region separator() {

        Region line = new Region();

        line.setPrefHeight(1);
        line.setMaxHeight(1);
        line.setStyle(
                "-fx-background-color: " + BORDER + ";"
        );

        return line;
    }

    private void styleInput(Control input) {

        input.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: #BBBBBB;" +
                "-fx-border-radius: 0;" +
                "-fx-background-radius: 0;" +
                "-fx-padding: 8;" +
                "-fx-font-size: 13px;"
        );

        input.setPrefHeight(38);
        input.setMaxWidth(Double.MAX_VALUE);
    }

    private void stylePrimaryButton(Button button) {

        button.setPrefHeight(38);

        button.setStyle(
                "-fx-background-color: " + ORANGE + ";" +
                "-fx-text-fill: white;" +
                "-fx-font-weight: bold;" +
                "-fx-background-radius: 0;" +
                "-fx-cursor: hand;"
        );
    }

    private void styleSecondaryButton(Button button) {

        button.setPrefHeight(38);

        button.setStyle(
                "-fx-background-color: white;" +
                "-fx-text-fill: " + TEXT + ";" +
                "-fx-border-color: #BBBBBB;" +
                "-fx-background-radius: 0;" +
                "-fx-border-radius: 0;" +
                "-fx-cursor: hand;"
        );
    }

    private void showAlert(Alert.AlertType type, String message) {

        Alert alert = new Alert(type);

        alert.setTitle("SIT Event Management");
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }
}
