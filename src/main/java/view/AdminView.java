package view;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.Annonce;
import model.Signalement;
import service.UtilisateurService.Compte;
import model.NatureObjet;
import model.StatutAnnonce;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static view.Ui.*;

final class AdminView {
    private AdminView() {}

    static Node create(Navigation nav) {
        var stats = nav.statistiques.consulter();
        var table = new TableView<Annonce>();
        table.getColumns().add(column("Annonce", Annonce::getTitre));
        table.getColumns().add(column("Type", item -> DashboardView.typeName(item.getType())));
        table.getColumns().add(column("Lieu", Annonce::getLocalisation));
        table.getColumns().add(column("Statut", item -> item.getStatut().toString()));
        table.setPrefHeight(235);
        table.setPlaceholder(label("Aucune annonce.", "muted"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        var keyword = text("Titre ou description");
        var status = choice("Tous les statuts", List.of(StatutAnnonce.values()));
        Runnable search = () -> table.getItems().setAll(
                nav.annonces.rechercherAdmin(keyword.getText(), status.getValue()));
        keyword.textProperty().addListener((o, old, value) -> search.run());
        status.valueProperty().addListener((o, old, value) -> search.run());
        search.run();
        var feedback = label("", "muted");
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        var validate = button("Valider l’annonce", "primary", () -> {
            try {
                nav.annonces.valider(table.getSelectionModel().getSelectedItem().getId());
                feedback.setText("Annonce validée.");
                search.run();
                table.refresh();
                table.getSelectionModel().clearSelection();
            } catch (IllegalArgumentException | IllegalStateException error) {
                feedback.setText(error.getMessage());
            }
        });
        var open = button("Voir l’annonce", "outline", () -> nav.details(table.getSelectionModel().getSelectedItem()));
        var remove = button("Supprimer l’annonce", "outline", () -> {
            var selected = table.getSelectionModel().getSelectedItem();
            var confirm = new Alert(Alert.AlertType.CONFIRMATION, "Supprimer « " + selected.getTitre() + " » ?",
                    ButtonType.CANCEL, ButtonType.OK);
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                try {
                    nav.annonces.supprimer(selected.getId());
                    nav.admin();
                } catch (IllegalArgumentException | IllegalStateException error) {
                    new Alert(Alert.AlertType.ERROR, error.getMessage()).showAndWait();
                }
            }
        });
        var selection = table.getSelectionModel().selectedItemProperty();
        open.disableProperty().bind(selection.isNull());
        remove.disableProperty().bind(selection.isNull());
        validate.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                () -> selection.get() == null || selection.get().getStatut() != StatutAnnonce.EN_ATTENTE, selection));
        var review = box("panel", 12, label("Supervision des annonces", "section-title"),
                row(12, field("Mot-clé", keyword), field("Statut", status),
                        button("Effacer", "link", () -> {
                            keyword.clear();
                            status.setValue(null);
                        })),
                table, row(10, open, validate, remove), feedback);

        var overview = flow(12, metric("Utilisateurs", stats.getNombreUtilisateurs()),
                metric("Annonces", stats.getNombreAnnonces()), metric("Dons", stats.getNombreDons()),
                metric("Échanges", stats.getNombreEchanges()));
        var months = nav.statistiques.annoncesParMois();
        var types = nav.statistiques.annoncesParType();
        var charts = flow(15);
        if (!months.isEmpty()) charts.getChildren().add(plot("Publications par mois", monthlyChart(months)));
        if (!types.isEmpty()) charts.getChildren().add(plot("Répartition par type", distribution(types)));
        if (charts.getChildren().isEmpty()) charts.getChildren().add(label("Aucune donnée à représenter.", "muted"));

        var accounts = accounts(nav);
        var contacts = AdminContactsView.create(nav.users);
        var categories = categories(nav);
        var reports = reports(nav);
        var depots = DepotView.admin(nav);
        var menu = box("admin-menu", 14, label("Lost & Found", "admin-brand"), label("Administration", "admin-tag"),
                button("Vue d’ensemble", "admin-action", nav::admin),
                button("Modération", "admin-action", () -> nav.scrollTo(review)),
                button("Statistiques", "admin-action", () -> nav.scrollTo(charts)),
                button("Comptes", "admin-action", () -> nav.scrollTo(accounts)),
                button("Coordonnées", "admin-action", () -> nav.scrollTo(contacts)),
                button("Catégories", "admin-action", () -> nav.scrollTo(categories)),
                button("Signalements", "admin-action", () -> nav.scrollTo(reports)),
                button("Points de dépôt", "admin-action", () -> nav.scrollTo(depots)),
                button("Voir le site", "admin-action", nav::dashboard));
        menu.setMinWidth(160);
        var content = col(18, label("Supervision & Statistiques", "title"), overview, charts, review, accounts, contacts, categories, reports, depots);
        HBox.setHgrow(content, Priority.ALWAYS);
        var layout = row(18, menu, content);
        layout.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        return page(layout);
    }

    private static Node accounts(Navigation nav) {
        var table = new TableView<Compte>();
        table.getColumns().add(column("Identifiant", account -> Integer.toString(account.id())));
        table.getColumns().add(column("Nom", account -> account.prenom() + " " + account.nom()));
        table.getColumns().add(column("Rôle", Compte::role));
        table.getColumns().add(column("État", account -> account.actif() ? "Actif" : "Désactivé"));
        table.setItems(FXCollections.observableArrayList(nav.users.listerComptes()));
        table.setPrefHeight(200);
        var selected = table.getSelectionModel().selectedItemProperty();
        var feedback = label("", "muted");
        var toggle = button("Changer l’état du compte", "outline", () -> {
            var account = selected.get();
            adminAction(feedback, () -> {
                nav.users.changerEtat(account.id(), !account.actif());
                table.getItems().setAll(nav.users.listerComptes());
            }, account.actif() ? "Compte désactivé." : "Compte activé.");
        });
        toggle.disableProperty().bind(selected.isNull());
        return box("panel", 10, label("Comptes utilisateurs", "section-title"), table, toggle, feedback);
    }

    private static Node categories(Navigation nav) {
        var picker = choice("Choisir une catégorie", nav.categories.lister());
        var title = text("Nom de la catégorie");
        var description = text("Description facultative");
        var nature = choice("Nature de l’objet", List.of(NatureObjet.values()));
        var feedback = label("", "muted");
        picker.valueProperty().addListener((o, old, category) -> {
            title.setText(category == null ? "" : category.getNom());
            description.setText(category == null ? "" : category.getDescription());
            nature.setValue(null);
            nature.setPromptText(category == null ? "Nature de l’objet" : "Conserver la nature actuelle");
        });
        Runnable reload = () -> {
            picker.setValue(null);
            picker.getItems().setAll(nav.categories.lister());
            title.clear();
            description.clear();
            nature.setValue(null);
        };
        var add = button("Ajouter une catégorie", "primary", () -> adminAction(feedback, () -> {
            nav.categories.ajouter(title.getText(), description.getText(), nature.getValue());
            reload.run();
        }, "Catégorie ajoutée."));
        var edit = button("Modifier la catégorie", "outline", () -> adminAction(feedback, () -> {
            nav.categories.modifier(picker.getValue().getId(), title.getText(), description.getText(), nature.getValue());
            reload.run();
        }, "Catégorie modifiée."));
        var remove = button("Supprimer la catégorie", "outline", () -> {
            var category = picker.getValue();
            if (confirm("Supprimer la catégorie « " + category.getNom() + " » ?")) {
                adminAction(feedback, () -> {
                    nav.categories.supprimer(category.getId());
                    reload.run();
                }, "Catégorie supprimée.");
            }
        });
        add.disableProperty().bind(picker.valueProperty().isNotNull());
        edit.disableProperty().bind(picker.valueProperty().isNull());
        remove.disableProperty().bind(picker.valueProperty().isNull());
        return box("panel", 10, label("Catégories", "section-title"), field("Catégorie", picker),
                flow(10, field("Nom", title), field("Description", description), field("Nature", nature)),
                flow(10, add, edit, remove, button("Nouveau", "link", reload)), feedback);
    }

    private static Node reports(Navigation nav) {
        var table = new TableView<Signalement>();
        table.getColumns().add(column("Annonce", report -> report.getAnnonce().getTitre()));
        table.getColumns().add(column("Motif", Signalement::getMotif));
        table.getColumns().add(column("Statut", report -> "TRAITE".equals(report.getStatut()) ? "Traité" : "En attente"));
        table.getColumns().add(column("Traité par", report -> report.getAdministrateur() == null ? ""
                : report.getAdministrateur().getPrenom() + " " + report.getAdministrateur().getNom()));
        table.setPlaceholder(label("Aucun signalement.", "muted"));
        table.setPrefHeight(200);
        table.getItems().setAll(nav.signalements.lister());
        var selected = table.getSelectionModel().selectedItemProperty();
        var detail = label("", "muted");
        selected.addListener((o, old, report) -> detail.setText(report == null ? "" : report.getMotif()));
        var feedback = label("", "muted");
        var close = button("Traiter le signalement", "primary", () -> adminAction(feedback, () -> {
            nav.signalements.traiter(selected.get().getId(), false);
            table.getItems().setAll(nav.signalements.lister());
        }, "Signalement traité."));
        var remove = button("Traiter et supprimer l’annonce", "outline", () -> {
            var report = selected.get();
            if (confirm("Traiter le signalement et supprimer l’annonce « " + report.getAnnonce().getTitre() + " » ?")) {
                adminAction(feedback, () -> {
                    nav.signalements.traiter(report.getId(), true);
                    nav.admin();
                }, "Signalement traité.");
            }
        });
        var cannotTreat = javafx.beans.binding.Bindings.createBooleanBinding(
                () -> selected.get() == null || !"EN_ATTENTE".equals(selected.get().getStatut()), selected);
        close.disableProperty().bind(cannotTreat);
        remove.disableProperty().bind(cannotTreat);
        return box("panel", 10, label("Signalements", "section-title"), table, detail,
                flow(10, close, remove), feedback);
    }

    private static boolean confirm(String message) {
        return new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK)
                .showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private static void adminAction(Label feedback, Runnable action, String success) {
        try {
            action.run();
            feedback.setText(success);
        } catch (IllegalArgumentException | IllegalStateException error) {
            feedback.setText(error.getMessage());
        }
    }

    private static VBox metric(String name, int value) {
        var card = box("metric-card", 9, label(name, "muted"), label(Integer.toString(value), "metric"));
        card.setPrefWidth(162);
        return card;
    }

    private static VBox plot(String title, Chart chart) {
        var card = box("panel", 8, label(title, "card-title"), chart);
        card.setPrefWidth(410);
        card.setMaxWidth(410);
        chart.setPrefHeight(255);
        chart.setAnimated(false);
        return card;
    }

    private static BarChart<String, Number> monthlyChart(Map<YearMonth, Integer> months) {
        var chart = new BarChart<String, Number>(new CategoryAxis(), new NumberAxis());
        chart.setLegendVisible(false);
        var series = new XYChart.Series<String, Number>();
        var format = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH);
        months.forEach((month, count) -> series.getData().add(new XYChart.Data<>(month.format(format), count)));
        chart.getData().add(series);
        return chart;
    }

    private static PieChart distribution(Map<String, Integer> types) {
        var slices = FXCollections.<PieChart.Data>observableArrayList();
        types.forEach((type, count) -> slices.add(new PieChart.Data(
                DashboardView.typeName(type) + " (" + count + ")", count)));
        var chart = new PieChart(slices);
        chart.setLabelsVisible(false);
        return chart;
    }

    private static <T> TableColumn<T, String> column(String name, Function<T, String> getter) {
        var column = new TableColumn<T, String>(name);
        column.setCellValueFactory(row -> new ReadOnlyStringWrapper(getter.apply(row.getValue())));
        return column;
    }
}
