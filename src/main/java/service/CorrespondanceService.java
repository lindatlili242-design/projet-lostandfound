
package service;

import database.DataBaseConnexion;
import model.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CorrespondanceService {

    private final AnnonceService annonceService;

    public CorrespondanceService() {
        this.annonceService = new AnnonceService();
    }

    // Enregistrer une nouvelle correspondance
    public boolean enregistrer(Correspondance c) throws SQLException {

        if (c == null || !c.verifierCorrespondance()) {
            return false;
        }

        if (existeDeja(
                c.getAnnoncePerdue().getId(),
                c.getAnnonceTrouvee().getId())) {
            return false;
        }

        String sql = """
                INSERT INTO correspondance
                (id_annonce_perdue, id_annonce_trouvee,
                 score_similarite, date_detection, statut)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection cnx = DataBaseConnexion.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            ps.setInt(1, c.getAnnoncePerdue().getId());
            ps.setInt(2, c.getAnnonceTrouvee().getId());
            ps.setDouble(3, c.getScoreSimilarite());
            ps.setTimestamp(4, new Timestamp(
                    c.getDateDetection().getTime()));
            ps.setString(5, c.getStatut());

            int lignes = ps.executeUpdate();

            if (lignes > 0) {
                try (Statement st = cnx.createStatement();
                     ResultSet rs = st.executeQuery(
                             "SELECT last_insert_rowid()")) {

                    if (rs.next()) {
                        c.setId(rs.getInt(1));
                    }
                }
                return true;
            }
        }

        return false;
    }

    // Vérifier si la correspondance existe déjà
    public boolean existeDeja(int idPerdue, int idTrouvee)
            throws SQLException {

        String sql = """
                SELECT COUNT(*) FROM correspondance
                WHERE id_annonce_perdue = ?
                AND id_annonce_trouvee = ?
                """;

        try (Connection cnx = DataBaseConnexion.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql)) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            ps.setInt(1, idPerdue);
            ps.setInt(2, idTrouvee);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    // Afficher toutes les correspondances
    public List<Correspondance> afficherToutes()
            throws SQLException {

        List<Correspondance> liste = new ArrayList<>();

        String sql = """
                SELECT * FROM correspondance
                ORDER BY score_similarite DESC
                """;

        try (Connection cnx = DataBaseConnexion.getConnection();
             PreparedStatement ps = cnx.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            while (rs.next()) {
                Correspondance c = convertirResultat(rs);

                if (c != null) {
                    liste.add(c);
                }
            }
        }

        return liste;
    }

    // Afficher les correspondances d'une annonce perdue
    public List<Correspondance> afficherParAnnoncePerdue(int id)
            throws SQLException {

        return afficherParCritere(
                "id_annonce_perdue", id);
    }

    // Afficher les correspondances d'une annonce trouvée
    public List<Correspondance> afficherParAnnonceTrouvee(int id)
            throws SQLException {

        return afficherParCritere(
                "id_annonce_trouvee", id);
    }

    // Méthode interne de recherche
    private List<Correspondance> afficherParCritere(
            String colonne, int id) throws SQLException {

        List<Correspondance> liste = new ArrayList<>();

        // Le nom de colonne provient uniquement des deux méthodes internes.
        String sql = "SELECT * FROM correspondance WHERE "
                + colonne + " = ? ORDER BY score_similarite DESC";

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, id);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Correspondance c = convertirResultat(rs);

                        if (c != null) {
                            liste.add(c);
                        }
                    }
                }
            }
        }

        return liste;
    }

    // Marquer une correspondance comme consultée
    public boolean marquerCommeConsultee(int id)
            throws SQLException {

        String sql = """
                UPDATE correspondance
                SET statut = 'CONSULTEE'
                WHERE id = ?
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, id);
                return ps.executeUpdate() > 0;
            }
        }
    }

    // Convertir une ligne SQL en objet Correspondance
    private Correspondance convertirResultat(ResultSet rs)
            throws SQLException {

        int idPerdue = rs.getInt("id_annonce_perdue");
        int idTrouvee = rs.getInt("id_annonce_trouvee");

        Annonce a1 = annonceService.afficherDetails(idPerdue);
        Annonce a2 = annonceService.afficherDetails(idTrouvee);

        if (!(a1 instanceof AnnoncePerdue)
                || !(a2 instanceof AnnonceTrouvee)) {
            return null;
        }

        return new Correspondance(
                rs.getInt("id"),
                (AnnoncePerdue) a1,
                (AnnonceTrouvee) a2,
                rs.getDouble("score_similarite"),
                new java.util.Date(
                        rs.getTimestamp("date_detection").getTime()),
                rs.getString("statut")
        );
    }
}
