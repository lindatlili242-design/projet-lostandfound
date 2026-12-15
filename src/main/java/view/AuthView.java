package view;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import static view.Ui.*;

final class AuthView {
    private AuthView() {}

    enum Mode { INSCRIPTION, CITOYEN, AGENT, ADMIN }

    record Saisie(String nom, String prenom, String email, String telephone, String motDePasse) {}

    @FunctionalInterface
    interface Soumission {
        void executer(Saisie saisie, javafx.scene.control.Label feedback, Runnable effacer);
    }

    static Node create(Navigation nav, Mode mode) {
        return create(mode, selected -> {
            switch (selected) {
                case ADMIN -> nav.adminLogin();
                case AGENT -> nav.agentLogin();
                case CITOYEN, INSCRIPTION -> nav.auth(selected == Mode.INSCRIPTION);
            }
        }, (saisie, feedback, effacer) -> {
            try {
                if (mode == Mode.INSCRIPTION)
                    nav.users.inscrire(saisie.nom(), saisie.prenom(), saisie.email(), saisie.telephone(), saisie.motDePasse());
                var account = switch (mode) {
                    case ADMIN -> nav.users.authentifierAdmin(saisie.email(), saisie.motDePasse());
                    case AGENT -> nav.users.authentifierAgent(saisie.email(), saisie.motDePasse());
                    case CITOYEN, INSCRIPTION -> nav.users.authentifierCitoyen(saisie.email(), saisie.motDePasse());
                };
                if (account == null) {
                    feedback.setText("Identifiants incorrects ou compte inactif.");
                    effacer.run();
                    return;
                }
                effacer.run();
                nav.afterLogin();
            } catch (IllegalArgumentException error) {
                feedback.setText(error.getMessage());
            }
        });
    }

    static Node create(Mode mode, java.util.function.Consumer<Mode> naviguer, Soumission soumettre) {
        boolean register = mode == Mode.INSCRIPTION;
        boolean admin = mode == Mode.ADMIN;
        boolean agent = mode == Mode.AGENT;
        var intro = box("auth-story", 13,
                label(admin || agent ? "Accès réservé" : register ? "Rejoins la communauté" : "Bon retour parmi nous", "badge"),
                label(admin ? "Espace administration" : agent ? "Espace dépôt" : register ? "Aide les objets perdus à retrouver leur foyer." : "Ravi de te revoir.", "title"),
                label(admin ? "Accède aux statistiques et à la modération des annonces."
                        : agent ? "Réceptionne les objets et confirme leur restitution." : register ? "Crée un compte pour publier des annonces et aider tes voisins."
                        : "Consulte les annonces et publie un objet perdu ou trouvé.", "muted"),
                picture("communaute.jpg", 228));
        intro.setPrefWidth(365);
        intro.setMinWidth(250);
        intro.setAlignment(Pos.CENTER_LEFT);

        var email = text("prenom@exemple.tn");
        var password = new PasswordField();
        password.setPromptText("Mot de passe");
        var name = text("Nom");
        var firstName = text("Prénom");
        var phone = text("+216");
        var repeated = new PasswordField();
        repeated.setPromptText("Répète le mot de passe");
        var consent = new CheckBox("J’accepte les conditions d’utilisation");
        var feedback = label("", "error");
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        var form = box("auth-form", 12,
                label(switch (mode) {
                    case ADMIN -> "Connexion administrateur";
                    case AGENT -> "Connexion agent de dépôt";
                    case CITOYEN -> "Connexion citoyen";
                    case INSCRIPTION -> "Créer ton compte";
                }, "section-title"));
        if (register) form.getChildren().addAll(row(12, field("Prénom", firstName), field("Nom", name)), field("Téléphone (facultatif)", phone));
        form.getChildren().addAll(field("Adresse e-mail", email), field("Mot de passe", password));
        if (register) form.getChildren().addAll(field("Confirmation", repeated), consent);

        var submit = button(register ? "Créer un compte" : "Se connecter", "primary", () -> {
            String address = email.getText().strip();
            String secretValue = password.getText();

            if (address.isEmpty() || secretValue.isBlank()) {
                feedback.setText("Renseigne ton adresse e-mail et ton mot de passe.");
                return;
            }
            if (register && (!secretValue.equals(repeated.getText()) || !consent.isSelected())) {
                feedback.setText("Confirme ton mot de passe et accepte les conditions.");
                return;
            }

            soumettre.executer(new Saisie(name.getText().strip(), firstName.getText().strip(),
                    address, phone.getText().strip(), secretValue), feedback, () -> {
                password.clear();
                repeated.clear();
            });
        });
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        form.getChildren().addAll(feedback, submit);
        if (admin || agent) {
            form.getChildren().add(button("Retour à la connexion citoyen", "link", () -> naviguer.accept(Mode.CITOYEN)));
        } else if (register) {
            form.getChildren().add(button("Déjà un compte ? Se connecter", "link", () -> naviguer.accept(Mode.CITOYEN)));
        } else {
            form.getChildren().addAll(
                    button("Nouveau sur Lost & Found ? Créer un compte", "link", () -> naviguer.accept(Mode.INSCRIPTION)),
                    button("Connexion agent de dépôt", "link", () -> naviguer.accept(Mode.AGENT)),
                    button("Connexion administrateur", "link", () -> naviguer.accept(Mode.ADMIN)));
        }
        form.setMinWidth(280);
        HBox.setHgrow(form, Priority.ALWAYS);
        var card = row(0, intro, form);
        card.getStyleClass().add("auth-card");
        card.setMaxWidth(890);
        var screen = page(card);
        screen.setAlignment(Pos.TOP_CENTER);
        return screen;
    }
}
