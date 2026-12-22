package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.utils.UiHelper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class EventController {

    private static final String ORANGE = "#E65B35";
    private static final String TEXT = "#292929";
    private static final String BORDER = "#DDDDDD";
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final long organizerId;

    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final CampusLocationDAO locationDAO = new CampusLocationDAO();

    private final BorderPane root = new BorderPane();

    // Manage existing events controls
    private final TextField searchEventsField = new TextField();
    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final TableView<Event> eventsTable = new TableView<>();

    // Event form controls (preserved)
    private final Label formHeadingLabel = new Label("Create New Event");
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
    private final ListView<CampusLocation> locationList = new ListView<>();

    private final Button draftButton = new Button("Save as Draft");
    private final Button publishButton = new Button("Publish Event");
    private final Button newEventButton = new Button("New Event Mode");

    // Ticket types management controls for selected event
    private final Label ticketHeaderLabel = new Label("Ticket Types (Select an event above)");
    private final TableView<TicketType> ticketTable = new TableView<>();
    private final TextField ticketNameField = new TextField();
    private final TextField ticketDescField = new TextField();
    private final TextField ticketPriceField = new TextField();
    private final TextField ticketCapField = new TextField();
    private final Button saveTicketBtn = new Button("Add Ticket Type");
    private final Button resetTicketBtn = new Button("Clear Ticket");

    private Event editingEvent;
    private TicketType editingTicket;

    public EventController(long organizerId) {
        this.organizerId = organizerId;

        root.setStyle("-fx-background-color: #F5F5F5;");

        VBox pageContent = new VBox(20);
        pageContent.setPadding(new Insets(30));

        pageContent.getChildren().addAll(
                createHeader(),
                createManageEventsPanel(),
                createEventForm(),
                createTicketsPanel()
        );

        ScrollPane scrollPane = new ScrollPane(pageContent);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setPannable(true);
        scrollPane.setStyle("-fx-background: #F5F5F5; -fx-background-color: #F5F5F5;");

        root.setCenter(scrollPane);

        HBox actions = createActionButtons();
        actions.setPadding(new Insets(12, 30, 16, 30));
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setStyle("-fx-background-color: white; -fx-border-color: #DDDDDD transparent transparent transparent;");

        root.setBottom(actions);

        loadCampusLocations();
        refreshEventsTable();
    }

    public Parent getView() {
        return root;
    }

    // PAGE HEADER
    private VBox createHeader() {
        Label heading = new Label("Events & Tickets");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        Label subtitle = new Label(
                "Create, edit, publish, complete, or cancel events and manage ticket types at SIT."
        );
        subtitle.setStyle("-fx-text-fill: #777777; -fx-font-size: 13px;");

        return new VBox(6, heading, subtitle);
    }

    // EXISTING EVENTS MANAGEMENT TABLE
    private VBox createManageEventsPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(20));
        panel.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        searchEventsField.setPromptText("Search events by title...");
        searchEventsField.setPrefWidth(240);
        styleInput(searchEventsField);

        statusFilterBox.setItems(FXCollections.observableArrayList(
                "ALL", "DRAFT", "PUBLISHED", "CANCELLED", "COMPLETED"));
        statusFilterBox.setValue("ALL");
        statusFilterBox.setPrefWidth(150);
        styleInput(statusFilterBox);
        statusFilterBox.setOnAction(e -> refreshEventsTable());

        Button searchBtn = new Button("Search");
        styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshEventsTable());

        Button editBtn = new Button("Edit Selected");
        styleSecondaryButton(editBtn);
        editBtn.setOnAction(e -> loadSelectedEventIntoForm());

        Button publishSelBtn = new Button("Publish");
        stylePrimaryButton(publishSelBtn);
        publishSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.PUBLISHED));

        Button completeSelBtn = new Button("Mark Completed");
        styleSecondaryButton(completeSelBtn);
        completeSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.COMPLETED));

        Button cancelSelBtn = new Button("Cancel Event");
        styleSecondaryButton(cancelSelBtn);
        cancelSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.CANCELLED));

        HBox toolbar = new HBox(10, searchEventsField, statusFilterBox, searchBtn, editBtn,
                publishSelBtn, completeSelBtn, cancelSelBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<Event, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getEventId())));
        idCol.setPrefWidth(45);

        TableColumn<Event, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        titleCol.setPrefWidth(200);

        TableColumn<Event, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getCategory() != null ? c.getValue().getCategory() : "-"));
        catCol.setPrefWidth(100);

        TableColumn<Event, String> venueCol = new TableColumn<>("Venues");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getVenueSummary() != null ? c.getValue().getVenueSummary() : "-"));
        venueCol.setPrefWidth(180);

        TableColumn<Event, String> startCol = new TableColumn<>("Starts");
        startCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartDateTime().format(DT_FMT)));
        startCol.setPrefWidth(125);

        TableColumn<Event, String> deadCol = new TableColumn<>("Deadline");
        deadCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRegistrationDeadline().format(DT_FMT)));
        deadCol.setPrefWidth(125);

        TableColumn<Event, String> capCol = new TableColumn<>("Cap");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getCapacity())));
        capCol.setPrefWidth(55);

        TableColumn<Event, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEventStatus().name()));
        statusCol.setPrefWidth(95);

        eventsTable.getColumns().addAll(List.of(idCol, titleCol, catCol, venueCol, startCol, deadCol, capCol, statusCol));
        eventsTable.setPrefHeight(200);
        eventsTable.setPlaceholder(new Label("No events found."));
        eventsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldEv, newEv) -> refreshTicketsForEvent(newEv));

        panel.getChildren().addAll(sectionHeading("Manage Existing Events"), toolbar, eventsTable);
        return panel;
    }

    // EVENT FORM (preserved structure)
    private VBox createEventForm() {
        VBox form = new VBox(17);
        form.setPadding(new Insets(25));
        form.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        formHeadingLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        titleField.setPromptText("Enter event title");
        styleInput(titleField);

        categoryBox.setItems(FXCollections.observableArrayList(
                "Academic", "Technology", "Workshop", "Seminar", "Conference", "Cultural", "Sports", "Other"
        ));
        categoryBox.setPromptText("Select event category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        styleInput(categoryBox);

        HBox basicRow = new HBox(20,
                createField("Event Title", titleField),
                createField("Category", categoryBox));
        HBox.setHgrow(basicRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(basicRow.getChildren().get(1), Priority.ALWAYS);

        descriptionArea.setPromptText("Describe the event, its purpose and activities...");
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

        HBox startRow = new HBox(15,
                createField("Start Date", startDatePicker),
                createField("Start Time (HH:mm)", startTimeField));
        HBox endRow = new HBox(15,
                createField("End Date", endDatePicker),
                createField("End Time (HH:mm)", endTimeField));
        HBox deadlineRow = new HBox(15,
                createField("Registration Deadline", deadlineDatePicker),
                createField("Deadline Time (HH:mm)", deadlineTimeField));

        for (HBox row : List.of(startRow, endRow, deadlineRow)) {
            HBox.setHgrow(row.getChildren().get(0), Priority.ALWAYS);
            HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
        }

        Label capacityHeading = sectionHeading("Registration Capacity");
        capacityField.setPromptText("Maximum number of attendees");
        styleInput(capacityField);
        VBox capacitySection = createField("Maximum Event Capacity", capacityField);

        Label venueHeading = sectionHeading("SIT Campus Locations");
        Label venueDescription = new Label(
                "Select one or more locations for this event. You can select multiple locations.");
        venueDescription.setStyle("-fx-text-fill: #777777;");

        locationList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        locationList.setPrefHeight(200);
        locationList.setMinHeight(150);
        locationList.setMaxHeight(200);
        locationList.setStyle("-fx-border-color: " + BORDER + "; -fx-background-radius: 0;");

        VBox locationSection = new VBox(8, venueDescription, locationList);

        form.getChildren().addAll(
                formHeadingLabel,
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

    // TICKET TYPES PANEL (M6)
    private VBox createTicketsPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(25));
        panel.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        ticketHeaderLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        TableColumn<TicketType, String> nameCol = new TableColumn<>("Ticket Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTicketName()));
        nameCol.setPrefWidth(150);

        TableColumn<TicketType, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getDescription() != null ? c.getValue().getDescription() : ""));
        descCol.setPrefWidth(230);

        TableColumn<TicketType, String> priceCol = new TableColumn<>("Price (ETB)");
        priceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrice().toPlainString()));
        priceCol.setPrefWidth(100);

        TableColumn<TicketType, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getTicketCapacity())));
        capCol.setPrefWidth(80);

        TableColumn<TicketType, String> confCol = new TableColumn<>("Confirmed");
        confCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getConfirmedCount())));
        confCol.setPrefWidth(80);

        TableColumn<TicketType, String> remCol = new TableColumn<>("Remaining");
        remCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRemainingCapacity())));
        remCol.setPrefWidth(85);

        ticketTable.getColumns().addAll(List.of(nameCol, descCol, priceCol, capCol, confCol, remCol));
        ticketTable.setPrefHeight(150);
        ticketTable.setPlaceholder(new Label("No ticket types created for this event yet."));

        ticketNameField.setPromptText("e.g., Standard Student Pass");
        styleInput(ticketNameField);
        ticketDescField.setPromptText("Optional ticket details");
        styleInput(ticketDescField);
        ticketPriceField.setPromptText("0.00");
        styleInput(ticketPriceField);
        ticketCapField.setPromptText("e.g., 50");
        styleInput(ticketCapField);

        HBox row = new HBox(12,
                createField("Ticket Name", ticketNameField),
                createField("Description", ticketDescField),
                createField("Price (ETB)", ticketPriceField),
                createField("Capacity", ticketCapField));
        for (int i = 0; i < 4; i++) {
            HBox.setHgrow(row.getChildren().get(i), Priority.ALWAYS);
        }

        stylePrimaryButton(saveTicketBtn);
        saveTicketBtn.setOnAction(e -> saveTicketType());

        Button editTicketBtn = new Button("Edit Selected Ticket");
        styleSecondaryButton(editTicketBtn);
        editTicketBtn.setOnAction(e -> loadSelectedTicket());

        Button deleteTicketBtn = new Button("Delete Ticket");
        styleSecondaryButton(deleteTicketBtn);
        deleteTicketBtn.setOnAction(e -> deleteSelectedTicket());

        styleSecondaryButton(resetTicketBtn);
        resetTicketBtn.setOnAction(e -> clearTicketForm());

        HBox ticketActions = new HBox(10, saveTicketBtn, editTicketBtn, deleteTicketBtn, resetTicketBtn);
        panel.getChildren().addAll(ticketHeaderLabel, ticketTable, row, ticketActions);
        return panel;
    }

    // LOAD REAL CAMPUS LOCATIONS
    private void loadCampusLocations() {
        try {
            List<CampusLocation> locations = locationDAO.getAllActiveLocations();
            locationList.getItems().setAll(locations);
            if (locations.isEmpty()) {
                locationList.setPlaceholder(new Label("No active SIT locations found."));
            }
        } catch (SQLException exception) {
            locationList.setPlaceholder(new Label("Unable to load campus locations."));
            showAlert(Alert.AlertType.ERROR,
                    "Could not retrieve SIT campus locations:\n" + exception.getMessage());
        }
    }

    private void refreshEventsTable() {
        try {
            String st = statusFilterBox.getValue();
            EventStatus filter = (st == null || "ALL".equals(st)) ? null : EventStatus.valueOf(st);
            List<Event> events = eventManager.getOrganizerEvents(organizerId, searchEventsField.getText(), filter);
            eventsTable.setItems(FXCollections.observableArrayList(events));
        } catch (SQLException | SecurityException ex) {
            showAlert(Alert.AlertType.ERROR, "Unable to load events: " + ex.getMessage());
        }
    }

    private void loadSelectedEventIntoForm() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Select an event from the table to edit.");
            return;
        }
        editingEvent = selected;
        formHeadingLabel.setText("Edit Event #" + selected.getEventId() + " (" + selected.getEventStatus() + ")");
        draftButton.setText("Save Changes (Keep/Draft)");
        publishButton.setText("Save & Publish");

        titleField.setText(selected.getTitle());
        categoryBox.setValue(selected.getCategory());
        descriptionArea.setText(selected.getDescription() != null ? selected.getDescription() : "");
        capacityField.setText(String.valueOf(selected.getCapacity()));

        startDatePicker.setValue(selected.getStartDateTime().toLocalDate());
        startTimeField.setText(selected.getStartDateTime().toLocalTime().format(TIME_FMT));
        endDatePicker.setValue(selected.getEndDateTime().toLocalDate());
        endTimeField.setText(selected.getEndDateTime().toLocalTime().format(TIME_FMT));
        deadlineDatePicker.setValue(selected.getRegistrationDeadline().toLocalDate());
        deadlineTimeField.setText(selected.getRegistrationDeadline().toLocalTime().format(TIME_FMT));

        locationList.getSelectionModel().clearSelection();
        for (int i = 0; i < locationList.getItems().size(); i++) {
            if (selected.getLocationIds().contains(locationList.getItems().get(i).getLocationId())) {
                locationList.getSelectionModel().select(i);
            }
        }
    }

    private void changeSelectedEventStatus(EventStatus newStatus) {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Select an event first.");
            return;
        }
        if (newStatus == EventStatus.CANCELLED && !UiHelper.confirmAction(
                "Cancel Event", "Cancel '" + selected.getTitle() + "'? This cannot be undone.")) {
            return;
        }
        try {
            eventManager.changeEventStatus(selected.getEventId(), newStatus);
            refreshEventsTable();
            showAlert(Alert.AlertType.INFORMATION,
                    "Event '" + selected.getTitle() + "' status updated to " + newStatus + ".");
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            showAlert(Alert.AlertType.ERROR, ex.getMessage());
        }
    }

    private void deleteSelectedTicket() {
        Event selectedEvent = eventsTable.getSelectionModel().getSelectedItem();
        TicketType selectedTicket = ticketTable.getSelectionModel().getSelectedItem();
        if (selectedEvent == null || selectedTicket == null) {
            showAlert(Alert.AlertType.WARNING, "Select an event and a ticket type to delete.");
            return;
        }
        if (!UiHelper.confirmAction("Delete Ticket Type",
                "Delete ticket type '" + selectedTicket.getTicketName() + "'?")) {
            return;
        }
        try {
            ticketTypeManager.deleteTicketType(selectedTicket.getTicketTypeId(), selectedEvent.getEventId());
            refreshTicketsForEvent(selectedEvent);
            showAlert(Alert.AlertType.INFORMATION, "Ticket type deleted.");
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            showAlert(Alert.AlertType.ERROR, ex.getMessage());
        }
    }

    private void refreshTicketsForEvent(Event event) {
        clearTicketForm();
        if (event == null) {
            ticketHeaderLabel.setText("Ticket Types (Select an event above)");
            ticketTable.getItems().clear();
            return;
        }
        ticketHeaderLabel.setText("Ticket Types for: " + event.getTitle() + " (#" + event.getEventId() + ")");
        try {
            ticketTable.setItems(FXCollections.observableArrayList(
                    ticketTypeManager.getTicketTypesForEvent(event.getEventId())));
        } catch (SQLException ex) {
            showAlert(Alert.AlertType.ERROR, "Unable to load ticket types: " + ex.getMessage());
        }
    }

    private void loadSelectedTicket() {
        TicketType selected = ticketTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Select a ticket type to edit.");
            return;
        }
        editingTicket = selected;
        ticketNameField.setText(selected.getTicketName());
        ticketDescField.setText(selected.getDescription() != null ? selected.getDescription() : "");
        ticketPriceField.setText(selected.getPrice().toPlainString());
        ticketCapField.setText(String.valueOf(selected.getTicketCapacity()));
        saveTicketBtn.setText("Save Ticket Changes");
    }

    private void saveTicketType() {
        Event selectedEvent = eventsTable.getSelectionModel().getSelectedItem();
        if (selectedEvent == null) {
            showAlert(Alert.AlertType.WARNING, "Select an event in the table above first.");
            return;
        }
        try {
            BigDecimal price;
            try {
                price = new BigDecimal(ticketPriceField.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Enter a valid ticket price (e.g., 0.00).");
            }
            int cap;
            try {
                cap = Integer.parseInt(ticketCapField.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Enter a valid ticket capacity.");
            }

            if (editingTicket == null) {
                TicketType t = new TicketType(
                        selectedEvent.getEventId(),
                        ticketNameField.getText(),
                        ticketDescField.getText(),
                        price,
                        cap
                );
                ticketTypeManager.createTicketType(t);
                showAlert(Alert.AlertType.INFORMATION, "Ticket type created.");
            } else {
                editingTicket.setTicketName(ticketNameField.getText());
                editingTicket.setDescription(ticketDescField.getText());
                editingTicket.setPrice(price);
                editingTicket.setTicketCapacity(cap);
                ticketTypeManager.updateTicketType(editingTicket);
                showAlert(Alert.AlertType.INFORMATION, "Ticket type updated.");
            }
            refreshTicketsForEvent(selectedEvent);
        } catch (IllegalArgumentException | SecurityException | SQLException ex) {
            showAlert(Alert.AlertType.ERROR, ex.getMessage());
        }
    }

    private void clearTicketForm() {
        editingTicket = null;
        ticketNameField.clear();
        ticketDescField.clear();
        ticketPriceField.clear();
        ticketCapField.clear();
        saveTicketBtn.setText("Add Ticket Type");
    }

    // SAVE BUTTONS
    private HBox createActionButtons() {
        styleSecondaryButton(draftButton);
        stylePrimaryButton(publishButton);
        styleSecondaryButton(newEventButton);

        draftButton.setOnAction(event -> saveEvent(
                editingEvent != null ? editingEvent.getEventStatus() : EventStatus.DRAFT));
        publishButton.setOnAction(event -> saveEvent(EventStatus.PUBLISHED));
        newEventButton.setOnAction(event -> clearForm());

        HBox buttons = new HBox(12, draftButton, publishButton, newEventButton);
        buttons.setPadding(new Insets(0, 0, 10, 0));
        return buttons;
    }

    // CREATE OR UPDATE EVENT
    private void saveEvent(EventStatus status) {
        try {
            if (startDatePicker.getValue() == null
                    || endDatePicker.getValue() == null
                    || deadlineDatePicker.getValue() == null) {
                throw new IllegalArgumentException("Please select all event dates.");
            }

            int capacity;
            try {
                capacity = Integer.parseInt(capacityField.getText().trim());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Enter a valid event capacity.");
            }

            LocalDateTime start = LocalDateTime.of(
                    startDatePicker.getValue(),
                    LocalTime.parse(startTimeField.getText().trim()));
            LocalDateTime end = LocalDateTime.of(
                    endDatePicker.getValue(),
                    LocalTime.parse(endTimeField.getText().trim()));
            LocalDateTime deadline = LocalDateTime.of(
                    deadlineDatePicker.getValue(),
                    LocalTime.parse(deadlineTimeField.getText().trim()));

            List<Long> selectedLocationIds = new ArrayList<>();
            for (CampusLocation location : locationList.getSelectionModel().getSelectedItems()) {
                selectedLocationIds.add(location.getLocationId());
            }

            if (editingEvent == null) {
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

                showAlert(Alert.AlertType.INFORMATION,
                        "Event created successfully!\nEvent ID: " + event.getEventId() + "\nStatus: " + status);
            } else {
                editingEvent.setTitle(titleField.getText());
                editingEvent.setDescription(descriptionArea.getText());
                editingEvent.setCategory(categoryBox.getValue());
                editingEvent.setStartDateTime(start);
                editingEvent.setEndDateTime(end);
                editingEvent.setRegistrationDeadline(deadline);
                editingEvent.setCapacity(capacity);
                editingEvent.setLocationIds(selectedLocationIds);
                editingEvent.setEventStatus(status);
                eventManager.updateEvent(editingEvent);

                showAlert(Alert.AlertType.INFORMATION,
                        "Event #" + editingEvent.getEventId() + " updated!\nStatus: " + status);
            }

            clearForm();
            refreshEventsTable();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException exception) {
            showAlert(Alert.AlertType.WARNING, exception.getMessage());
        } catch (SQLException exception) {
            showAlert(Alert.AlertType.ERROR, "Could not save the event:\n" + exception.getMessage());
            exception.printStackTrace();
        } catch (java.time.format.DateTimeParseException exception) {
            showAlert(Alert.AlertType.WARNING, "Enter times in HH:mm format, for example 09:30.");
        }
    }

    // RESET FORM
    private void clearForm() {
        editingEvent = null;
        formHeadingLabel.setText("Create New Event");
        draftButton.setText("Save as Draft");
        publishButton.setText("Publish Event");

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
        label.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
        VBox field = new VBox(7, label, input);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private Label sectionHeading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
        return label;
    }

    private Region separator() {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setMaxHeight(1);
        line.setStyle("-fx-background-color: " + BORDER + ";");
        return line;
    }

    private void styleInput(Control input) {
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

    private void stylePrimaryButton(Button button) {
        button.setPrefHeight(38);
        button.setStyle(
                "-fx-background-color: " + ORANGE + ";"
                        + "-fx-text-fill: white;"
                        + "-fx-font-weight: bold;"
                        + "-fx-background-radius: 0;"
                        + "-fx-cursor: hand;"
        );
    }

    private void styleSecondaryButton(Button button) {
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

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setTitle("SIT Event Management");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
