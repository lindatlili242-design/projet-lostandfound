package service;

import java.util.ArrayList;
import model.*;
import model.Annonce;
import model.Citoyen;
import model.Signalement;

// BF22, BF27 : signalement des annonces non conformes et traitement par l'administrateur
public class SignalementService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private final UtilisateurService utilisateurs;
    private final AnnonceService annonces;
    private final NotificationService notifications;
    private final ArrayList<Signalement> signalements = new ArrayList<>();
    private int prochainId = 1;

    public SignalementService(UtilisateurService utilisateurs, AnnonceService annonces,
                              NotificationService notifications) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
        this.notifications = notifications;
    }

    // Un citoyen signale une annonce
    public Signalement signaler(int annonceId, String motif) {
        Citoyen c = Acces.citoyen(utilisateurs);
        Acces.texte(motif, "Le motif");
        Annonce a = annonces.trouver(annonceId);
        if (a.getAuteurId() == c.getId()) throw new IllegalStateException("Vous ne pouvez pas signaler votre annonce.");
        for (Signalement s : signalements)
            if (s.getAnnonce() == a && s.getCreateur() == c && s.getStatut().equals("EN_ATTENTE"))
                throw new IllegalStateException("Vous avez déjà signalé cette annonce.");
        Signalement s = new Signalement(prochainId++, motif.trim(), c, a);
        signalements.add(s);
        return s;
    }
    // BF27 : l'administrateur consulte les signalements à traiter
    public ArrayList<Signalement> aTraiter() {
        Acces.admin(utilisateurs);
        ArrayList<Signalement> r = new ArrayList<>();
        for (Signalement s : signalements) if (s.getStatut().equals("EN_ATTENTE")) r.add(s);
        return r;
    }
    public ArrayList<Signalement> lister() {
        Acces.admin(utilisateurs);
        return new ArrayList<>(signalements);
    }
    // BF22 / BF27 : traiter un signalement, en supprimant l'annonce si elle n'est pas conforme
    public void traiter(int signalementId, boolean supprimerAnnonce) {
        Admin admin = Acces.admin(utilisateurs);
        Signalement s = trouver(signalementId);
        if (s.getStatut().equals("TRAITE")) throw new IllegalStateException("Signalement déjà traité.");
        Annonce a = s.getAnnonce();
        if (supprimerAnnonce && annonces.listerTout().contains(a)) {
            annonces.supprimer(a.getId());
            notifications.envoyer(a.getAuteurId(), "Votre annonce « " + a.getTitre() + " » a été supprimée (non conforme).");
        }
        s.traiter(admin);
        notifications.envoyer(s.getCreateur().getId(), "Votre signalement a été traité.");
    }
    private Signalement trouver(int id) {
        for (Signalement s : signalements) if (s.getId() == id) return s;
        throw new IllegalArgumentException("Signalement introuvable.");
    }
}
