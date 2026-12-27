package com.sit.campusevents.controllers;

import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.services.EventRequestService;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.services.SessionManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import com.sit.campusevents.utils.ValidationUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Form for users/students to submit a new event creation request or revise and resubmit one.
 */
public class EventRequestController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final EventRequestService requestService = new EventRequestService();
    private final LocationManager locationManager = new LocationManager();

    private final ScrollPane root = new ScrollPane();
    private final EventRequest editingRequest;
    private final Runnable onSubmitted;

    private final TextField requesterNameField = new TextField();
    private final TextField requesterEmailField = new TextField();
    private final TextField requesterContactField = new TextField();

    private final TextField titleField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final ComboBox<String> eventTypeBox = new ComboBox<>();
    private final TextField audienceField = new TextField();
    private final TextField participantsField = new TextField();
    private final TextArea descriptionArea = new TextArea();
    private final TextArea objectivesArea = new TextArea();

    private final DatePicker startDatePicker = new DatePicker();
    private final TextField startTimeField = new TextField();
    private final DatePicker endDatePicker = new DatePicker();
    private final TextField endTimeField = new TextField();

    private final ComboBox<CampusLocation> locationBox = new ComboBox<>();
    private final TextField venueTypeField = new TextField();
    private final TextField altVenueField = new TextField();
    private final TextArea venueNeedsArea = new TextArea();

    private final TextField clubField = new TextField();
    private final TextField extraContactField = new TextField();
    private final TextArea equipmentArea = new TextArea();
    private final TextArea technicalArea = new TextArea();
    private final TextArea arrangementsArea = new TextArea();
    private final CheckBox registrationNeededCheck = new CheckBox("Registration required");
    private final CheckBox requiresTicketsCheck = new CheckBox("Tickets required");
    private final TextField requestedCapField = new TextField();
    private final TextArea notesArea = new TextArea();
    private final Label formBanner = UiHelper.createFeedbackBanner();

    public EventRequestController(EventRequest editingRequest, Runnable onSubmitted) {
        this.editingRequest = editingRequest;
        this.onSubmitted = onSubmitted;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label(editingRequest == null
                ? "Request to Create an Event"
                : "Revise Event Request #" + editingRequest.getRequestId());
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label(editingRequest == null
                ? "Submit an event proposal for administrator approval. Approved events are created as drafts for you to manage."
                : "Update your event request details based on administrator feedback and resubmit.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        page.getChildren().addAll(new VBox(6, heading, subtitle), buildFormCard());

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        populateSessionAndLocations();
        if (editingRequest != null) {
            prefillFromRequest(editingRequest);
        }
    }

    public Parent getView() {
        return root;
    }

    private VBox buildFormCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(25));

        requesterNameField.setEditable(false);
        requesterEmailField.setEditable(false);
        requesterContactField.setPromptText("Phone or campus extension (optional)");
        UiHelper.styleInput(requesterNameField);
        UiHelper.styleInput(requesterEmailField);
        UiHelper.styleInput(requesterContactField);

        HBox reqRow = new HBox(15,
                UiHelper.createField("Organizer Name (Session)", requesterNameField),
                UiHelper.createField("Account Email (Session)", requesterEmailField),
                UiHelper.createField("Contact Phone (Optional)", requesterContactField));
        for (int i = 0; i < 3; i++) {
            HBox.setHgrow(reqRow.getChildren().get(i), Priority.ALWAYS);
        }

        titleField.setPromptText("Event title *");
        UiHelper.styleInput(titleField);

        categoryBox.setItems(FXCollections.observableArrayList(
                "Academic", "Technology", "Workshop", "Seminar", "Conference", "Cultural", "Sports", "Other"));
        categoryBox.setPromptText("Select category *");
        UiHelper.styleInput(categoryBox);

        eventTypeBox.setItems(FXCollections.observableArrayList(
                "Workshop", "Seminar", "Hackathon", "Conference", "Panel", "Club Meeting", "Competition", "Cultural Show", "Other"));
        eventTypeBox.setEditable(true);
        eventTypeBox.setPromptText("Event type *");
        UiHelper.styleInput(eventTypeBox);

        HBox coreRow = new HBox(15,
                UiHelper.createField("Event Title *", titleField),
                UiHelper.createField("Category *", categoryBox),
                UiHelper.createField("Event Type *", eventTypeBox));
        for (int i = 0; i < 3; i++) {
            HBox.setHgrow(coreRow.getChildren().get(i), Priority.ALWAYS);
        }

        audienceField.setPromptText("e.g., All SIT Students, EE Department *");
        UiHelper.styleInput(audienceField);
        participantsField.setPromptText("Expected number of participants *");
        UiHelper.styleInput(participantsField);

        HBox audRow = new HBox(15,
                UiHelper.createField("Target Audience *", audienceField),
                UiHelper.createField("Expected Participants *", participantsField));
        HBox.setHgrow(audRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(audRow.getChildren().get(1), Priority.ALWAYS);

        descriptionArea.setPromptText("Detailed event description *");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);
        UiHelper.styleInput(descriptionArea);

        objectivesArea.setPromptText("Key goals and expected outcomes *");
        objectivesArea.setPrefRowCount(2);
        objectivesArea.setWrapText(true);
        UiHelper.styleInput(objectivesArea);

        startDatePicker.setPromptText("Start date *");
        startTimeField.setPromptText("09:00");
        endDatePicker.setPromptText("End date *");
        endTimeField.setPromptText("17:00");
        UiHelper.styleInput(startDatePicker);
        UiHelper.styleInput(startTimeField);
        UiHelper.styleInput(endDatePicker);
        UiHelper.styleInput(endTimeField);

        HBox timeRow = new HBox(12,
                UiHelper.createField("Start Date *", startDatePicker),
                UiHelper.createField("Start Time (HH:mm) *", startTimeField),
                UiHelper.createField("End Date *", endDatePicker),
                UiHelper.createField("End Time (HH:mm) *", endTimeField));
        for (int i = 0; i < 4; i++) {
            HBox.setHgrow(timeRow.getChildren().get(i), Priority.ALWAYS);
        }

        locationBox.setPromptText("Select SIT venue (building/floor/room) *");
        UiHelper.styleInput(locationBox);
        venueTypeField.setPromptText("e.g., Lecture Hall, Lab, Outdoor (optional)");
        UiHelper.styleInput(venueTypeField);
        altVenueField.setPromptText("Backup venue if unavailable (optional)");
        UiHelper.styleInput(altVenueField);

        HBox venueRow = new HBox(15,
                UiHelper.createField("Preferred Campus Venue *", locationBox),
                UiHelper.createField("Venue Type (Optional)", venueTypeField),
                UiHelper.createField("Alternative Venue (Optional)", altVenueField));
        for (int i = 0; i < 3; i++) {
            HBox.setHgrow(venueRow.getChildren().get(i), Priority.ALWAYS);
        }

        venueNeedsArea.setPromptText("Seating setup, room layout, accessibility needs (optional)");
        venueNeedsArea.setPrefRowCount(2);
        venueNeedsArea.setWrapText(true);
        UiHelper.styleInput(venueNeedsArea);

        clubField.setPromptText("Organizing club or department (optional)");
        UiHelper.styleInput(clubField);
        extraContactField.setPromptText("Co-organizer or faculty advisor contact (optional)");
        UiHelper.styleInput(extraContactField);

        HBox orgRow = new HBox(15,
                UiHelper.createField("Organizing Club / Unit (Optional)", clubField),
                UiHelper.createField("Extra Contact (Optional)", extraContactField));
        HBox.setHgrow(orgRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(orgRow.getChildren().get(1), Priority.ALWAYS);

        equipmentArea.setPromptText("Projector, microphones, chairs, whiteboard (optional)");
        equipmentArea.setPrefRowCount(2);
        equipmentArea.setWrapText(true);
        UiHelper.styleInput(equipmentArea);

        technicalArea.setPromptText("Wi-Fi, AV operator, power backup (optional)");
        technicalArea.setPrefRowCount(2);
        technicalArea.setWrapText(true);
        UiHelper.styleInput(technicalArea);

        arrangementsArea.setPromptText("Security, catering, guest protocol, signage (optional)");
        arrangementsArea.setPrefRowCount(2);
        arrangementsArea.setWrapText(true);
        UiHelper.styleInput(arrangementsArea);

        registrationNeededCheck.setSelected(true);
        requestedCapField.setPromptText("Leave blank to use expected participants");
        UiHelper.styleInput(requestedCapField);

        HBox tickRow = new HBox(20, registrationNeededCheck, requiresTicketsCheck,
                UiHelper.createField("Requested Event Capacity (Optional)", requestedCapField));
        tickRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(tickRow.getChildren().get(2), Priority.ALWAYS);

        notesArea.setPromptText("Additional notes for reviewers (optional)");
        notesArea.setPrefRowCount(2);
        notesArea.setWrapText(true);
        UiHelper.styleInput(notesArea);

        Button submitBtn = new Button(editingRequest == null ? "Submit Event Request" : "Save & Resubmit Request");
        UiHelper.stylePrimaryButton(submitBtn);
        submitBtn.setOnAction(e -> handleSubmit());

        Button resetBtn = new Button("Clear Form");
        UiHelper.styleSecondaryButton(resetBtn);
        resetBtn.setOnAction(e -> clearForm());

        HBox actions = new HBox(12, submitBtn, resetBtn);
        actions.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(
                formBanner,
                UiHelper.sectionHeading("Requester Information"),
                reqRow,
                UiHelper.separator(),
                UiHelper.sectionHeading("Event Details (* required)"),
                coreRow,
                audRow,
                UiHelper.createField("Description *", descriptionArea),
                UiHelper.createField("Objectives *", objectivesArea),
                timeRow,
                UiHelper.separator(),
                UiHelper.sectionHeading("Venue & Logistics"),
                venueRow,
                UiHelper.createField("Venue Needs (Optional)", venueNeedsArea),
                orgRow,
                UiHelper.createField("Equipment Needs (Optional)", equipmentArea),
                UiHelper.createField("Technical Needs (Optional)", technicalArea),
                UiHelper.createField("Special Arrangements (Optional)", arrangementsArea),
                tickRow,
                UiHelper.createField("Additional Notes (Optional)", notesArea),
                actions
        );
        return card;
    }

    private void populateSessionAndLocations() {
        Person current = SessionManager.getCurrentUser();
        if (current != null) {
            requesterNameField.setText(current.getFullName());
            requesterEmailField.setText(current.getEmail());
        }
        try {
            List<CampusLocation> active = locationManager.getActiveLocations();
            locationBox.setItems(FXCollections.observableArrayList(active));
        } catch (SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Campus Locations", ex.getMessage());
        }
    }

    private void prefillFromRequest(EventRequest req) {
        requesterContactField.setText(req.getRequesterContact() != null ? req.getRequesterContact() : "");
        titleField.setText(req.getTitle());
        categoryBox.setValue(req.getCategory());
        eventTypeBox.setValue(req.getEventType());
        audienceField.setText(req.getTargetAudience());
        participantsField.setText(String.valueOf(req.getExpectedParticipants()));
        descriptionArea.setText(req.getDescription());
        objectivesArea.setText(req.getObjectives());

        startDatePicker.setValue(req.getStartDateTime().toLocalDate());
        startTimeField.setText(req.getStartDateTime().toLocalTime().format(TIME_FMT));
        endDatePicker.setValue(req.getEndDateTime().toLocalDate());
        endTimeField.setText(req.getEndDateTime().toLocalTime().format(TIME_FMT));

        locationBox.getItems().stream()
                .filter(l -> l.getLocationId() == req.getLocationId())
                .findFirst()
                .ifPresent(locationBox::setValue);

        venueTypeField.setText(req.getVenueType() != null ? req.getVenueType() : "");
        altVenueField.setText(req.getAlternativeVenue() != null ? req.getAlternativeVenue() : "");
        venueNeedsArea.setText(req.getVenueNeeds() != null ? req.getVenueNeeds() : "");
        clubField.setText(req.getOrganizingClub() != null ? req.getOrganizingClub() : "");
        extraContactField.setText(req.getExtraContact() != null ? req.getExtraContact() : "");
        equipmentArea.setText(req.getEquipmentNeeds() != null ? req.getEquipmentNeeds() : "");
        technicalArea.setText(req.getTechnicalNeeds() != null ? req.getTechnicalNeeds() : "");
        arrangementsArea.setText(req.getSpecialArrangements() != null ? req.getSpecialArrangements() : "");
        registrationNeededCheck.setSelected(req.isRegistrationNeeded());
        requiresTicketsCheck.setSelected(req.isRequiresTickets());
        requestedCapField.setText(req.getRequestedCapacity() != null ? String.valueOf(req.getRequestedCapacity()) : "");
        notesArea.setText(req.getNotes() != null ? req.getNotes() : "");
    }

    private void handleSubmit() {
        UiHelper.clearBanner(formBanner);
        try {
            if (startDatePicker.getValue() == null || endDatePicker.getValue() == null) {
                throw new IllegalArgumentException("Start and end dates are required.");
            }
            LocalDateTime start = LocalDateTime.of(
                    startDatePicker.getValue(),
                    ValidationUtil.parseTime(startTimeField.getText(), "Start time"));
            LocalDateTime end = LocalDateTime.of(
                    endDatePicker.getValue(),
                    ValidationUtil.parseTime(endTimeField.getText(), "End time"));

            String cleanTitle = ValidationUtil.requireText(titleField.getText(), "Event title", 150);
            String cleanCategory = ValidationUtil.requireText(categoryBox.getValue(), "Category", 80);
            String rawType = eventTypeBox.getEditor().getText() != null && !eventTypeBox.getEditor().getText().isBlank()
                    ? eventTypeBox.getEditor().getText()
                    : eventTypeBox.getValue();
            String cleanEventType = ValidationUtil.requireText(rawType, "Event type", 80);
            String cleanAudience = ValidationUtil.requireText(audienceField.getText(), "Target audience", 150);
            int expectedParticipants = ValidationUtil.parsePositiveInt(
                    participantsField.getText(), "Expected participants", 100000);
            Integer requestedCapacity = ValidationUtil.parseOptionalPositiveInt(
                    requestedCapField.getText(), "Requested capacity", 100000);
            String cleanDescription = ValidationUtil.requireText(descriptionArea.getText(), "Description", 5000);
            String cleanObjectives = ValidationUtil.requireText(objectivesArea.getText(), "Objectives", 5000);
            String cleanContact = ValidationUtil.validateAndNormalizePhone(
                    requesterContactField.getText(), "Contact phone", false);

            CampusLocation selectedLoc = locationBox.getValue();
            if (selectedLoc == null) {
                throw new IllegalArgumentException("Please select a preferred campus venue.");
            }

            EventRequest req = editingRequest != null ? editingRequest : new EventRequest();
            req.setRequesterContact(cleanContact);
            req.setTitle(cleanTitle);
            req.setCategory(cleanCategory);
            req.setEventType(cleanEventType);
            req.setTargetAudience(cleanAudience);
            req.setExpectedParticipants(expectedParticipants);
            req.setDescription(cleanDescription);
            req.setObjectives(cleanObjectives);
            req.setStartDateTime(start);
            req.setEndDateTime(end);
            req.setLocationId(selectedLoc.getLocationId());

            req.setVenueType(venueTypeField.getText());
            req.setAlternativeVenue(altVenueField.getText());
            req.setVenueNeeds(venueNeedsArea.getText());
            req.setOrganizingClub(clubField.getText());
            req.setExtraContact(extraContactField.getText());
            req.setEquipmentNeeds(equipmentArea.getText());
            req.setTechnicalNeeds(technicalArea.getText());
            req.setSpecialArrangements(arrangementsArea.getText());
            req.setRegistrationNeeded(registrationNeededCheck.isSelected());
            req.setRequiresTickets(requiresTicketsCheck.isSelected());
            req.setRequestedCapacity(requestedCapacity);
            req.setNotes(notesArea.getText());

            EventRequest saved = editingRequest == null
                    ? requestService.submitRequest(req)
                    : requestService.reviseAndResubmitRequest(req);

            if (editingRequest == null) {
                clearForm();
            }
            UiHelper.showSuccessBanner(formBanner,
                    "Event request #" + saved.getRequestId() + " submitted successfully (" + saved.getRequestStatus() + ").");
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Event Request Submitted",
                    "Event request submitted successfully (#" + saved.getRequestId() + ", status: " + saved.getRequestStatus() + ").");
            if (onSubmitted != null) {
                onSubmitted.run();
            }
        } catch (IllegalArgumentException | IllegalStateException | SecurityException | SQLException ex) {
            String msg = ErrorHandler.toUserMessage(ex, "Submitting event request");
            UiHelper.showErrorBanner(formBanner, msg);
        }
    }

    private void clearForm() {
        requesterContactField.clear();
        titleField.clear();
        categoryBox.setValue(null);
        eventTypeBox.setValue(null);
        audienceField.clear();
        participantsField.clear();
        descriptionArea.clear();
        objectivesArea.clear();
        startDatePicker.setValue(null);
        startTimeField.clear();
        endDatePicker.setValue(null);
        endTimeField.clear();
        locationBox.setValue(null);
        venueTypeField.clear();
        altVenueField.clear();
        venueNeedsArea.clear();
        clubField.clear();
        extraContactField.clear();
        equipmentArea.clear();
        technicalArea.clear();
        arrangementsArea.clear();
        registrationNeededCheck.setSelected(true);
        requiresTicketsCheck.setSelected(false);
        requestedCapField.clear();
        notesArea.clear();
    }
}
