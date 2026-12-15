package view;

import distant.ClientEcocity;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import service.DonneesApplication;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class FrontendPreview {
    private static final String SERVEUR_PAR_DEFAUT = "https://ecocity-lostandfound.onrender.com";
    public static void main(String[] args) {
        Application.launch(PreviewApplication.class, args);
    }

    public static final class PreviewApplication extends Application {
        private DonneesApplication donnees;
        private boolean sauvegardee;

        @Override public void start(Stage stage) {
            String serveur = System.getenv("ECOCITY_SERVER_URL");
            if (serveur == null || serveur.isBlank()) serveur = SERVEUR_PAR_DEFAUT;
            if (!"local".equalsIgnoreCase(serveur.strip())) {
                try {
                    configurerFenetre(stage, new NavigationDistante(new ClientEcocity(serveur)));
                } catch (IllegalArgumentException erreur) {
                    new Alert(Alert.AlertType.ERROR, erreur.getMessage()).showAndWait();
                    Platform.exit();
                }
                return;
            }
            try {
                donnees = DonneesApplication.ouvrir(Path.of("ecocity-data.ser"));
                initialiserCompte();
            } catch (IOException | IllegalArgumentException error) {
                if (donnees != null) {
                    try { donnees.close(); }
                    catch (IOException closeError) { error.addSuppressed(closeError); }
                    donnees = null;
                }
                new Alert(Alert.AlertType.ERROR, "Impossible de démarrer ECOCITY. " + error.getMessage()).showAndWait();
                Platform.exit();
                return;
            }

            configurerFenetre(stage, new Navigation(donnees));
            stage.setOnCloseRequest(event -> {
                try {
                    donnees.sauvegarder();
                    sauvegardee = true;
                } catch (IOException error) {
                    event.consume();
                    new Alert(Alert.AlertType.ERROR, "La sauvegarde a échoué. " + error.getMessage()).showAndWait();
                }
            });
        }

        private void configurerFenetre(Stage stage, javafx.scene.Parent navigation) {
            Scene scene = new Scene(navigation, 1180, 820);
            scene.getStylesheets().add(getClass().getResource("/view/ecocity.css").toExternalForm());
            stage.getIcons().add(new Image(getClass().getResource("/view/logo.png").toExternalForm()));
            stage.setTitle("ECOCITY · Lost & Found");
            stage.setMinWidth(760);
            stage.setMinHeight(560);
            stage.setScene(scene);
            stage.show();
        }

        private void initialiserCompte() throws IOException {
            String email = System.getenv("ECOCITY_PREVIEW_ADMIN_EMAIL");
            String password = System.getenv("ECOCITY_PREVIEW_ADMIN_PASSWORD");
            if (email != null && password != null) {
                donnees.initialiserAdmin("Admin", "Principal", email, password);
                return;
            }
            var fichier = Path.of(".ecocity-admin.properties");
            if (Files.notExists(fichier)) return;
            var compte = new Properties();
            try (var reader = Files.newBufferedReader(fichier)) {
                compte.load(reader);
            }
            donnees.initialiserAdmin(compte.getProperty("nom", ""), compte.getProperty("prenom", ""),
                    compte.getProperty("email", ""), compte.getProperty("password", ""));
        }

        @Override public void stop() throws IOException {
            if (donnees == null) return;
            try (var session = donnees) {
                if (!sauvegardee) session.sauvegarder();
            }
        }
    }
}
