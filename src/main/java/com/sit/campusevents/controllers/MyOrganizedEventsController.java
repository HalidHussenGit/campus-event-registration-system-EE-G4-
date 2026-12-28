package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.EventOrganizerDAO.OrganizedEventSummary;
import com.sit.campusevents.services.EventOrganizerService;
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
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lists events where the current user is assigned as an organizer, with empty state and Manage button.
 */
public class MyOrganizedEventsController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EventOrganizerService organizerService = new EventOrganizerService();
    private final Consumer<OrganizedEventSummary> onManageEvent;

    private final ScrollPane root = new ScrollPane();
    private final TableView<OrganizedEventSummary> eventsTable = new TableView<>();
    private final Label emptyHintLabel = new Label(
            "You are not currently assigned to organize any events. Submit an event request or ask an administrator to assign you."
    );

    public MyOrganizedEventsController(Consumer<OrganizedEventSummary> onManageEvent) {
        this.onManageEvent = onManageEvent;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("My Organized Events");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Events assigned to you by an administrator. You can manage only your active assigned events.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        Button refreshBtn = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> refreshTable());

        Button manageBtn = new Button("Manage Selected Event");
        UiHelper.stylePrimaryButton(manageBtn);
        manageBtn.setOnAction(e -> manageSelected());

        HBox toolbar = new HBox(12, refreshBtn, manageBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        emptyHintLabel.setWrapText(true);
        emptyHintLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + UiHelper.MUTED + ";");

        configureTable();

        card.getChildren().addAll(toolbar, emptyHintLabel, eventsTable);
        page.getChildren().addAll(new VBox(6, heading, subtitle), card);

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        refreshTable();
    }

    public Parent getView() {
        return root;
    }

    private void configureTable() {
        TableColumn<OrganizedEventSummary, String> titleCol = new TableColumn<>("Event Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
        titleCol.setPrefWidth(200);

        TableColumn<OrganizedEventSummary, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().category() != null ? c.getValue().category() : "-"));
        catCol.setPrefWidth(100);

        TableColumn<OrganizedEventSummary, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().startDateTime().format(DT_FMT)));
        dateCol.setPrefWidth(130);

        TableColumn<OrganizedEventSummary, String> venueCol = new TableColumn<>("Venue");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().venue() != null ? c.getValue().venue() : "-"));
        venueCol.setPrefWidth(180);

        TableColumn<OrganizedEventSummary, String> pubCol = new TableColumn<>("Event Status");
        pubCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                UiHelper.formatEventStatus(c.getValue().eventStatus())));
        pubCol.setPrefWidth(100);

        TableColumn<OrganizedEventSummary, String> regCol = new TableColumn<>("Reg / Cap");
        regCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().confirmedRegistrations() + " / " + c.getValue().capacity()));
        regCol.setPrefWidth(95);

        TableColumn<OrganizedEventSummary, String> orgCol = new TableColumn<>("Organizer Status");
        orgCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().organizerActive() ? "ACTIVE" : "REVOKED"));
        orgCol.setPrefWidth(115);

        eventsTable.getColumns().addAll(List.of(titleCol, catCol, dateCol, venueCol, pubCol, regCol, orgCol));
        eventsTable.setPrefHeight(360);
        eventsTable.setPlaceholder(new Label("No organized events found."));
    }

    private void refreshTable() {
        try {
            List<OrganizedEventSummary> list = organizerService.getMyOrganizedEvents();
            eventsTable.setItems(FXCollections.observableArrayList(list));
            emptyHintLabel.setVisible(list.isEmpty());
            emptyHintLabel.setManaged(list.isEmpty());
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "My Organized Events", ex.getMessage());
        }
    }

    private void manageSelected() {
        OrganizedEventSummary selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "My Organized Events", "Select an event to manage.");
            return;
        }
        if (!selected.organizerActive()) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Access Revoked",
                    "Your organizer permission for this event has been revoked.");
            return;
        }
        if (onManageEvent != null) {
            onManageEvent.accept(selected);
        }
    }
}
