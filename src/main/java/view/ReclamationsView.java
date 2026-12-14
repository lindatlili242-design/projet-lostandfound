package view;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.VBox;
import model.DemandeRestitution;
import model.StatutDemande;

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
                                details.getChildren().setAll(detail(nav, selected));
            }
        });

        var count = claims.size() + (claims.size() == 1 ? " réclamation reçue" : " réclamations reçues");
        return page(label("Réclamations reçues", "title"), label(count, "muted"), table, details);
    }

        private static Node detail(Navigation nav, DemandeRestitution claim) {
        var claimant = claim.getDemandeur();
                var accept = button("Accepter", "primary", () -> accepter(nav, claim));
                var refuse = button("Refuser", "outline", () -> refuser(nav, claim));
                boolean enAttente = claim.getStatut() == StatutDemande.EN_ATTENTE;
                accept.setDisable(!enAttente);
                refuse.setDisable(!enAttente);
                var confirmation = button("Confirmer la restitution", "outline", () -> confirmerRestitution(nav, claim));
                confirmation.setDisable(claim.getStatut() != StatutDemande.ACCEPTEE);
                var actions = flow(8, accept, refuse, confirmation);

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

        private static void accepter(Navigation nav, DemandeRestitution claim) {
                try {
                        nav.demandes.accepter(claim.getId());
                        info("Réclamation acceptée", "La réclamation a été acceptée. Le citoyen en sera informé.");
                        nav.reclamations();
                } catch (IllegalArgumentException | IllegalStateException error) {
                        erreur(error.getMessage());
                }
        }

        private static void refuser(Navigation nav, DemandeRestitution claim) {
                var dialogue = new TextInputDialog();
                dialogue.setTitle("Refuser la réclamation");
                dialogue.setHeaderText("Réclamation #" + claim.getId());
                dialogue.setContentText("Motif du refus (obligatoire)");
                dialogue.showAndWait().ifPresent(motif -> {
                        try {
                                nav.demandes.refuser(claim.getId(), motif);
                                info("Réclamation refusée", "La réclamation a été refusée. Le citoyen en sera informé.");
                                nav.reclamations();
                        } catch (IllegalArgumentException | IllegalStateException error) {
                                erreur(error.getMessage());
                        }
                });
        }

        private static void confirmerRestitution(Navigation nav, DemandeRestitution claim) {
                var dialogue = new Alert(Alert.AlertType.CONFIRMATION,
                                "Confirmez-vous que « " + claim.getAnnonce().getTitre() + " » a été remis à son propriétaire ?",
                                ButtonType.CANCEL, ButtonType.OK);
                dialogue.setTitle("Confirmer la restitution");
                dialogue.setHeaderText("Réclamation #" + claim.getId());
                if (dialogue.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
                try {
                        nav.demandes.confirmerRestitution(claim.getId());
                        info("Restitution confirmée", "La demande et l'annonce ont été mises à jour.");
                        nav.reclamations();
                } catch (IllegalArgumentException | IllegalStateException error) {
                        erreur(error.getMessage());
                }
        }

        private static void erreur(String message) {
                new Alert(Alert.AlertType.ERROR, message).showAndWait();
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