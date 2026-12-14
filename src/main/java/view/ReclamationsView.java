package view;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import model.DemandeRestitution;

import java.text.DateFormat;
import java.util.List;
import java.util.function.Function;

import static view.Ui.*;

final class ReclamationsView {
    private ReclamationsView() {}

    static Node create(Navigation nav) {
        List<DemandeRestitution> claims = nav.demandes.recues().stream()
                .filter(DemandeRestitution.class::isInstance)
                .map(DemandeRestitution.class::cast)
                .toList();

        var table = new TableView<DemandeRestitution>();
        table.getColumns().add(column("Identifiant", claim -> "#" + claim.getId()));
        table.getColumns().add(column("Annonce", claim -> claim.getAnnonce().getTitre()));
        table.getColumns().add(column("Réclamant", claim -> claim.getDemandeur().getPrenom()
                + " " + claim.getDemandeur().getNom()));
        table.getColumns().add(column("Créée le", claim -> DateFormat.getDateTimeInstance()
                .format(claim.getDateDemande())));
        table.getColumns().add(column("Statut", claim -> claim.getStatut().toString()));
        table.setItems(FXCollections.observableArrayList(claims.reversed()));
        table.setPlaceholder(label("Aucune réclamation reçue.", "muted"));
        table.setPrefHeight(270);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        var details = box("panel", 12, label("Détails de la réclamation", "section-title"),
                label("Sélectionnez une réclamation pour consulter son contenu.", "muted"));
        table.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) -> {
            if (selected == null) {
                details.getChildren().setAll(label("Détails de la réclamation", "section-title"),
                        label("Sélectionnez une réclamation pour consulter son contenu.", "muted"));
            } else {
                details.getChildren().setAll(detail(selected));
            }
        });

        var count = claims.size() + (claims.size() == 1 ? " réclamation reçue" : " réclamations reçues");
        return page(label("Réclamations reçues", "title"), label(count, "muted"), table, details);
    }

    private static Node detail(DemandeRestitution claim) {
        var claimant = claim.getDemandeur();
        var actions = flow(8, button("Accepter", "primary", () -> {}),
                button("Refuser", "outline", () -> {}),
                button("Confirmer la restitution", "outline", () -> {}));
        actions.getChildren().forEach(action -> action.setDisable(true));

        return box("panel", 12,
                row(10, label("Réclamation #" + claim.getId(), "section-title"), spacer(),
                        label(claim.getStatut().toString(), "badge")),
                row(18,
                        value("Annonce", "#" + claim.getAnnonce().getId() + " · " + claim.getAnnonce().getTitre()),
                        value("Réclamant", claimant.getPrenom() + " " + claimant.getNom()),
                        value("Créée le", DateFormat.getDateTimeInstance().format(claim.getDateDemande()))),
                value("Message du citoyen", claim.getMessage().isBlank() ? "Aucun message fourni." : claim.getMessage()),
                value("Preuve de propriété", claim.getPreuve()),
                actions);
    }

    private static VBox value(String heading, String content) {
                return col(5, label(heading, "caption"), label(content, "card-title"));
    }

    private static TableColumn<DemandeRestitution, String> column(
            String heading, Function<DemandeRestitution, String> value) {
        var column = new TableColumn<DemandeRestitution, String>(heading);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }
}