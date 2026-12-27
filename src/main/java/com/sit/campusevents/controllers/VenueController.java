package com.sit.campusevents.controllers;

import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.List;

public class VenueController {

    private final LocationManager locationManager = new LocationManager();

    private final ScrollPane root = new ScrollPane();
    private final TableView<CampusLocation> locationTable = new TableView<>();
    private final TextField searchField = new TextField();
    private final CheckBox activeOnlyCheck = new CheckBox("Active locations only");

    private final TextField nameField = new TextField();
    private final ComboBox<String> typeBox = new ComboBox<>();
    private final ComboBox<CampusLocation> parentBox = new ComboBox<>();
    private final TextField descriptionField = new TextField();
    private final CheckBox activeField = new CheckBox("Active");
    private final Label formModeLabel = UiHelper.sectionHeading("Add New Location");
    private final Button saveButton = new Button("Add Location");

    private CampusLocation editingLocation;

    public VenueController() {
        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("SIT Campus Venues");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Manage hierarchical campus locations (campus, building, floor, room, area).");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        page.getChildren().addAll(
                new VBox(6, heading, subtitle),
                buildLocationsCard(),
                buildFormCard()
        );

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadTypesAndLocations();
    }

    public Parent getView() {
        return root;
    }

    private VBox buildLocationsCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        searchField.setPromptText("Search by name or type...");
        searchField.setPrefWidth(220);
        UiHelper.styleInput(searchField);
        searchField.textProperty().addListener((obs, o, n) -> refreshTable());

        activeOnlyCheck.setOnAction(e -> refreshTable());

        Button editSelectedBtn = new Button("Edit Selected");
        UiHelper.styleSecondaryButton(editSelectedBtn);
        editSelectedBtn.setOnAction(e -> startEditSelected());

        Button toggleActiveBtn = new Button("Activate / Deactivate");
        UiHelper.styleSecondaryButton(toggleActiveBtn);
        toggleActiveBtn.setOnAction(e -> toggleActiveSelected());

        HBox toolbar = new HBox(12, searchField, activeOnlyCheck, editSelectedBtn, toggleActiveBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<CampusLocation, String> pathCol = new TableColumn<>("Hierarchy");
        pathCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getHierarchyPath() != null ? c.getValue().getHierarchyPath() : c.getValue().getLocationName()));
        pathCol.setPrefWidth(260);

        TableColumn<CampusLocation, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getLocationName()));
        nameCol.setPrefWidth(150);

        TableColumn<CampusLocation, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getLocationType()));
        typeCol.setPrefWidth(100);

        TableColumn<CampusLocation, String> parentCol = new TableColumn<>("Parent");
        parentCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getParentLocationName() != null ? c.getValue().getParentLocationName() : "(Top Level)"));
        parentCol.setPrefWidth(150);

        TableColumn<CampusLocation, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getDescription() != null ? c.getValue().getDescription() : ""));
        descCol.setPrefWidth(180);

        TableColumn<CampusLocation, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().isActive() ? "ACTIVE" : "INACTIVE"));
        statusCol.setPrefWidth(90);

        locationTable.getColumns().addAll(List.of(pathCol, nameCol, typeCol, parentCol, descCol, statusCol));
        locationTable.setPrefHeight(280);
        locationTable.setPlaceholder(new Label("No campus locations found."));

        card.getChildren().addAll(UiHelper.sectionHeading("Campus Locations"), toolbar, locationTable);
        return card;
    }

    private VBox buildFormCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        nameField.setPromptText("e.g., Engineering Block B, Lecture Hall 3");
        UiHelper.styleInput(nameField);

        typeBox.setPromptText("Select location type");
        UiHelper.styleInput(typeBox);

        parentBox.setPromptText("None (Top Level)");
        UiHelper.styleInput(parentBox);

        descriptionField.setPromptText("Optional notes or capacity details");
        UiHelper.styleInput(descriptionField);

        activeField.setSelected(true);

        HBox row1 = new HBox(15,
                UiHelper.createField("Location Name", nameField),
                UiHelper.createField("Location Type", typeBox),
                UiHelper.createField("Parent Location (Optional)", parentBox));
        HBox.setHgrow(row1.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(2), Priority.ALWAYS);

        UiHelper.stylePrimaryButton(saveButton);
        saveButton.setOnAction(e -> handleSave());

        Button clearButton = new Button("Reset Form");
        UiHelper.styleSecondaryButton(clearButton);
        clearButton.setOnAction(e -> resetForm());

        HBox buttons = new HBox(12, saveButton, clearButton);
        buttons.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(
                formModeLabel,
                row1,
                UiHelper.createField("Description", descriptionField),
                activeField,
                buttons
        );
        return card;
    }

    private void loadTypesAndLocations() {
        typeBox.setItems(FXCollections.observableArrayList(locationManager.getAllowedLocationTypes()));
        refreshTable();
    }

    private void refreshTable() {
        try {
            List<CampusLocation> all = locationManager.getAllLocations();
            String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
            List<CampusLocation> displayed = all.stream()
                    .filter(loc -> !activeOnlyCheck.isSelected() || loc.isActive())
                    .filter(loc -> query.isEmpty()
                            || loc.getLocationName().toLowerCase().contains(query)
                            || loc.getLocationType().toLowerCase().contains(query)
                            || (loc.getHierarchyPath() != null && loc.getHierarchyPath().toLowerCase().contains(query)))
                    .toList();
            locationTable.setItems(FXCollections.observableArrayList(displayed));

            refreshParentChoices(all, editingLocation);
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "SIT Venues",
                    ErrorHandler.toUserMessage(ex, "Loading campus locations"));
        }
    }

    private void refreshParentChoices(List<CampusLocation> all, CampusLocation editing) {
        List<CampusLocation> parentChoices = new java.util.ArrayList<>();
        parentChoices.add(null);
        for (CampusLocation candidate : all) {
            if (editing != null && isSelfOrDescendant(all, candidate, editing.getLocationId())) {
                continue;
            }
            parentChoices.add(candidate);
        }
        parentBox.setItems(FXCollections.observableArrayList(parentChoices));
    }

    private boolean isSelfOrDescendant(List<CampusLocation> all, CampusLocation candidate, long ancestorId) {
        Long currentId = candidate.getLocationId();
        int guard = 0;
        while (currentId != null && guard++ < 100) {
            if (currentId == ancestorId) {
                return true;
            }
            Long lookupId = currentId;
            currentId = all.stream()
                    .filter(l -> l.getLocationId() == lookupId)
                    .map(CampusLocation::getParentLocationId)
                    .findFirst()
                    .orElse(null);
        }
        return false;
    }

    private void startEditSelected() {
        CampusLocation selected = locationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "SIT Venues", "Select a location to edit.");
            return;
        }
        editingLocation = selected;
        refreshParentChoices(locationTable.getItems(), editingLocation);
        formModeLabel.setText("Edit Location #" + selected.getLocationId());
        saveButton.setText("Save Changes");
        nameField.setText(selected.getLocationName());
        typeBox.setValue(selected.getLocationType());
        descriptionField.setText(selected.getDescription() != null ? selected.getDescription() : "");
        activeField.setSelected(selected.isActive());

        if (selected.getParentLocationId() == null) {
            parentBox.setValue(null);
        } else {
            parentBox.getItems().stream()
                    .filter(loc -> loc != null && loc.getLocationId() == selected.getParentLocationId())
                    .findFirst()
                    .ifPresent(parentBox::setValue);
        }
    }

    private void toggleActiveSelected() {
        CampusLocation selected = locationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "SIT Venues", "Select a location first.");
            return;
        }
        try {
            boolean newState = !selected.isActive();
            locationManager.setLocationActive(selected.getLocationId(), newState);
            refreshTable();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "SIT Venues",
                    "Location '" + selected.getLocationName() + "' is now " + (newState ? "ACTIVE" : "INACTIVE") + ".");
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "SIT Venues",
                    ErrorHandler.toUserMessage(ex, "Updating location status"));
        }
    }

    private void handleSave() {
        try {
            CampusLocation parent = parentBox.getValue();
            Long parentId = parent == null ? null : parent.getLocationId();
            if (editingLocation == null) {
                locationManager.addLocation(
                        parentId,
                        nameField.getText(),
                        typeBox.getValue(),
                        descriptionField.getText(),
                        activeField.isSelected()
                );
                resetForm();
                refreshTable();
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "SIT Venues", "Location added successfully.");
            } else {
                locationManager.updateLocation(
                        editingLocation.getLocationId(),
                        parentId,
                        nameField.getText(),
                        typeBox.getValue(),
                        descriptionField.getText(),
                        activeField.isSelected()
                );
                resetForm();
                refreshTable();
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "SIT Venues", "Location updated successfully.");
            }
        } catch (IllegalArgumentException | IllegalStateException | SecurityException | SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "SIT Venues",
                    ErrorHandler.toUserMessage(ex, "Saving location"));
        }
    }

    private void resetForm() {
        editingLocation = null;
        formModeLabel.setText("Add New Location");
        saveButton.setText("Add Location");
        nameField.clear();
        typeBox.setValue(null);
        parentBox.setValue(null);
        descriptionField.clear();
        activeField.setSelected(true);
    }
}
