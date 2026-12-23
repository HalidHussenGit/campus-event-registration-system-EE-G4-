package com.sit.campusevents.controllers;

import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventRequestHistory;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.services.EventRequestService;
import com.sit.campusevents.utils.UiHelper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * Displays the current user's event creation requests, review history, and revision action.
 */
public class MyEventRequestsController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EventRequestService requestService = new EventRequestService();
    private final Consumer<EventRequest> onRevise;

    private final ScrollPane root = new ScrollPane();
    private final TableView<EventRequest> requestsTable = new TableView<>();
    private final TextArea detailsArea = new TextArea();
    private final TableView<EventRequestHistory> historyTable = new TableView<>();
    private final Button reviseBtn = new Button("Edit & Resubmit Request");

    public MyEventRequestsController(Consumer<EventRequest> onRevise) {
        this.onRevise = onRevise;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("My Event Requests");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Track submitted event proposals, review feedback, decline reasons, and revise requests.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        page.getChildren().addAll(
                new VBox(6, heading, subtitle),
                buildListCard(),
                buildDetailCard()
        );

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        refreshRequests();
    }

    public Parent getView() {
        return root;
    }

    private VBox buildListCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        Button refreshBtn = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> refreshRequests());

        UiHelper.stylePrimaryButton(reviseBtn);
        reviseBtn.setDisable(true);
        reviseBtn.setOnAction(e -> {
            EventRequest selected = requestsTable.getSelectionModel().getSelectedItem();
            if (selected != null && onRevise != null) {
                onRevise.accept(selected);
            }
        });

        HBox toolbar = new HBox(12, refreshBtn, reviseBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<EventRequest, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRequestId())));
        idCol.setPrefWidth(55);

        TableColumn<EventRequest, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        titleCol.setPrefWidth(190);

        TableColumn<EventRequest, String> subCol = new TableColumn<>("Submitted");
        subCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getSubmittedAt() != null ? c.getValue().getSubmittedAt().format(DT_FMT) : ""));
        subCol.setPrefWidth(125);

        TableColumn<EventRequest, String> evDateCol = new TableColumn<>("Event Date");
        evDateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartDateTime().format(DT_FMT)));
        evDateCol.setPrefWidth(125);

        TableColumn<EventRequest, String> venueCol = new TableColumn<>("Venue");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getLocationName() != null ? c.getValue().getLocationName() : "-"));
        venueCol.setPrefWidth(155);

        TableColumn<EventRequest, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRequestStatus().name()));
        statusCol.setPrefWidth(135);

        TableColumn<EventRequest, String> revCol = new TableColumn<>("Last Review");
        revCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getReviewedAt() != null ? c.getValue().getReviewedAt().format(DT_FMT) : "-"));
        revCol.setPrefWidth(125);

        TableColumn<EventRequest, String> commentCol = new TableColumn<>("Comments / Reason");
        commentCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatFeedbackColumn(c.getValue())));
        commentCol.setPrefWidth(210);

        requestsTable.getColumns().addAll(List.of(idCol, titleCol, subCol, evDateCol, venueCol, statusCol, revCol, commentCol));
        requestsTable.setPrefHeight(220);
        requestsTable.setPlaceholder(new Label("You have not submitted any event creation requests yet."));
        requestsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> showDetails(n));

        card.getChildren().addAll(toolbar, requestsTable);
        return card;
    }

    private VBox buildDetailCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        detailsArea.setEditable(false);
        detailsArea.setWrapText(true);
        detailsArea.setPrefRowCount(8);
        UiHelper.styleInput(detailsArea);
        detailsArea.setPrefHeight(175);

        TableColumn<EventRequestHistory, String> timeCol = new TableColumn<>("Time");
        timeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getCreatedAt() != null ? c.getValue().getCreatedAt().format(DT_FMT) : ""));
        timeCol.setPrefWidth(135);

        TableColumn<EventRequestHistory, String> actorCol = new TableColumn<>("Actor");
        actorCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getActorName()));
        actorCol.setPrefWidth(150);

        TableColumn<EventRequestHistory, String> actCol = new TableColumn<>("Action");
        actCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getActionType().name()));
        actCol.setPrefWidth(155);

        TableColumn<EventRequestHistory, String> noteCol = new TableColumn<>("Comments");
        noteCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getComments() != null ? c.getValue().getComments() : ""));
        noteCol.setPrefWidth(420);

        historyTable.getColumns().addAll(List.of(timeCol, actorCol, actCol, noteCol));
        historyTable.setPrefHeight(150);
        historyTable.setPlaceholder(new Label("Select a request to view its review history."));

        card.getChildren().addAll(
                UiHelper.sectionHeading("Request Details & Review History"),
                detailsArea,
                historyTable
        );
        return card;
    }

    private void refreshRequests() {
        try {
            List<EventRequest> list = requestService.getMyRequests();
            requestsTable.setItems(FXCollections.observableArrayList(list));
            if (!list.isEmpty()) {
                requestsTable.getSelectionModel().selectFirst();
            } else {
                showDetails(null);
            }
        } catch (SQLException | SecurityException ex) {
            if (ex instanceof SQLException sqlEx
                    && (sqlEx.getErrorCode() == 1146 || "42S02".equals(sqlEx.getSQLState()))) {
                requestsTable.setItems(FXCollections.observableArrayList());
                String msg = "Event Request tables are not yet initialized. Ask a MySQL administrator to apply database/migrations/002_event_requests_and_organizers.sql.";
                requestsTable.setPlaceholder(new Label(msg));
                detailsArea.setText(msg);
                reviseBtn.setDisable(true);
            } else {
                UiHelper.showAlert(Alert.AlertType.ERROR, "My Event Requests", ex.getMessage());
            }
        }
    }

    private void showDetails(EventRequest req) {
        if (req == null) {
            reviseBtn.setDisable(true);
            detailsArea.clear();
            historyTable.getItems().clear();
            return;
        }
        reviseBtn.setDisable(req.getRequestStatus() != RequestStatus.REVISION_REQUESTED);

        StringBuilder sb = new StringBuilder();
        sb.append("Request #").append(req.getRequestId()).append(" — ").append(req.getTitle())
                .append(" [").append(req.getRequestStatus()).append("]\n");
        sb.append("Category: ").append(req.getCategory()).append(" | Type: ").append(req.getEventType())
                .append(" | Audience: ").append(req.getTargetAudience())
                .append(" | Expected Participants: ").append(req.getExpectedParticipants()).append("\n");
        sb.append("Schedule: ").append(req.getStartDateTime().format(DT_FMT))
                .append(" to ").append(req.getEndDateTime().format(DT_FMT)).append("\n");
        sb.append("Venue: ").append(req.getLocationName());
        if (req.getVenueType() != null) sb.append(" (").append(req.getVenueType()).append(")");
        if (req.getAlternativeVenue() != null) sb.append(" | Alternative: ").append(req.getAlternativeVenue());
        sb.append("\nDescription: ").append(req.getDescription())
                .append("\nObjectives: ").append(req.getObjectives());
        if (req.getOrganizingClub() != null) sb.append("\nClub/Unit: ").append(req.getOrganizingClub());
        if (req.getEquipmentNeeds() != null) sb.append("\nEquipment: ").append(req.getEquipmentNeeds());
        if (req.getTechnicalNeeds() != null) sb.append("\nTechnical: ").append(req.getTechnicalNeeds());
        if (req.getSpecialArrangements() != null) sb.append("\nArrangements: ").append(req.getSpecialArrangements());
        sb.append("\nTickets Required: ").append(req.isRequiresTickets() ? "Yes" : "No")
                .append(" | Registration Needed: ").append(req.isRegistrationNeeded() ? "Yes" : "No");
        if (req.getRequestedCapacity() != null) sb.append(" | Requested Capacity: ").append(req.getRequestedCapacity());
        if (req.getNotes() != null) sb.append("\nNotes: ").append(req.getNotes());
        if (!req.getFormattedDeclineReason().isEmpty()) {
            sb.append("\nDecline Reason: ").append(req.getFormattedDeclineReason());
        }
        if (req.getReviewComments() != null && !req.getReviewComments().isBlank()) {
            sb.append("\nReviewer Comments: ").append(req.getReviewComments());
        }
        if (req.getResultingEventId() != null) {
            sb.append("\nLinked Event ID: #").append(req.getResultingEventId());
        }
        detailsArea.setText(sb.toString());

        try {
            historyTable.setItems(FXCollections.observableArrayList(
                    requestService.getRequestHistory(req.getRequestId())));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Request History", ex.getMessage());
        }
    }

    private String formatFeedbackColumn(EventRequest r) {
        String reason = r.getFormattedDeclineReason();
        String comments = r.getReviewComments() != null ? r.getReviewComments() : "";
        if (!reason.isEmpty() && !comments.isEmpty()) {
            return reason + " | " + comments;
        }
        return !reason.isEmpty() ? reason : (comments.isEmpty() ? "-" : comments);
    }
}
