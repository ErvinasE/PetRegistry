package com.example.petregistry.controller;

import com.example.petregistry.model.Caretaker;
import com.example.petregistry.model.Company;
import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.TimeOffKind;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;
import com.example.petregistry.repo.Repositories;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.CalendarService;
import com.example.petregistry.service.CompanyService;
import com.example.petregistry.service.ValidationException;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.control.ScrollPane;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The "Kalendorius" tab (requirement 8): working hours, breaks, time off and "how many animals at the same time"
 * of a caretaker, and time off of a whole company. Built in code (no FXML), like the dialogs.
 * <p>
 * Working hours and breaks are edited in a local list first. "Išsaugoti" then replaces ALL rows of the caretaker.
 * Time off is saved row by row ("Pridėti" saves at once). Database only.
 */
public class CalendarPane extends BorderPane {

    private final CalendarService calendar = new CalendarService();
    private final CompanyService companyService = new CompanyService();

    private final Label notice = new Label();
    private final VBox content = new VBox(14);
    private final ComboBox<Caretaker> caretakerBox = new ComboBox<>();
    private final Spinner<Integer> capacity = new Spinner<>(1, 50, 1);

    private final ObservableList<WorkHours> hours = FXCollections.observableArrayList();
    private final ObservableList<WorkBreak> breaks = FXCollections.observableArrayList();
    private final TableView<WorkHours> hoursTable = new TableView<>(hours);
    private final TableView<WorkBreak> breaksTable = new TableView<>(breaks);
    private final TableView<TimeOff> timeOffTable = new TableView<>();

    private final ComboBox<Company> companyBox = new ComboBox<>();
    private final TableView<TimeOff> companyOffTable = new TableView<>();

    public CalendarPane() {
        setPadding(new Insets(8));
        notice.setWrapText(true);
        notice.setStyle("-fx-text-fill: #8a6d00; -fx-padding: 0 0 8 0;");
        setTop(notice);

        content.getChildren().addAll(caretakerSection(), hoursSection(), breaksSection(), timeOffSection(), companySection());
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        setCenter(scroll);

        caretakerBox.valueProperty().addListener((observable, oldValue, newValue) -> loadCaretaker());
        companyBox.valueProperty().addListener((observable, oldValue, newValue) -> loadCompanyOff());
    }

    /** MainController calls it every time the tab is opened. */
    public void refresh() {
        boolean database = Repositories.isDatabase();
        content.setDisable(!database);
        notice.setText(database ? "" : "Kalendorius veikia tik prisijungus prie duomenų bazės "
                + "(meniu Duomenų bazė → Prisijungti…): darbo laikas laikomas MySQL lentelėse.");
        if (!database) {
            return;
        }
        Caretaker selected = caretakerBox.getValue();
        caretakerBox.getItems().setAll(calendar.caretakers());
        caretakerBox.setValue(selected != null && caretakerBox.getItems().contains(selected) ? selected : null);
        Company selectedCompany = companyBox.getValue();
        companyBox.getItems().setAll(companyService.findAll());
        companyBox.setValue(selectedCompany != null && companyBox.getItems().contains(selectedCompany) ? selectedCompany : null);
        loadCaretaker();
        loadCompanyOff();
    }

    // ----------------------------------------------------------------- sections

    private VBox caretakerSection() {
        caretakerBox.setPromptText("Pasirinkite prižiūrėtoją");
        caretakerBox.setPrefWidth(280);
        capacity.setEditable(true);
        capacity.setPrefWidth(80);
        Button save = new Button("Išsaugoti kiekį");
        save.setOnAction(event -> guarded(() -> {
            calendar.setCapacity(selectedCaretaker(), capacity.getValue());
            Dialogs.info(window(), "Išsaugota", "Vienu metu galimų gyvūnų skaičius išsaugotas.");
        }));
        return section("Prižiūrėtojas",
                new HBox(8, new Label("Prižiūrėtojas:"), caretakerBox, new Label("Gyvūnų vienu metu:"), capacity, save));
    }

    private VBox hoursSection() {
        column(hoursTable, "Diena", h -> WorkHours.Weekdays.name(h.getDayOfWeek()));
        column(hoursTable, "Nuo", h -> String.valueOf(h.getStartTime()));
        column(hoursTable, "Iki", h -> String.valueOf(h.getEndTime()));
        hoursTable.setPrefHeight(150);
        hoursTable.setPlaceholder(new Label("Nėra įrašų: programa laiko, kad dirbama kasdien 08:00–20:00"));

        ComboBox<Integer> day = dayBox(false);
        TextField from = timeField("09:00");
        TextField to = timeField("18:00");
        Button add = new Button("Pridėti");
        add.setOnAction(event -> guarded(() -> {
            LocalTime start = time(from, "Nuo");
            LocalTime end = time(to, "Iki");
            hours.add(new WorkHours(selectedCaretaker(), day.getValue(), start, end));
        }));
        Button remove = removeButton(hoursTable, hours);
        Button save = new Button("Išsaugoti darbo laiką");
        save.setOnAction(event -> guarded(() -> {
            calendar.setWorkHours(selectedCaretaker(), new ArrayList<>(hours));
            Dialogs.info(window(), "Išsaugota", "Darbo laikas išsaugotas.");
            loadCaretaker();
        }));
        return section("Darbo laikas (kelios dienos intervalai leidžiami)", hoursTable,
                new HBox(8, day, new Label("nuo"), from, new Label("iki"), to, add, remove, save));
    }

    private VBox breaksSection() {
        column(breaksTable, "Diena", b -> b.getDayOfWeek() == null ? "Kasdien" : WorkHours.Weekdays.name(b.getDayOfWeek()));
        column(breaksTable, "Nuo", b -> String.valueOf(b.getStartTime()));
        column(breaksTable, "Iki", b -> String.valueOf(b.getEndTime()));
        breaksTable.setPrefHeight(110);

        ComboBox<Integer> day = dayBox(true);
        TextField from = timeField("13:00");
        TextField to = timeField("14:00");
        Button add = new Button("Pridėti");
        add.setOnAction(event -> guarded(() -> {
            LocalTime start = time(from, "Nuo");
            LocalTime end = time(to, "Iki");
            breaks.add(new WorkBreak(selectedCaretaker(), day.getValue() == 0 ? null : day.getValue(), start, end));
        }));
        Button remove = removeButton(breaksTable, breaks);
        Button save = new Button("Išsaugoti pertraukas");
        save.setOnAction(event -> guarded(() -> {
            calendar.setBreaks(selectedCaretaker(), new ArrayList<>(breaks));
            Dialogs.info(window(), "Išsaugota", "Pertraukos išsaugotos.");
            loadCaretaker();
        }));
        return section("Pertraukos", breaksTable,
                new HBox(8, day, new Label("nuo"), from, new Label("iki"), to, add, remove, save));
    }

    private VBox timeOffSection() {
        timeOffColumns(timeOffTable);
        timeOffTable.setPrefHeight(120);
        return section("Atostogos ir kitas nedirbimo laikas (prižiūrėtojo)", timeOffTable,
                timeOffForm(timeOffTable, (from, to, kind, note) -> calendar.addTimeOff(selectedCaretaker(), from, to, kind, note),
                        this::loadCaretaker));
    }

    private VBox companySection() {
        companyBox.setPromptText("Pasirinkite įmonę");
        companyBox.setPrefWidth(280);
        timeOffColumns(companyOffTable);
        companyOffTable.setPrefHeight(110);
        return section("Visos įmonės nedirbimo laikas (paslaugos neteikiamos)",
                new HBox(8, new Label("Įmonė:"), companyBox), companyOffTable,
                timeOffForm(companyOffTable, (from, to, kind, note) ->
                        calendar.addCompanyTimeOff(companyBox.getValue(), from, to, kind, note), this::loadCompanyOff));
    }

    // ----------------------------------------------------------------- loading

    private void loadCaretaker() {
        Caretaker caretaker = caretakerBox.getValue();
        hours.clear();
        breaks.clear();
        timeOffTable.getItems().clear();
        if (caretaker == null || !Repositories.isDatabase()) {
            return;
        }
        hours.setAll(calendar.workHours(caretaker));
        breaks.setAll(calendar.breaks(caretaker));
        timeOffTable.getItems().setAll(calendar.timeOff(caretaker));
        capacity.getValueFactory().setValue(caretaker.getMaxAnimals());
    }

    private void loadCompanyOff() {
        Company company = companyBox.getValue();
        companyOffTable.getItems().clear();
        if (company != null && Repositories.isDatabase()) {
            companyOffTable.getItems().setAll(calendar.companyTimeOff(company));
        }
    }

    // ----------------------------------------------------------------- small helpers

    @FunctionalInterface
    private interface TimeOffAdder {
        void add(LocalDateTime from, LocalDateTime to, TimeOffKind kind, String note);
    }

    /** The row of controls under a time-off table: dates, times, kind, note and the Pridėti / Šalinti buttons. */
    private HBox timeOffForm(TableView<TimeOff> table, TimeOffAdder adder, Runnable reload) {
        DatePicker fromDate = new DatePicker(LocalDate.now());
        DatePicker toDate = new DatePicker(LocalDate.now());
        fromDate.setPrefWidth(120);
        toDate.setPrefWidth(120);
        TextField fromTime = timeField("00:00");
        TextField toTime = timeField("23:59");
        ComboBox<TimeOffKind> kind = new ComboBox<>(FXCollections.observableArrayList(TimeOffKind.values()));
        kind.setValue(TimeOffKind.VACATION);
        TextField note = new TextField();
        note.setPromptText("Pastaba");
        note.setPrefWidth(150);
        Button add = new Button("Pridėti");
        add.setOnAction(event -> guarded(() -> {
            if (fromDate.getValue() == null || toDate.getValue() == null) {
                throw new BusinessRuleException("Pasirinkite pradžios ir pabaigos datą");
            }
            LocalDateTime from = fromDate.getValue().atTime(time(fromTime, "Pradžios laikas"));
            LocalDateTime to = toDate.getValue().atTime(time(toTime, "Pabaigos laikas"));
            adder.add(from, to, kind.getValue(), note.getText());
            note.clear();
            reload.run();
        }));
        Button remove = new Button("Šalinti pasirinktą");
        remove.setOnAction(event -> guarded(() -> {
            TimeOff selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                throw new BusinessRuleException("Pirmiausia pasirinkite eilutę lentelėje");
            }
            calendar.deleteTimeOff(selected);
            reload.run();
        }));
        return new HBox(8, new Label("nuo"), fromDate, fromTime, new Label("iki"), toDate, toTime, kind, note, add, remove);
    }

    private static void timeOffColumns(TableView<TimeOff> table) {
        column(table, "Rūšis", t -> String.valueOf(t.getKind()));
        column(table, "Nuo", t -> Formats.dateTime(t.getFrom()));
        column(table, "Iki", t -> Formats.dateTime(t.getTo()));
        column(table, "Pastaba", t -> t.getNote() == null ? "" : t.getNote());
    }

    private static <T> void column(TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        column.setPrefWidth(150);
        table.getColumns().add(column);
    }

    private static ComboBox<Integer> dayBox(boolean withEveryDay) {
        ComboBox<Integer> box = new ComboBox<>();
        if (withEveryDay) {
            box.getItems().add(0);      // 0 = every day (a null item would show as an empty box)
        }
        box.getItems().addAll(CalendarService.days());
        java.util.function.Function<Integer, String> name =
                day -> day == 0 ? "Kasdien" : WorkHours.Weekdays.name(day);
        box.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : name.apply(item));
            }
        });
        box.setButtonCell(box.getCellFactory().call(null));
        box.getSelectionModel().select(0);
        return box;
    }

    private static TextField timeField(String value) {
        TextField field = new TextField(value);
        field.setPrefColumnCount(5);
        return field;
    }

    private static LocalTime time(TextField field, String what) {
        LocalTime time = CalendarService.parseTime(field.getText());
        if (time == null) {
            throw new BusinessRuleException(what + ": įveskite laiką formatu 09:30");
        }
        return time;
    }

    private static <T> Button removeButton(TableView<T> table, ObservableList<T> list) {
        Button remove = new Button("Šalinti pasirinktą");
        remove.setOnAction(event -> {
            T selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                list.remove(selected);
            }
        });
        return remove;
    }

    private static VBox section(String title, javafx.scene.Node... nodes) {
        Label header = new Label(title);
        header.setStyle("-fx-font-weight: bold;");
        VBox box = new VBox(6, header);
        box.getChildren().addAll(nodes);
        return box;
    }

    private Caretaker selectedCaretaker() {
        Caretaker caretaker = caretakerBox.getValue();
        if (caretaker == null) {
            throw new BusinessRuleException("Pirmiausia pasirinkite prižiūrėtoją");
        }
        return caretaker;
    }

    /** Runs the action; a refused rule or a failed check becomes a message instead of a crash. */
    private void guarded(Runnable action) {
        try {
            action.run();
        } catch (BusinessRuleException | ValidationException e) {
            Dialogs.error(window(), "Negalima", e.getMessage());
        }
    }

    private Window window() {
        return getScene().getWindow();
    }
}
