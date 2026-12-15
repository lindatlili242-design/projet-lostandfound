package service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

final class BaseServeur {
    private final Path fichier;
    private final String url;

    BaseServeur(Path fichier) throws SQLException {
        this.fichier = fichier.toAbsolutePath().normalize();
        url = "jdbc:sqlite:" + this.fichier;
        try (var connexion = DriverManager.getConnection(url); var commande = connexion.createStatement()) {
            commande.execute("PRAGMA journal_mode = WAL");
            commande.execute("""
                    CREATE TABLE IF NOT EXISTS etat_application (
                        id INTEGER PRIMARY KEY CHECK (id = 1), donnees BLOB NOT NULL
                    )
                    """);
        }
    }

    DonneesApplication charger() throws IOException, SQLException {
        DonneesApplication donnees;
        try (var connexion = DriverManager.getConnection(url);
             var commande = connexion.createStatement();
             var resultat = commande.executeQuery("SELECT donnees FROM etat_application WHERE id = 1")) {
            donnees = resultat.next()
                    ? DonneesApplication.lireEtat(new ByteArrayInputStream(resultat.getBytes(1)))
                    : new DonneesApplication();
        }
        donnees.ouvrirCatalogues(fichier);
        return donnees;
    }

    void sauvegarder(DonneesApplication donnees) throws IOException, SQLException {
        var octets = new ByteArrayOutputStream();
        try (var sortie = new ObjectOutputStream(octets)) {
            sortie.writeObject(donnees);
        }
        try (var connexion = DriverManager.getConnection(url); var commande = connexion.prepareStatement("""
                INSERT INTO etat_application (id, donnees) VALUES (1, ?)
                ON CONFLICT(id) DO UPDATE SET donnees = excluded.donnees
                """)) {
            commande.setBytes(1, octets.toByteArray());
            commande.executeUpdate();
        }
    }
}
