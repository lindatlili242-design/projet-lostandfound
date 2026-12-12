package view;

import javafx.scene.Node;
import service.UtilisateurService;

import static view.Ui.*;

final class AdminContactsView {
    private AdminContactsView() {}

    static Node create(UtilisateurService users) {
        var id = text("Identifiant du citoyen");
        var result = label("", "muted");
        var find = button("Consulter", "primary", () -> {
            result.setText("");
            try {
                var contact = users.coordonneesCitoyen(Integer.parseInt(id.getText().strip()));
                String phone = contact.telephone();
                result.setText("Adresse e-mail : " + contact.email()
                        + "\nTéléphone : " + (phone == null || phone.isBlank() ? "Non renseigné" : phone));
            } catch (NumberFormatException error) {
                result.setText("Saisis un identifiant numérique.");
            } catch (IllegalArgumentException | IllegalStateException error) {
                result.setText(error.getMessage());
            }
        });
        id.textProperty().addListener((o, old, value) -> result.setText(""));
        id.setOnAction(event -> find.fire());
        return box("panel", 12, label("Coordonnées citoyen", "section-title"),
                field("Identifiant du citoyen", id), find, result);
    }
}
