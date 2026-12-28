package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.RegistrationDAO.CancelResult;
import com.sit.campusevents.dao.RegistrationDAO.RegistrationDetail;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.services.WaitingListManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import com.sit.campusevents.utils.ValidationUtil;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Student and guest portal for browsing published events, registering, and viewing history.
 */
public class StudentPortalController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Person student;
    private final Runnable onLogout;

    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final WaitingListManager waitingListManager = new WaitingListManager();

    private final BorderPane root = new BorderPane();

    // Browse controls
    private final TextField searchField = new TextField();
    private final ComboBox<String> categoryFilter = new ComboBox<>();
    private final TableView<Event> eventsTable = new TableView<>();

    // Event details + registration controls
    private final Label detailTitle = new Label("Select an event to view details");
    private final Label detailMeta = new Label();
    private final Label detailDescription = new Label();
    private final TableView<TicketType> ticketTable = new TableView<>();
    private final ComboBox<TicketType> ticketSelectBox = new ComboBox<>();
    private final TextField phoneField = new TextField();
    private final Button registerBtn = new Button("Register for Event");

    // History controls
    private final TableView<RegistrationDetail> historyTable = new TableView<>();

    public StudentPortalController(Person student, Runnable onLogout) {
        this.student = student;
        this.onLogout = onLogout;

        root.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");
        root.setLeft(createSidebar());
        root.setCenter(createBrowseView());
    }

    public Parent getView() {
        return root;
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(18);
        sidebar.setPrefWidth(215);
        sidebar.setPadding(new Insets(25, 15, 20, 15));
        sidebar.setStyle(
                "-fx-background-color: white;"
                        + "-fx-border-color: transparent " + UiHelper.BORDER + " transparent transparent;"
        );

        Label logo = new Label("SIT EVENTS");
        logo.setStyle("-fx-text-fill: " + UiHelper.ORANGE + "; -fx-font-size: 23px; -fx-font-weight: bold;");

        Label subtitle = new Label(student != null ? "STUDENT PORTAL" : "GUEST BROWSING");
        subtitle.setStyle("-fx-text-fill: " + UiHelper.MUTED + "; -fx-font-size: 10px;");

        Region separator = new Region();
        separator.setPrefHeight(1);
        separator.setMaxHeight(1);
        separator.setStyle("-fx-background-color: " + UiHelper.BORDER + ";");

        Label userLabel = new Label(student != null ? student.getFullName() : "Guest Visitor");
        userLabel.setWrapText(true);
        userLabel.setStyle("-fx-text-fill: " + UiHelper.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");

        VBox navigation = new VBox(5);
        Button browseBtn = createNavButton("Browse Events");
        browseBtn.setStyle(UiHelper.activeNavButtonStyle());

        Button historyBtn = createNavButton("My Registrations");
        Button requestEventBtn = createNavButton("Request Event");
        Button myRequestsBtn = createNavButton("My Event Requests");
        Button myOrganizedBtn = createNavButton("My Organized Events");

        Button[] navButtons = {browseBtn, historyBtn, requestEventBtn, myRequestsBtn, myOrganizedBtn};

        java.util.function.Consumer<Button> setActiveNav = activeBtn -> {
            for (Button btn : navButtons) {
                btn.setStyle(btn == activeBtn ? UiHelper.activeNavButtonStyle() : UiHelper.inactiveNavButtonStyle());
            }
        };

        Runnable showSignInRequired = () -> UiHelper.showAlert(Alert.AlertType.INFORMATION, "SIT Events",
                "Please sign in with an account to access this section.");

        Runnable[] showMyRequestsHolder = new Runnable[1];
        Runnable[] showMyOrganizedHolder = new Runnable[1];

        java.util.function.Consumer<EventRequest> openRequestEditor = editingRequest -> {
            if (student == null) {
                showSignInRequired.run();
                return;
            }
            Button targetBtn = editingRequest == null ? requestEventBtn : myRequestsBtn;
            setActiveNav.accept(targetBtn);
            root.setCenter(new EventRequestController(editingRequest, () -> showMyRequestsHolder[0].run()).getView());
        };

        showMyRequestsHolder[0] = () -> {
            if (student == null) {
                showSignInRequired.run();
                return;
            }
            setActiveNav.accept(myRequestsBtn);
            root.setCenter(new MyEventRequestsController(openRequestEditor).getView());
        };

        showMyOrganizedHolder[0] = () -> {
            if (student == null) {
                showSignInRequired.run();
                return;
            }
            setActiveNav.accept(myOrganizedBtn);
            root.setCenter(new MyOrganizedEventsController(summary ->
                    root.setCenter(new OrganizerWorkspaceController(summary.eventId(), () -> showMyOrganizedHolder[0].run()).getView())
            ).getView());
        };

        browseBtn.setOnAction(e -> {
            root.setCenter(createBrowseView());
            setActiveNav.accept(browseBtn);
        });

        historyBtn.setOnAction(e -> {
            if (student == null) {
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "SIT Events",
                        "Please sign in with a student account to view registration history.");
                return;
            }
            root.setCenter(createHistoryView());
            setActiveNav.accept(historyBtn);
        });

        requestEventBtn.setOnAction(e -> openRequestEditor.accept(null));
        myRequestsBtn.setOnAction(e -> showMyRequestsHolder[0].run());
        myOrganizedBtn.setOnAction(e -> showMyOrganizedHolder[0].run());

        navigation.getChildren().addAll(browseBtn, historyBtn, requestEventBtn, myRequestsBtn, myOrganizedBtn);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button logoutBtn = new Button(student != null ? "Logout" : "Back to Login");
        logoutBtn.setMaxWidth(Double.MAX_VALUE);
        UiHelper.styleSecondaryButton(logoutBtn);
        logoutBtn.setOnAction(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        Label institution = new Label("Shaggar Institute of Technology");
        institution.setWrapText(true);
        institution.setStyle("-fx-text-fill: " + UiHelper.MUTED + "; -fx-font-size: 11px;");

        sidebar.getChildren().addAll(
                new VBox(5, logo, subtitle),
                separator,
                userLabel,
                navigation,
                spacer,
                logoutBtn,
                institution
        );
        return sidebar;
    }

    private Button createNavButton(String text) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setPrefHeight(39);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPadding(new Insets(9, 12, 9, 12));
        button.setStyle(UiHelper.inactiveNavButtonStyle());
        return button;
    }

    private ScrollPane createBrowseView() {
        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Announced Campus Events");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Browse announced SIT events, check ticket availability, and register.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        VBox listCard = UiHelper.createCard();
        listCard.setPadding(new Insets(20));

        searchField.setPromptText("Search announced events by title...");
        searchField.setPrefWidth(280);
        UiHelper.styleInput(searchField);

        categoryFilter.setItems(FXCollections.observableArrayList(
                "All", "Academic", "Technology", "Workshop", "Seminar", "Conference", "Cultural", "Sports", "Other"
        ));
        categoryFilter.setValue("All");
        categoryFilter.setPrefWidth(160);
        UiHelper.styleInput(categoryFilter);
        categoryFilter.setOnAction(e -> refreshPublishedEvents());

        Button searchBtn = new Button("Search");
        UiHelper.stylePrimaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshPublishedEvents());

        HBox filters = new HBox(10, searchField, categoryFilter, searchBtn);
        filters.setAlignment(Pos.CENTER_LEFT);

        eventsTable.getColumns().clear();
        TableColumn<Event, String> titleCol = new TableColumn<>("Event Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        titleCol.setPrefWidth(230);

        TableColumn<Event, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getCategory() != null ? c.getValue().getCategory() : "-"));
        catCol.setPrefWidth(110);

        TableColumn<Event, String> venueCol = new TableColumn<>("Location");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getVenueSummary() != null ? c.getValue().getVenueSummary() : "-"));
        venueCol.setPrefWidth(220);

        TableColumn<Event, String> dateCol = new TableColumn<>("Starts");
        dateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartDateTime().format(DT_FMT)));
        dateCol.setPrefWidth(130);

        TableColumn<Event, String> deadCol = new TableColumn<>("Deadline");
        deadCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRegistrationDeadline().format(DT_FMT)));
        deadCol.setPrefWidth(130);

        TableColumn<Event, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getCapacity())));
        capCol.setPrefWidth(75);

        eventsTable.getColumns().addAll(List.of(titleCol, catCol, venueCol, dateCol, deadCol, capCol));
        eventsTable.setPrefHeight(230);
        eventsTable.setPlaceholder(new Label("No announced events available right now."));
        eventsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldEv, newEv) -> loadEventDetails(newEv));

        listCard.getChildren().addAll(filters, eventsTable);

        VBox detailCard = buildEventDetailsCard();
        page.getChildren().addAll(new VBox(6, heading, subtitle), listCard, detailCard);

        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        refreshPublishedEvents();
        return scroll;
    }

    private VBox buildEventDetailsCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        detailTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        detailMeta.setWrapText(true);
        detailMeta.setStyle("-fx-font-size: 12px; -fx-text-fill: " + UiHelper.MUTED + ";");
        detailDescription.setWrapText(true);
        detailDescription.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.TEXT + ";");

        ticketTable.getColumns().clear();
        TableColumn<TicketType, String> nameCol = new TableColumn<>("Ticket Type");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTicketName()));
        nameCol.setPrefWidth(160);

        TableColumn<TicketType, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getDescription() != null ? c.getValue().getDescription() : ""));
        descCol.setPrefWidth(250);

        TableColumn<TicketType, String> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrice().toPlainString() + " ETB"));
        priceCol.setPrefWidth(100);

        TableColumn<TicketType, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getTicketCapacity())));
        capCol.setPrefWidth(90);

        TableColumn<TicketType, String> remCol = new TableColumn<>("Remaining");
        remCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRemainingCapacity())));
        remCol.setPrefWidth(95);

        ticketTable.getColumns().addAll(List.of(nameCol, descCol, priceCol, capCol, remCol));
        ticketTable.setPrefHeight(140);
        ticketTable.setPlaceholder(new Label("Select an event to view available ticket types."));

        ticketSelectBox.setPromptText("Choose ticket type");
        ticketSelectBox.setPrefWidth(260);
        UiHelper.styleInput(ticketSelectBox);

        phoneField.setPromptText("Phone number (optional, e.g., 0912345678)");
        phoneField.setPrefWidth(230);
        UiHelper.styleInput(phoneField);

        UiHelper.stylePrimaryButton(registerBtn);
        registerBtn.setText(student != null ? "Register for Event" : "Sign in to Register");
        registerBtn.setOnAction(e -> registerForSelectedEvent());

        HBox regRow = new HBox(12, ticketSelectBox, phoneField, registerBtn);
        regRow.setAlignment(Pos.CENTER_LEFT);

        Label regBanner = UiHelper.createFeedbackBanner();
        regBanner.setId("regFeedbackBanner");

        card.getChildren().addAll(
                UiHelper.sectionHeading("Event Details & Registration"),
                detailTitle,
                detailMeta,
                detailDescription,
                UiHelper.separator(),
                ticketTable,
                regBanner,
                regRow
        );
        card.setUserData(regBanner);
        return card;
    }

    private ScrollPane createHistoryView() {
        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("My Registrations");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Track your confirmed, waitlisted, and cancelled event registrations.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        Button refreshBtn = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> refreshHistory());

        Button cancelBtn = new Button("Cancel Selected Registration");
        UiHelper.stylePrimaryButton(cancelBtn);
        cancelBtn.setOnAction(e -> cancelSelectedHistory());

        HBox actions = new HBox(12, refreshBtn, cancelBtn);

        historyTable.getColumns().clear();
        TableColumn<RegistrationDetail, String> refCol = new TableColumn<>("Booking Ref");
        refCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().bookingReference()));
        refCol.setPrefWidth(140);

        TableColumn<RegistrationDetail, String> evCol = new TableColumn<>("Event");
        evCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().eventTitle()));
        evCol.setPrefWidth(200);

        TableColumn<RegistrationDetail, String> dateCol = new TableColumn<>("Event Date");
        dateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().eventStart() != null ? c.getValue().eventStart().format(DT_FMT) : ""));
        dateCol.setPrefWidth(130);

        TableColumn<RegistrationDetail, String> venueCol = new TableColumn<>("Location");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().venue() != null ? c.getValue().venue() : "-"));
        venueCol.setPrefWidth(160);

        TableColumn<RegistrationDetail, String> tickCol = new TableColumn<>("Ticket");
        tickCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().ticketName() + " (" + c.getValue().ticketPrice().toPlainString() + " ETB)"));
        tickCol.setPrefWidth(150);

        TableColumn<RegistrationDetail, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().status().name()));
        statusCol.setPrefWidth(100);

        TableColumn<RegistrationDetail, String> regAtCol = new TableColumn<>("Registered At");
        regAtCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().registeredAt() != null ? c.getValue().registeredAt().format(DT_FMT) : ""));
        regAtCol.setPrefWidth(130);

        historyTable.getColumns().addAll(List.of(refCol, evCol, dateCol, venueCol, tickCol, statusCol, regAtCol));
        historyTable.setPrefHeight(420);
        historyTable.setPlaceholder(new Label("You have no event registrations yet."));

        card.getChildren().addAll(actions, historyTable);
        page.getChildren().addAll(new VBox(6, heading, subtitle), card);

        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        refreshHistory();
        return scroll;
    }

    private void refreshPublishedEvents() {
        try {
            LocalDateTime now = LocalDateTime.now();
            List<Event> published = eventManager.getPublishedEvents(
                    searchField.getText(), categoryFilter.getValue()).stream()
                    .filter(ev -> ev.getEndDateTime().isAfter(now))
                    .toList();
            eventsTable.setItems(FXCollections.observableArrayList(published));
            if (!published.isEmpty()) {
                eventsTable.getSelectionModel().selectFirst();
            } else {
                loadEventDetails(null);
            }
        } catch (SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "SIT Events",
                    ErrorHandler.toUserMessage(ex, "Loading announced events"));
        }
    }

    private void loadEventDetails(Event event) {
        if (event == null) {
            detailTitle.setText("Select an event to view details");
            detailMeta.setText("");
            detailDescription.setText("");
            ticketTable.getItems().clear();
            ticketSelectBox.getItems().clear();
            return;
        }
        detailTitle.setText(event.getTitle());
        String regState = eventManager.isRegistrationOpen(event) ? "OPEN" : "REGISTRATION CLOSED";
        detailMeta.setText(
                "Registration: " + regState
                        + " | Category: " + (event.getCategory() != null ? event.getCategory() : "-")
                        + " | Venue: " + (event.getVenueSummary() != null ? event.getVenueSummary() : "-")
                        + "\nSchedule: " + event.getStartDateTime().format(DT_FMT)
                        + " to " + event.getEndDateTime().format(DT_FMT)
                        + " | Registration Deadline: " + event.getRegistrationDeadline().format(DT_FMT)
                        + " | Capacity: " + event.getCapacity()
        );
        detailDescription.setText(event.getDescription() != null ? event.getDescription() : "No description provided.");

        try {
            List<TicketType> tickets = ticketTypeManager.getTicketTypesForEvent(event.getEventId());
            ticketTable.setItems(FXCollections.observableArrayList(tickets));
            ticketSelectBox.setItems(FXCollections.observableArrayList(tickets));
            if (!tickets.isEmpty()) {
                ticketSelectBox.setValue(tickets.get(0));
            }
        } catch (SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "SIT Events",
                    ErrorHandler.toUserMessage(ex, "Loading ticket types"));
        }
    }

    private Label getRegFeedbackBanner() {
        if (eventsTable.getParent() != null && eventsTable.getParent().getParent() instanceof VBox page) {
            for (javafx.scene.Node n : page.getChildren()) {
                if (n instanceof VBox c && c.getUserData() instanceof Label banner) {
                    return banner;
                }
            }
        }
        return null;
    }

    private void registerForSelectedEvent() {
        Label banner = getRegFeedbackBanner();
        UiHelper.clearBanner(banner);

        if (student == null) {
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Sign In Required",
                    "Please sign in or create a student account to register for events.");
            if (onLogout != null) {
                onLogout.run();
            }
            return;
        }
        Event selectedEvent = eventsTable.getSelectionModel().getSelectedItem();
        if (selectedEvent == null) {
            String msg = "Select an announced event first.";
            UiHelper.showErrorBanner(banner, msg);
            UiHelper.showAlert(Alert.AlertType.WARNING, "Registration", msg);
            return;
        }
        TicketType selectedTicket = ticketSelectBox.getValue();
        if (selectedTicket == null) {
            String msg = "Select a ticket type. Events must have at least one valid ticket type.";
            UiHelper.showErrorBanner(banner, msg);
            UiHelper.showAlert(Alert.AlertType.WARNING, "Registration", msg);
            return;
        }
        try {
            String normalizedPhone = ValidationUtil.validateAndNormalizePhone(
                    phoneField.getText(), "Phone number", false);
            Registration reg = registrationManager.registerStudent(
                    student,
                    selectedEvent.getEventId(),
                    selectedTicket.getTicketTypeId(),
                    normalizedPhone
            );
            String note = reg.getRegistrationStatus().name().equals("WAITLISTED")
                    ? "The selected ticket/event is full, so you have been placed on the waiting list."
                    : "Registration confirmed!";
            String successText = note + " Booking Reference: " + reg.getBookingReference()
                    + " (" + reg.getRegistrationStatus() + ")";
            UiHelper.showSuccessBanner(banner, successText);
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Registration " + reg.getRegistrationStatus(),
                    note + "\nBooking Reference: " + reg.getBookingReference()
                            + "\nStatus: " + reg.getRegistrationStatus());
            phoneField.clear();
            loadEventDetails(selectedEvent);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException | SQLException ex) {
            String msg = ErrorHandler.toUserMessage(ex, "Registration");
            UiHelper.showErrorBanner(banner, msg);
            UiHelper.showAlert(Alert.AlertType.ERROR, "Registration Failed", msg);
        }
    }

    private void refreshHistory() {
        if (student == null) {
            return;
        }
        try {
            historyTable.setItems(FXCollections.observableArrayList(
                    registrationManager.getRegistrationHistoryForUser(student.getUserId())));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "My Registrations",
                    ErrorHandler.toUserMessage(ex, "Loading registration history"));
        }
    }

    private void cancelSelectedHistory() {
        RegistrationDetail selected = historyTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "My Registrations", "Select a registration to cancel.");
            return;
        }
        if (!UiHelper.confirmAction("Cancel Registration",
                "Cancel registration " + selected.bookingReference() + " for '" + selected.eventTitle() + "'?")) {
            return;
        }
        try {
            CancelResult result = waitingListManager.cancelAndGetPromotion(selected.registrationId());
            if (!result.cancelled()) {
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "My Registrations",
                        "This registration is already cancelled.");
                return;
            }
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "My Registrations",
                    "Registration " + selected.bookingReference() + " has been cancelled.");
            refreshHistory();
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "My Registrations",
                    ErrorHandler.toUserMessage(ex, "Cancelling registration"));
        }
    }
}
