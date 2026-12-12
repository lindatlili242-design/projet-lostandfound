package service;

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
public class DepotService {
    private static final long DELAI = 90L * 86_400_000L;

    private final UtilisateurService utilisateurs;
    private final AnnonceService annonces;
    private final DemandeService demandes;
    private final CategorieService categories;
    private final NotificationService notifications;
    // numéro de l'annonce -> point de dépôt où se trouve l'objet
    private final HashMap<Integer, String> objetsDeposes = new HashMap<>();

    public DepotService(UtilisateurService utilisateurs, AnnonceService annonces, DemandeService demandes,
                        CategorieService categories, NotificationService notifications) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
        this.demandes = demandes;
        this.categories = categories;
        this.notifications = notifications;
    }

    // L'agent reçoit physiquement l'objet trouvé
    public void receptionner(int annonceId) {
        AgentDepot agent = Acces.agent(utilisateurs);
        AnnonceTrouvee t = trouvee(annonceId);
        if (t.getStatut() == StatutAnnonce.CLOTUREE) throw new IllegalStateException("Annonce clôturée.");
        objetsDeposes.put(annonceId, agent.getPointDepot());
        notifications.envoyer(t.getAuteurId(),
                "Votre objet « " + t.getTitre() + " » a été déposé : " + agent.getPointDepot() + ".");
    }
    public String pointDe(int annonceId) { return objetsDeposes.get(annonceId); }

    // Objets déposés, sans réclamation en cours, trouvés depuis au moins 90 jours
    public ArrayList<AnnonceTrouvee> nonReclamees() {
        Acces.agent(utilisateurs);
        ArrayList<AnnonceTrouvee> r = new ArrayList<>();
        long maintenant = new Date().getTime();
        for (Annonce a : annonces.liste()) {
            if (!(a instanceof AnnonceTrouvee) || !objetsDeposes.containsKey(a.getId())) continue;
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
        t.setStatut(StatutAnnonce.CLOTUREE);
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
