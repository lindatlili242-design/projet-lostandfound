package distant;

import java.util.List;

public final class Protocole {
    private Protocole() {}

    public record Inscription(String nom, String prenom, String email, String telephone, String motDePasse) {}
    public record Connexion(String email, String motDePasse, String role) {
        public Connexion(String email, String motDePasse) { this(email, motDePasse, null); }
    }
    public record Session(String jeton, int id, String prenom, String role) {}
    public record Categorie(int id, String nom) {
        @Override public String toString() { return nom; }
    }
    public record Publication(String type, String titre, String description, int categorieId, String lieu,
                              String date, String complement, String photo, Integer pointId) {}
    public record Annonce(int id, int auteurId, String type, String titre, String categorie, String lieu,
                          String statut, String date, String depot) {}
    public record Fiche(Annonce annonce, String details, String photo, boolean demandePossible) {}
    public record Demande(int annonceId, String message, String preuve) {}
    public record DemandeAffichee(int id, String titre, String type, String statut, String message, String preuve, boolean remisePossible) {}
    public record Demandes(List<DemandeAffichee> recues, List<DemandeAffichee> envoyees) {}
    public record Traitement(String action, String motif) {}
    public record Notification(int id, String contenu, boolean lue, int correspondance) {}
    public record Catalogue(List<Categorie> categories, List<Annonce> annonces, List<Point> points) {}
    public record Point(int id, String nom, String adresse) {
        @Override public String toString() { return nom + " · " + adresse; }
    }
    public record NouveauPoint(String nom, String adresse) {}
    public record NouvelAgent(int pointId, String nom, String prenom, String email, String telephone, String motDePasse) {}
    public record Compte(int id, String nom, String prenom, String role, boolean actif) {}
    public record EtatCompte(int id, boolean actif) {}
    public record Coordonnees(String email, String telephone) {}
    public record GestionCategorie(int id, String nom, String description, String nature) {}
    public record Signalement(int id, String annonce, String motif, String statut, String traitePar) {}
    public record TraitementSignalement(int id, boolean supprimerAnnonce) {}
    public record Statistiques(int utilisateurs, int annonces, int dons, int echanges,
                               java.util.Map<String, Integer> parMois, java.util.Map<String, Integer> parType) {}
    public record Administration(List<Compte> comptes, List<Point> points, List<Annonce> annonces,
                                 List<GestionCategorie> categories, List<Signalement> signalements, Statistiques statistiques) {}
    public record Depot(String point, List<Annonce> aReceptionner, List<Annonce> aOrienter) {}
    public record Notifications(List<Notification> notifications) {}
    public record Texte(String texte) {}
    public record Erreur(String erreur) {}
}
