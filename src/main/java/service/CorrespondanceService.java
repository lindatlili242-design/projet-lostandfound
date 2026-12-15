package service;

import java.util.ArrayList;
import java.util.List;
import model.*;
import model.Annonce;
import model.Correspondance;
import model.SmartMatch;

// BF24, BF25, BF26 : détection et consultation des correspondances perdu / trouvé
public class CorrespondanceService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final UtilisateurService utilisateurs;
    private final NotificationService notifications;
    private final SmartMatch smartMatch = new SmartMatch();
    private final ArrayList<Correspondance> correspondances = new ArrayList<>();
    private int prochainId = 1;

    public CorrespondanceService(UtilisateurService utilisateurs, NotificationService notifications) {
        this.utilisateurs = utilisateurs;
        this.notifications = notifications;
    }

    // BF24 : appelée par AnnonceService à chaque publication perdu / trouvé
    void detecter(Annonce nouvelle, List<Annonce> toutes) {
        for (Correspondance c : smartMatch.identifierCorrespondances(nouvelle, toutes)) {
            int auteurPerte = c.getAnnoncePerdue().getAuteurId();
            int auteurTrouvaille = c.getAnnonceTrouvee().getAuteurId();
            if (auteurPerte == auteurTrouvaille || existe(c)) continue;
            c.setId(prochainId++);
            correspondances.add(c);
            var notification = smartMatch.notifierCorrespondance(c);
            notification.setIdCorrespondance(c.getId());
            notifications.enregistrer(notification);
            var notificationTrouvaille = notifications.envoyer(auteurTrouvaille,
                    "Une annonce de perte pourrait correspondre à « " + c.getAnnonceTrouvee().getTitre() + " ».");
            notificationTrouvaille.setIdCorrespondance(c.getId());
        }
    }
    // BF25 : les correspondances entre les annonces du citoyen et celles des autres membres
    public ArrayList<Correspondance> mesCorrespondances() {
        int id = Acces.citoyen(utilisateurs).getId();
        ArrayList<Correspondance> r = new ArrayList<>();
        for (Correspondance c : correspondances)
            if (c.getAnnoncePerdue().getStatut() != StatutAnnonce.CLOTUREE
                    && c.getAnnonceTrouvee().getStatut() != StatutAnnonce.CLOTUREE
                    && (c.getAnnoncePerdue().getAuteurId() == id || c.getAnnonceTrouvee().getAuteurId() == id)) r.add(c);
        return r;
    }
    public String consulterDetails(int id) {
        for (Correspondance c : mesCorrespondances()) {
            if (c.getId() == id) return c.consulterDetails();
        }
        throw new IllegalArgumentException("Cette correspondance est introuvable ou n’est plus disponible.");
    }

    // Quand une annonce est supprimée ou clôturée, ses correspondances disparaissent
    void retirer(Annonce a) {
        correspondances.removeIf(c -> c.getAnnoncePerdue() == a || c.getAnnonceTrouvee() == a);
    }
    private boolean existe(Correspondance n) {
        for (Correspondance c : correspondances)
            if (c.getAnnoncePerdue() == n.getAnnoncePerdue() && c.getAnnonceTrouvee() == n.getAnnonceTrouvee())
                return true;
        return false;
    }
}
