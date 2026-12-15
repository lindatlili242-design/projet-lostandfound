package service;

import java.util.ArrayList;
import java.nio.file.Path;
import java.sql.SQLException;
import database.RestitutionDAO;
import model.*;
import model.AgentDepot;
import model.Annonce;
import model.AnnonceTrouvee;
import model.Citoyen;
import model.Demande;
import model.DemandeDon;
import model.DemandeRestitution;
import model.OffreDon;
import model.OffreEchange;
import model.PropositionEchange;
import model.StatutAnnonce;
import model.StatutDemande;
import model.Utilisateur;

// BF08, 09, 13, 14, 16, 17, 18 : demandes de restitution, de don et propositions d'échange
public class DemandeService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final UtilisateurService utilisateurs;
    private final AnnonceService annonces;
    private final NotificationService notifications;
    private final ArrayList<Demande> demandes = new ArrayList<>();
    private transient RestitutionDAO restitutions;
    private int prochainId = 1;

    public DemandeService(UtilisateurService utilisateurs, AnnonceService annonces,
                          NotificationService notifications) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
        this.notifications = notifications;
    }

    public void ouvrirPersistanceSQLite(Path fichier) throws SQLException {
        ouvrirRestitutions(new RestitutionDAO(fichier));
    }

    void ouvrirRestitutions(RestitutionDAO dao) throws SQLException {
        restitutions = dao;
        restitutions.initialiser();
    }

    // ===== Créer une demande =====

    // BF08 : "cet objet trouvé est à moi" (la preuve est obligatoire)
    public DemandeRestitution reclamer(int annonceId, String message, String preuve) {
        Citoyen c = Acces.citoyen(utilisateurs);
        Acces.texte(preuve, "La preuve de propriété");
        AnnonceTrouvee a = cible(annonceId, AnnonceTrouvee.class, "Cette annonce n'est pas un objet trouvé.", c);
        return enregistrer(new DemandeRestitution(prochainId, texte(message), c, a, preuve.trim()), a);
    }
    // BF13
    public DemandeDon demanderDon(int annonceId, String message) {
        Citoyen c = Acces.citoyen(utilisateurs);
        OffreDon a = cible(annonceId, OffreDon.class, "Cette annonce n'est pas un don.", c);
        return enregistrer(new DemandeDon(prochainId, texte(message), c, a), a);
    }
    // BF16
    public PropositionEchange proposerEchange(int annonceId, String message) {
        Citoyen c = Acces.citoyen(utilisateurs);
        OffreEchange a = cible(annonceId, OffreEchange.class, "Cette annonce n'est pas une offre d'échange.", c);
        return enregistrer(new PropositionEchange(prochainId, texte(message), c, a), a);
    }

    // ===== Consulter =====

    // BF09, 14, 17 : demandes reçues (l'agent de dépôt voit toutes les réclamations)
    public ArrayList<Demande> recues() {
        Utilisateur u = Acces.connecte(utilisateurs);
        ArrayList<Demande> r = new ArrayList<>();
        for (Demande d : demandes) {
            if (u instanceof AgentDepot ? d instanceof DemandeRestitution
                    : d.getAnnonce().getAuteurId() == u.getId()) r.add(d);
        }
        return r;
    }
    // BF18 : demandes envoyées par le citoyen connecté
    public ArrayList<Demande> mesDemandes() {
        int id = Acces.citoyen(utilisateurs).getId();
        ArrayList<Demande> r = new ArrayList<>();
        for (Demande d : demandes) if (d.getDemandeur().getId() == id) r.add(d);
        return r;
    }

    // ===== Traiter =====

    // Le propriétaire de l'annonce (ou l'agent de dépôt pour une réclamation) accepte
    public void accepter(int demandeId) {
        Demande d = trouver(demandeId);
        verifierDroit(d);
        d.accepter();
    }
    // Pour une réclamation, le motif du refus est obligatoire
    public void refuser(int demandeId, String motif) {
        Demande d = trouver(demandeId);
        verifierDroit(d);
        if (d instanceof DemandeRestitution || (motif != null && !motif.isBlank())) d.refuser(motif);
        else d.refuser();
    }
    // Seul le demandeur peut annuler sa demande
    public void annuler(int demandeId) {
        Demande d = trouver(demandeId);
        if (Acces.citoyen(utilisateurs).getId() != d.getDemandeur().getId())
            throw new IllegalStateException("Ce n'est pas votre demande.");
        d.annuler();
    }
    // Remise effectuée : l'annonce est clôturée (restitution, don ou échange)
    public void confirmerRestitution(int demandeId) {
        Demande d = trouver(demandeId);
        verifierDroit(d);
        if (d.getStatut() != StatutDemande.ACCEPTEE)
            throw new IllegalStateException("La demande doit d'abord être acceptée.");
        if (d.getAnnonce().getStatut() != StatutAnnonce.RESERVEE
                || !annonces.liste().contains(d.getAnnonce()))
            throw new IllegalStateException("La remise ne peut plus être confirmée.");

        if (d instanceof DemandeRestitution restitution) {
            var agent = Acces.agent(utilisateurs);
            if (restitutions == null)
                throw new IllegalStateException("La persistance SQLite des restitutions n'est pas initialisée.");
            try {
                restitutions.enregistrerRestitution(d.getId(), d.getDateDemande().getTime(),
                        d.getAnnonce().getId(), d.getDemandeur().getId());
            } catch (SQLException erreur) {
                throw new IllegalStateException("Impossible d'enregistrer la restitution dans SQLite.", erreur);
            }
            restitution.restituer();
            annonces.cloturerRestitution(d.getAnnonce());
            notifications.envoyer(d.getDemandeur().getId(),
                    "Votre réclamation pour « " + d.getAnnonce().getTitre() + " » a été restituée.");
            notifications.envoyer(agent.getId(),
                    "Restitution confirmée pour « " + d.getAnnonce().getTitre() + " ».");
        } else {
            annonces.cloturerAnnonce(d.getAnnonce());
            notifications.envoyer(d.getDemandeur().getId(),
                    "Remise confirmée pour « " + d.getAnnonce().getTitre() + " ».");
        }
    }

    public Demande trouver(int id) {
        for (Demande d : demandes) if (d.getId() == id) return d;
        throw new IllegalArgumentException("Demande introuvable.");
    }
    boolean aDemandeEnAttente(int annonceId) {
        for (Demande d : demandes)
            if (d.getAnnonce().getId() == annonceId && d.getStatut() == StatutDemande.EN_ATTENTE) return true;
        return false;
    }

    // ===== Méthodes privées =====

    private <T extends Annonce> T cible(int annonceId, Class<T> type, String erreurType, Citoyen demandeur) {
        Annonce a = annonces.trouver(annonceId);
        if (!type.isInstance(a)) throw new IllegalArgumentException(erreurType);
        verifierEligibilite(a, demandeur);
        return type.cast(a);
    }

    public boolean peutDemander(Annonce annonce) {
        if (!(annonce instanceof AnnonceTrouvee || annonce instanceof OffreDon || annonce instanceof OffreEchange))
            return false;
        if (utilisateurs.getConnecte() == null) return annonce.getStatut() == StatutAnnonce.DISPONIBLE;
        if (!(utilisateurs.getConnecte() instanceof Citoyen citoyen)) return false;
        try {
            verifierEligibilite(annonce, citoyen);
            return true;
        } catch (IllegalStateException erreur) {
            return false;
        }
    }

    private void verifierEligibilite(Annonce a, Citoyen demandeur) {
        if (a.getStatut() != StatutAnnonce.DISPONIBLE)
            throw new IllegalStateException("Cette annonce n'est plus disponible.");
        if (a.getAuteurId() == demandeur.getId())
            throw new IllegalStateException("Vous ne pouvez pas faire une demande sur votre propre annonce.");
        for (Demande d : demandes)
            if (d.getAnnonce() == a && d.getDemandeur() == demandeur && d.getStatut() == StatutDemande.EN_ATTENTE)
                throw new IllegalStateException("Vous avez déjà une demande en attente sur cette annonce.");
    }
    private <T extends Demande> T enregistrer(T d, Annonce a) {
        prochainId++;
        demandes.add(d);
        notifications.envoyer(a.getAuteurId(), "Nouvelle demande sur votre annonce « " + a.getTitre() + " ».");
        return d;
    }
    private void verifierDroit(Demande d) {
        Utilisateur u = Acces.connecte(utilisateurs);
        boolean proprietaire = u.getId() == d.getAnnonce().getAuteurId();
        boolean agent = u instanceof AgentDepot && d instanceof DemandeRestitution;
        if (!proprietaire && !agent) throw new IllegalStateException("Action non autorisée.");
    }
    private String texte(String message) { return message == null ? "" : message.trim(); }
}
