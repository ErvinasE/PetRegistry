package com.example.petregistry.controller;

import com.example.petregistry.model.ProviderComment;
import com.example.petregistry.repo.Repositories;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.CommentModerationService;
import com.example.petregistry.service.CommentModerationService.Row;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Window;

/**
 * The "Komentarai" tab (requirement 13): the administrator reads every public comment and answer
 * and can hide one (the replies stay) or delete it with all replies below it. Built in code. Database only.
 */
public class CommentsPane extends BorderPane {

    private final CommentModerationService moderation = new CommentModerationService();
    private final Label notice = new Label();
    private final TableView<Row> table = new TableView<>();
    private final HBox buttons = new HBox(8);

    public CommentsPane() {
        setPadding(new Insets(8));
        notice.setWrapText(true);
        notice.setStyle("-fx-text-fill: #8a6d00; -fx-padding: 0 0 8 0;");
        setTop(notice);

        column("Profilis", 230, row -> CommentModerationService.profileName(row.comment()));
        // Replies are moved to the right: one step of depth = "↳ " and a small indent.
        column("Komentaras", 420, row -> "    ".repeat(row.depth()) + (row.depth() > 0 ? "↳ " : "") + textOf(row.comment()));
        column("Autorius", 150, row -> row.comment().isRemoved() ? "" : String.valueOf(row.comment().getAuthor()));
        column("Parašyta", 130, row -> Formats.dateTime(row.comment().getCreatedAt()));
        column("Būsena", 90, row -> row.comment().isRemoved() ? "Paslėptas" : "");
        setCenter(table);

        Button hide = new Button("Paslėpti");
        hide.setOnAction(event -> act("Paslėpti komentarą? Atsakymai liks.", moderation::hide, false));
        Button restore = new Button("Atkurti");
        restore.setOnAction(event -> act(null, moderation::restore, false));
        Button delete = new Button("Šalinti su atsakymais");
        delete.setOnAction(event -> act("Pašalinti komentarą ir VISUS atsakymus po juo? Atkurti nebus galima.",
                moderation::deleteWithReplies, true));
        buttons.getChildren().addAll(hide, restore, delete);
        buttons.setPadding(new Insets(8, 0, 0, 0));
        setBottom(buttons);
    }

    /** MainController calls it every time the tab is opened. */
    public void refresh() {
        boolean database = Repositories.isDatabase();
        buttons.setDisable(!database);
        table.getItems().clear();
        notice.setText(database ? "" : "Komentarai veikia tik prisijungus prie duomenų bazės (meniu Duomenų bazė → Prisijungti…).");
        if (database) {
            table.getItems().setAll(moderation.findAll());
        }
    }

    private void act(String question, java.util.function.Consumer<ProviderComment> action, boolean askAlways) {
        Row selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.info(window(), "Nepasirinkta", "Pirmiausia pasirinkite komentarą lentelėje.");
            return;
        }
        if (question != null && !Dialogs.confirm(window(), "Komentarai", question)) {
            return;
        }
        try {
            action.accept(selected.comment());
            refresh();
        } catch (BusinessRuleException e) {
            Dialogs.error(window(), "Negalima", e.getMessage());
        }
    }

    private static String textOf(ProviderComment comment) {
        return comment.isRemoved() ? "[komentaras pašalintas]" : comment.getBody();
    }

    private void column(String title, double width, java.util.function.Function<Row, String> value) {
        TableColumn<Row, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        table.getColumns().add(column);
    }

    private Window window() {
        return getScene().getWindow();
    }
}
