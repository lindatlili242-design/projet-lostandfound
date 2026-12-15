package database;

import model.NatureObjet;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CategoriesSqlite {
    public record Ligne(int id, String nom, String description, NatureObjet nature) {}

    private final String url;

    public CategoriesSqlite(Path fichier) {
        this("jdbc:sqlite:" + fichier);
    }

    protected CategoriesSqlite(String url) {
        this.url = url;
    }

    protected Connection ouvrir() throws SQLException {
        var connexion = DriverManager.getConnection(url);
        try (var commande = connexion.createStatement()) {
            commande.execute("PRAGMA foreign_keys = ON");
            return connexion;
        } catch (SQLException erreur) {
            connexion.close();
            throw erreur;
        }
    }

    public void initialiser() throws SQLException {
        try (var connexion = ouvrir(); var commande = connexion.createStatement()) {
            connexion.setAutoCommit(false);
            commande.execute("""
                    CREATE TABLE IF NOT EXISTS categorie (
                        id INTEGER PRIMARY KEY AUTOINCREMENT, nom TEXT NOT NULL UNIQUE,
                        description TEXT, nature TEXT NOT NULL DEFAULT 'PERSONNEL'
                    )
                    """);
            boolean naturePresente = false;
            try (var colonnes = commande.executeQuery("PRAGMA table_info(categorie)")) {
                while (colonnes.next()) {
                    if ("nature".equalsIgnoreCase(colonnes.getString("name"))) naturePresente = true;
                }
            }
            if (!naturePresente) {
                commande.execute("ALTER TABLE categorie ADD COLUMN nature TEXT NOT NULL DEFAULT 'PERSONNEL'");
                commande.execute("UPDATE categorie SET nature = 'ELECTRONIQUE' WHERE nom = 'Électronique'");
            }
            boolean catalogueJamaisRempli;
            try (var etat = commande.executeQuery("""
                    SELECT NOT EXISTS (SELECT 1 FROM categorie)
                       AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'categorie')
                    """)) {
                catalogueJamaisRempli = etat.next() && etat.getBoolean(1);
            }
            if (catalogueJamaisRempli) ajouterCategoriesInitiales(commande);
            connexion.commit();
        }
    }

    protected void ajouterCategoriesInitiales(java.sql.Statement commande) throws SQLException {
        commande.executeUpdate("""
                        INSERT INTO categorie(nom, description, nature) VALUES
                          ('Électronique', 'Téléphones, écouteurs, chargeurs', 'ELECTRONIQUE'),
                          ('Clés & Papiers', 'Clés, cartes, portefeuilles', 'PERSONNEL'),
                          ('Vêtements & Accessoires', 'Vestes, sacs, lunettes', 'PERSONNEL'),
                          ('Livres & Fournitures', 'Livres, cahiers, fournitures', 'PERSONNEL'),
                          ('Maison & Loisirs', 'Ustensiles, vélos, jeux', 'PERSONNEL'),
                          ('Documents officiels', 'Passeports, permis, cartes d’identité', 'DOCUMENT_OFFICIEL'),
                          ('Sport', 'Ballons, raquettes et équipements sportifs', 'PERSONNEL')
                        """);
    }

    public List<Ligne> lister() throws SQLException {
        var lignes = new ArrayList<Ligne>();
        try (var connexion = ouvrir(); var requete = connexion.createStatement();
             var resultat = requete.executeQuery("SELECT id, nom, description, nature FROM categorie ORDER BY id")) {
            while (resultat.next()) lignes.add(new Ligne(resultat.getInt(1), resultat.getString(2),
                    resultat.getString(3), NatureObjet.valueOf(resultat.getString(4))));
        }
        return lignes;
    }

    public int ajouter(String nom, String description, NatureObjet nature) throws SQLException {
        try (var connexion = ouvrir(); var commande = connexion.prepareStatement(
                "INSERT INTO categorie(nom, description, nature) VALUES (?, ?, ?) RETURNING id")) {
            commande.setString(1, nom);
            commande.setString(2, description);
            commande.setString(3, nature.name());
            try (var resultat = commande.executeQuery()) {
                if (!resultat.next()) throw new SQLException("Identifiant de catégorie indisponible.");
                return resultat.getInt(1);
            }
        }
    }

    public void modifier(int id, String nom, String description, NatureObjet nature) throws SQLException {
        try (var connexion = ouvrir(); var commande = connexion.prepareStatement(
                "UPDATE categorie SET nom = ?, description = ?, nature = ? WHERE id = ?")) {
            commande.setString(1, nom);
            commande.setString(2, description);
            commande.setString(3, nature.name());
            commande.setInt(4, id);
            if (commande.executeUpdate() != 1) throw new SQLException("Catégorie introuvable dans SQLite.");
        }
    }

    public void supprimer(int id) throws SQLException {
        try (var connexion = ouvrir(); var commande = connexion.prepareStatement("DELETE FROM categorie WHERE id = ?")) {
            commande.setInt(1, id);
            if (commande.executeUpdate() != 1) throw new SQLException("Catégorie introuvable dans SQLite.");
        }
    }
}
