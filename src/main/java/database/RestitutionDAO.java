package database;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class RestitutionDAO {
    private final String url;

    public RestitutionDAO(Path fichier) {
        this("jdbc:sqlite:" + fichier.toAbsolutePath().normalize());
    }

    public RestitutionDAO(String url) {
        this.url = url;
    }

    public void initialiser() throws SQLException {
        try (var connexion = DriverManager.getConnection(url);
             var commande = connexion.createStatement()) {
            commande.execute("""
                    CREATE TABLE IF NOT EXISTS ecocity_bf09_restitution (
                        id_demande INTEGER NOT NULL,
                        date_demande_ms INTEGER NOT NULL,
                        id_annonce INTEGER NOT NULL,
                        id_demandeur INTEGER NOT NULL,
                        statut_demande TEXT NOT NULL CHECK (statut_demande = 'RESTITUEE'),
                        statut_annonce TEXT NOT NULL CHECK (statut_annonce = 'CLOTUREE'),
                        date_confirmation_ms INTEGER NOT NULL,
                        PRIMARY KEY (id_demande, date_demande_ms, id_annonce, id_demandeur)
                    )
                    """);
        }
    }

    public void enregistrerRestitution(int demandeId, long dateDemande, int annonceId,
                                       int demandeurId) throws SQLException {
        String sql = """
                INSERT INTO ecocity_bf09_restitution (
                    id_demande, date_demande_ms, id_annonce, id_demandeur,
                    statut_demande, statut_annonce, date_confirmation_ms
                ) VALUES (?, ?, ?, ?, 'RESTITUEE', 'CLOTUREE', ?)
                ON CONFLICT (id_demande, date_demande_ms, id_annonce, id_demandeur)
                DO UPDATE SET date_confirmation_ms = excluded.date_confirmation_ms
                """;
        try (var connexion = DriverManager.getConnection(url);
             var commande = connexion.prepareStatement(sql)) {
            commande.setInt(1, demandeId);
            commande.setLong(2, dateDemande);
            commande.setInt(3, annonceId);
            commande.setInt(4, demandeurId);
            commande.setLong(5, System.currentTimeMillis());
            commande.executeUpdate();
        }
    }

    public boolean restitutionEnregistree(int demandeId, long dateDemande, int annonceId,
                                          int demandeurId) throws SQLException {
        String sql = """
                SELECT 1 FROM ecocity_bf09_restitution
                WHERE id_demande = ? AND date_demande_ms = ? AND id_annonce = ? AND id_demandeur = ?
                  AND statut_demande = 'RESTITUEE' AND statut_annonce = 'CLOTUREE'
                """;
        try (var connexion = DriverManager.getConnection(url);
             var commande = connexion.prepareStatement(sql)) {
            commande.setInt(1, demandeId);
            commande.setLong(2, dateDemande);
            commande.setInt(3, annonceId);
            commande.setInt(4, demandeurId);
            try (var resultat = commande.executeQuery()) {
                return resultat.next();
            }
        }
    }
}