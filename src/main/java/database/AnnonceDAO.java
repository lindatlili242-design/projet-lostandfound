package database;

import model.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class AnnonceDAO {
    // Obtenir une connexion à la base de données
        private Connection getConnection() throws SQLException {
            Connection cnx = DataBaseConnexion.getConnection();

            if (cnx == null) {
                throw new SQLException("Impossible de se connecter à la base de données.");
            }

            return cnx;
        }

        // Convertir le statut Java vers le statut SQLite
        private String convertirStatut(StatutAnnonce statut) {
            if (statut == StatutAnnonce.CLOTUREE) {
                return "CLOTUREE";
            }
            return "OUVERTE";
        }

        // Convertir le statut SQLite vers le statut Java
        private StatutAnnonce convertirStatut(String statut) {
            if ("CLOTUREE".equalsIgnoreCase(statut)) {
                return StatutAnnonce.CLOTUREE;
            }
            return StatutAnnonce.DISPONIBLE;
        }

        // Récupérer la date de l'événement selon le type d'annonce
        private Date getDateEvenement(Annonce annonce) {
            if (annonce instanceof AnnoncePerdue) {
                return ((AnnoncePerdue) annonce).getDatePerte();
            }

            if (annonce instanceof AnnonceTrouvee) {
                return ((AnnonceTrouvee) annonce).getDateTrouvaille();
            }

            throw new IllegalArgumentException("Type d'annonce non valide.");
        }

        // Récupérer le lieu de l'événement selon le type d'annonce
        private String getLieuEvenement(Annonce annonce) {
            if (annonce instanceof AnnoncePerdue) {
                return ((AnnoncePerdue) annonce).getLieuPerte();
            }

            if (annonce instanceof AnnonceTrouvee) {
                return ((AnnonceTrouvee) annonce).getLieuTrouvaille();
            }

            throw new IllegalArgumentException("Type d'annonce non valide.");
        }

        // Vérifier les informations obligatoires
        private void validerAnnonce(Annonce annonce) {
            if (annonce == null) {
                throw new IllegalArgumentException("L'annonce est obligatoire.");
            }

            if (annonce.getTitre() == null || annonce.getTitre().isBlank()) {
                throw new IllegalArgumentException("Le titre est obligatoire.");
            }

            if (annonce.getDescription() == null || annonce.getDescription().isBlank()) {
                throw new IllegalArgumentException("La description est obligatoire.");
            }

            if (annonce.getCategorie() == null) {
                throw new IllegalArgumentException("La catégorie est obligatoire.");
            }

            if (annonce.getAuteurId() <= 0) {
                throw new IllegalArgumentException("L'identifiant de l'auteur est invalide.");
            }

            if (getDateEvenement(annonce) == null) {
                throw new IllegalArgumentException("La date de l'événement est obligatoire.");
            }

            if (getLieuEvenement(annonce) == null
                    || getLieuEvenement(annonce).isBlank()) {
                throw new IllegalArgumentException("Le lieu est obligatoire.");
            }
        }

        // Publier une annonce perdue ou trouvée
        public int publierAnnonce(Annonce annonce) throws SQLException {

            validerAnnonce(annonce);

            String sql = """
                INSERT INTO annonce
                (titre, description, type_annonce, date_evenement,
                 lieu, statut, date_publication, id_utilisateur, id_categorie)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

            annonce.publier();

            try (Connection cnx = getConnection();
                 PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setString(1, annonce.getTitre());
                ps.setString(2, annonce.getDescription());
                ps.setString(3, annonce.getType());

                ps.setDate(4, new java.sql.Date(
                        getDateEvenement(annonce).getTime()));

                ps.setString(5, getLieuEvenement(annonce));
                ps.setString(6, convertirStatut(annonce.getStatut()));

                ps.setTimestamp(7, new Timestamp(
                        annonce.getDatePublication().getTime()));

                ps.setInt(8, annonce.getAuteurId());
                ps.setInt(9, annonce.getCategorie().getId());

                ps.executeUpdate();

                // Récupérer l'identifiant généré par SQLite
                try (Statement st = cnx.createStatement();
                     ResultSet rs = st.executeQuery(
                             "SELECT last_insert_rowid()")) {

                    if (rs.next()) {
                        int id = rs.getInt(1);
                        annonce.setId(id);
                        return id;
                    }
                }
            }

            return -1;
        }

        // Modifier une annonce existante
        public boolean modifierAnnonce(Annonce annonce) throws SQLException {

            validerAnnonce(annonce);

            if (annonce.getId() <= 0) {
                throw new IllegalArgumentException("Identifiant invalide.");
            }

            String sql = """
                UPDATE annonce
                SET titre = ?,
                    description = ?,
                    date_evenement = ?,
                    lieu = ?,
                    statut = ?,
                    id_categorie = ?
                WHERE id = ?
                AND type_annonce = ?
                AND id_utilisateur = ?
                """;

            try (Connection cnx = getConnection();
                 PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setString(1, annonce.getTitre());
                ps.setString(2, annonce.getDescription());

                ps.setDate(3, new java.sql.Date(
                        getDateEvenement(annonce).getTime()));

                ps.setString(4, getLieuEvenement(annonce));
                ps.setString(5, convertirStatut(annonce.getStatut()));
                ps.setInt(6, annonce.getCategorie().getId());
                ps.setInt(7, annonce.getId());
                ps.setString(8, annonce.getType());
                ps.setInt(9, annonce.getAuteurId());

                return ps.executeUpdate() > 0;
            }
        }

        // Supprimer logiquement une annonce
        public boolean supprimerAnnonce(int id, int auteurId) throws SQLException {

            String sql = """
                UPDATE annonce
                SET statut = 'CLOTUREE'
                WHERE id = ?
                AND id_utilisateur = ?
                """;

            try (Connection cnx = getConnection();
                 PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, id);
                ps.setInt(2, auteurId);

                return ps.executeUpdate() > 0;
            }
        }

        // Afficher les détails d'une annonce
        public Annonce afficherDetails(int id) throws SQLException {

            String sql = """
                SELECT a.*, c.nom AS categorie_nom,
                       c.description AS categorie_description
                FROM annonce a
                JOIN categorie c ON a.id_categorie = c.id
                WHERE a.id = ?
                """;

            try (Connection cnx = getConnection();
                 PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, id);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return convertirResultat(rs);
                    }
                }
            }

            return null;
        }

        // Afficher toutes les annonces
        public List<Annonce> afficherToutesLesAnnonces() throws SQLException {

            List<Annonce> annonces = new ArrayList<>();

            String sql = """
                SELECT a.*, c.nom AS categorie_nom,
                       c.description AS categorie_description
                FROM annonce a
                JOIN categorie c ON a.id_categorie = c.id
                ORDER BY a.date_publication DESC
                """;

            try (Connection cnx = getConnection();
                 PreparedStatement ps = cnx.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    annonces.add(convertirResultat(rs));
                }
            }

            return annonces;
        }

        // Convertir une ligne SQLite en objet Java
        private Annonce convertirResultat(ResultSet rs) throws SQLException {

            int id = rs.getInt("id");
            String titre = rs.getString("titre");
            String description = rs.getString("description");
            String type = rs.getString("type_annonce");
            String lieu = rs.getString("lieu");

            Date dateEvenement = rs.getDate("date_evenement");
            Timestamp datePublicationSQL =
                    rs.getTimestamp("date_publication");

            Date datePublication = datePublicationSQL != null
                    ? new Date(datePublicationSQL.getTime())
                    : null;

            StatutAnnonce statut =
                    convertirStatut(rs.getString("statut"));

            int auteurId = rs.getInt("id_utilisateur");

            Categorie categorie = new Categorie(
                    rs.getInt("id_categorie"),
                    rs.getString("categorie_nom"),
                    rs.getString("categorie_description")
            );

            if ("PERDU".equalsIgnoreCase(type)) {

                return new AnnoncePerdue(
                        id, titre, description, lieu,
                        datePublication, statut, categorie, auteurId,
                        dateEvenement, lieu
                );

            } else if ("TROUVE".equalsIgnoreCase(type)) {

                return new AnnonceTrouvee(
                        id, titre, description, lieu,
                        datePublication, statut, categorie, auteurId,
                        dateEvenement, lieu
                );
            }

            throw new SQLException("Type d'annonce non reconnu : " + type);
        }
    }

