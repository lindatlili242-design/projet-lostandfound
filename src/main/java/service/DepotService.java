package service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import model.*;
import model.AgentDepot;
import model.Annonce;
import model.AnnonceTrouvee;
import model.Orientation;
import model.StatutAnnonce;

// Agent de dépôt : réception des objets trouvés et orientation des objets non réclamés (90 jours)
public class DepotService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private static final long DELAI = 90L * 86_400_000L;

    private final UtilisateurService utilisateurs;
    private final AnnonceService annonces;
    private final DemandeService demandes;
    private final CategorieService categories;
    private final NotificationService notifications;
    // numéro de l'annonce -> point de dépôt où se trouve l'objet
    private final ArrayList<PointDepot> points = new ArrayList<>();
    private int prochainPoint = 1;
    private final HashMap<Integer, String> objetsDeposes = new HashMap<>();

    public DepotService(UtilisateurService utilisateurs, AnnonceService annonces, DemandeService demandes,
                        CategorieService categories, NotificationService notifications) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
        this.demandes = demandes;
        this.categories = categories;
        this.notifications = notifications;
    }

    public java.util.List<PointDepot> points() {
        Acces.admin(utilisateurs);
        return pointsDisponibles();
    }

    public java.util.List<PointDepot> pointsDisponibles() {
        return java.util.List.copyOf(points);
    }

    public AnnonceTrouvee publierTrouve(String titre, String description, int categorieId, Date date,
                                       String lieu, Path photo, PointDepot point) {
        verifierPointChoisi(point);
        var annonce = annonces.publierTrouve(titre, description, categorieId, date, lieu, photo);
        annonce.setPointDepotPrevu(point);
        return annonce;
    }

    public OffreDon publierDon(String titre, String description, int categorieId, String lieu,
                                String etat, PointDepot point) {
        verifierPointChoisi(point);
        var annonce = annonces.publierDon(titre, description, categorieId, lieu, etat);
        annonce.setPointDepotPrevu(point);
        return annonce;
    }

    private void verifierPointChoisi(PointDepot point) {
        if (point != null && !points.contains(point))
            throw new IllegalArgumentException("Ce point de dépôt est indisponible.");
    }

    public String indicationDepot(Annonce annonce) {
        if (!(annonce instanceof AnnonceTrouvee || annonce instanceof OffreDon)) return "";
        PointDepot prevu = annonce.getPointDepotPrevu();
        String recu = pointDe(annonce.getId());
        if (recu != null) {
            var adresse = points.stream().filter(p -> p.getNom().equals(recu)).findFirst()
                    .map(p -> " · " + p.getAdresse()).orElse("");
            return "Déposé à " + recu + adresse;
        }
        if (prevu == null) return "Point de dépôt non renseigné";
        String libelle = annonce.getStatut() == StatutAnnonce.CLOTUREE ? "Point de dépôt choisi : " : "Dépôt prévu : ";
        return libelle + prevu.getNom() + " · " + prevu.getAdresse();
    }

    public PointDepot ajouterPoint(String nom, String adresse) {
        Acces.admin(utilisateurs);
        Acces.texte(nom, "Le nom du point");
        Acces.texte(adresse, "L’adresse du point");
        if (points.stream().anyMatch(point -> point.getNom().equalsIgnoreCase(nom.trim())))
            throw new IllegalArgumentException("Ce point de dépôt existe déjà.");
        var point = new PointDepot(prochainPoint++, nom.trim(), adresse.trim());
        points.add(point);
        return point;
    }

    public AgentDepot creerAgent(PointDepot point, String nom, String prenom, String email,
                                 String telephone, String motDePasse) {
        Acces.admin(utilisateurs);
        if (!points.contains(point)) throw new IllegalArgumentException("Sélectionnez un point de dépôt.");
        return utilisateurs.creerAgent(nom, prenom, email, telephone, motDePasse, point.getNom());
    }

    public java.util.List<AnnonceTrouvee> aReceptionner() {
        AgentDepot agent = Acces.agent(utilisateurs);
        return annonces.consulter().stream().filter(AnnonceTrouvee.class::isInstance)
                .map(AnnonceTrouvee.class::cast).filter(a -> !objetsDeposes.containsKey(a.getId()))
                .filter(a -> a.getPointDepotPrevu() == null
                        || a.getPointDepotPrevu().getNom().equals(agent.getPointDepot()))
                .toList();
    }

    public void confirmerRemise(int demandeId) {
        var agent = Acces.agent(utilisateurs);
        var demande = demandes.trouver(demandeId);
        int annonceId = demande.getAnnonce().getId();
        if (!(demande instanceof DemandeRestitution) || !agent.getPointDepot().equals(pointDe(annonceId)))
            throw new IllegalStateException("L’objet doit être réceptionné dans votre point de dépôt.");
        demandes.confirmerRestitution(demandeId);
        objetsDeposes.remove(annonceId);
    }

    // L'agent reçoit physiquement l'objet trouvé
    public void receptionner(int annonceId) {
        AgentDepot agent = Acces.agent(utilisateurs);
        AnnonceTrouvee t = trouvee(annonceId);
        if (!aReceptionner().contains(t)) throw new IllegalStateException("Cet objet ne peut pas être réceptionné.");
        objetsDeposes.put(annonceId, agent.getPointDepot());
        notifications.envoyer(t.getAuteurId(),
                "Votre objet « " + t.getTitre() + " » a été déposé : " + agent.getPointDepot() + ".");
    }
    public String pointDe(int annonceId) { return objetsDeposes.get(annonceId); }

    // Objets déposés, sans réclamation en cours, trouvés depuis au moins 90 jours
    public ArrayList<AnnonceTrouvee> nonReclamees() {
        AgentDepot agent = Acces.agent(utilisateurs);
        ArrayList<AnnonceTrouvee> r = new ArrayList<>();
        long maintenant = new Date().getTime();
        for (Annonce a : annonces.liste()) {
            if (!(a instanceof AnnonceTrouvee) || !agent.getPointDepot().equals(pointDe(a.getId()))) continue;
            AnnonceTrouvee t = (AnnonceTrouvee) a;
            if (t.getStatut() == StatutAnnonce.DISPONIBLE && !demandes.aDemandeEnAttente(t.getId())
                    && maintenant - t.getDateTrouvaille().getTime() >= DELAI) r.add(t);
        }
        return r;
    }
    // Document officiel -> autorité, appareil électronique -> recyclage, objet personnel -> association
    public Orientation orienter(int annonceId) {
        AnnonceTrouvee t = trouvee(annonceId);
        if (!nonReclamees().contains(t)) throw new IllegalStateException("Cet objet ne peut pas être orienté.");
        Orientation o;
        switch (categories.getNature(t.getCategorie())) {
            case DOCUMENT_OFFICIEL: o = Orientation.AUTORITE; break;
            case ELECTRONIQUE: o = Orientation.RECYCLAGE; break;
            default: o = Orientation.ASSOCIATION;
        }
        annonces.cloturerAnnonce(t);
        objetsDeposes.remove(annonceId);
        notifications.envoyer(t.getAuteurId(), "Votre objet « " + t.getTitre() + " » a été orienté : " + o + ".");
        return o;
    }

    private AnnonceTrouvee trouvee(int id) {
        Annonce a = annonces.trouver(id);
        if (!(a instanceof AnnonceTrouvee)) throw new IllegalArgumentException("Ce n'est pas un objet trouvé.");
        return (AnnonceTrouvee) a;
    }
}
