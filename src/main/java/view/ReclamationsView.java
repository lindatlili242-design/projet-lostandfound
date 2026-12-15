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
import model.Annonce;
import model.AgentDepot;
import model.Demande;
import model.DemandeRestitution;
import model.Citoyen;
import model.StatutAnnonce;
import model.StatutDemande;

import java.text.DateFormat;
import java.util.List;
import java.util.function.Function;

import static view.Ui.*;

final class ReclamationsView {
    private ReclamationsView() {}

    static Node create(Navigation nav) {
        var screen = page(label("Demandes et réclamations", "title"),
                liste(nav, nav.demandes.recues(), false));
        if (nav.users.getConnecte() instanceof Citoyen) {
            screen.getChildren().add(liste(nav, nav.demandes.mesDemandes(), true));
        }
        return screen;
    }

    static Node formulaire(Navigation nav, Annonce annonce) {
        var message = area("Message", 4);
        var preuve = area("Signes distinctifs ou preuve de propriété", 3);
        var erreur = label("", "error");
        var form = box("panel", 12, label(annonce.getTitre(), "section-title"), field("Message", message));
        if ("TROUVE".equals(annonce.getType())) form.getChildren().add(field("Preuve de propriété", preuve));
        form.getChildren().addAll(erreur, button("Envoyer la demande", "primary", () -> {
            try {
                switch (annonce.getType()) {
                    case "TROUVE" -> nav.demandes.reclamer(annonce.getId(), message.getText(), preuve.getText());
                    case "DON" -> nav.demandes.demanderDon(annonce.getId(), message.getText());
                    case "ECHANGE" -> nav.demandes.proposerEchange(annonce.getId(), message.getText());
                    default -> throw new IllegalArgumentException("Cette annonce ne permet pas de demande.");
                }
                nav.reclamations();
            } catch (IllegalArgumentException | IllegalStateException error) {
                erreur.setText(error.getMessage());
            }
        }));
        return page(button("← Retour à l’annonce", "link", () -> nav.details(annonce)),
                label("Créer une demande", "title"), form);
    }

    private static Node liste(Navigation nav, List<Demande> claims, boolean envoyees) {
        var table = new TableView<Demande>();
        table.getColumns().add(column("Identifiant", claim -> "#" + claim.getId()));
        table.getColumns().add(column("Annonce", claim -> claim.getAnnonce().getTitre()));
        table.getColumns().add(column("Réclamant", claim -> claim.getDemandeur().getPrenom()
                + " " + claim.getDemandeur().getNom()));
        table.getColumns().add(column("Créée le", claim -> DateFormat.getDateTimeInstance()
                .format(claim.getDateDemande())));
        table.getColumns().add(column("Statut", claim -> claim.getStatut().toString()));
        table.setItems(FXCollections.observableArrayList(claims.reversed()));
        table.setPlaceholder(label("Aucune demande.", "muted"));
        table.setPrefHeight(270);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        var details = box("panel", 12, label("Détails de la réclamation", "section-title"),
                label("Sélectionnez une réclamation pour consulter son contenu.", "muted"));
        table.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) -> {
            if (selected == null) {
                details.getChildren().setAll(label("Détails de la réclamation", "section-title"),
                        label("Sélectionnez une réclamation pour consulter son contenu.", "muted"));
            } else {
                                details.getChildren().setAll(detail(nav, selected, envoyees));
            }
        });

        return col(12, label(envoyees ? "Demandes envoyées" : "Demandes reçues", "section-title"), table, details);
    }

        private static Node detail(Navigation nav, Demande claim, boolean envoyee) {
        var claimant = claim.getDemandeur();
                var accept = button("Accepter", "primary", () -> accepter(nav, claim));
                var refuse = button("Refuser", "outline", () -> refuser(nav, claim));
                boolean enAttente = claim.getStatut() == StatutDemande.EN_ATTENTE;
                accept.setDisable(!enAttente);
                refuse.setDisable(!enAttente);


        var actions = flow(8);
        if (envoyee) {
            var annuler = button("Annuler ma demande", "outline", () -> {
                try {
                    nav.demandes.annuler(claim.getId());
                    nav.reclamations();
                } catch (IllegalArgumentException | IllegalStateException error) {
                    erreur(error.getMessage());
                }
            });
            annuler.setDisable(!enAttente && (claim.getStatut() != StatutDemande.ACCEPTEE
                    || claim.getAnnonce().getStatut() == StatutAnnonce.CLOTUREE));
            actions.getChildren().add(annuler);
        } else {
            actions.getChildren().addAll(accept, refuse);
            if (claim instanceof DemandeRestitution && nav.users.getConnecte() instanceof AgentDepot) {
                var remettre = button("Confirmer la restitution", "outline", () -> {
                    try {
                        nav.depots.confirmerRemise(claim.getId());
                        nav.reclamations();
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        erreur(error.getMessage());
                    }
                });
                remettre.setDisable(claim.getStatut() != StatutDemande.ACCEPTEE
                        || claim.getAnnonce().getStatut() != StatutAnnonce.RESERVEE);
                actions.getChildren().add(remettre);
            } else if (!(claim instanceof DemandeRestitution) && claim.getStatut() == StatutDemande.ACCEPTEE
                    && claim.getAnnonce().getStatut() == StatutAnnonce.RESERVEE) {
                actions.getChildren().add(button("Confirmer la remise", "outline", () -> {
                    try {
                        nav.demandes.confirmerRestitution(claim.getId());
                        nav.reclamations();
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        erreur(error.getMessage());
                    }
                }));
            }
        }


        var contenu = col(12,
                row(10, label("Demande #" + claim.getId(), "section-title"), spacer(),
                        label(claim.getStatut().toString(), "badge")),
                row(18,
                        value("Annonce", "#" + claim.getAnnonce().getId() + " · " + claim.getAnnonce().getTitre()),
                        value("Réclamant", claimant.getPrenom() + " " + claimant.getNom()),
                        value("Créée le", DateFormat.getDateTimeInstance().format(claim.getDateDemande()))),
                value("Message du citoyen", claim.getMessage().isBlank() ? "Aucun message fourni." : claim.getMessage()));
        if (claim instanceof DemandeRestitution restitution) {
            contenu.getChildren().add(value("Preuve de propriété", restitution.getPreuve()));
        }
        if (claim.getMotifRefus() != null) contenu.getChildren().add(value("Motif du refus", claim.getMotifRefus()));
        contenu.getChildren().add(actions);
        return contenu;
    }

        private static void accepter(Navigation nav, Demande claim) {
                try {
                        nav.demandes.accepter(claim.getId());
                        info("Réclamation acceptée", "La réclamation a été acceptée. Le citoyen en sera informé.");
                        nav.reclamations();
                } catch (IllegalArgumentException | IllegalStateException error) {
                        erreur(error.getMessage());
                }
        }

        private static void refuser(Navigation nav, Demande claim) {
                var dialogue = new TextInputDialog();
                dialogue.setTitle("Refuser la réclamation");
                dialogue.setHeaderText("Réclamation #" + claim.getId());
                dialogue.setContentText(claim instanceof DemandeRestitution ? "Motif du refus (obligatoire)" : "Motif du refus (facultatif)");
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

    private static TableColumn<Demande, String> column(
            String heading, Function<Demande, String> value) {
        var column = new TableColumn<Demande, String>(heading);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }
}