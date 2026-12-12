package service;

import java.util.ArrayList;
import java.util.List;
import model.*;
import model.Annonce;
import model.Correspondance;
import model.SmartMatch;

// BF24, BF25, BF26 : détection et consultation des correspondances perdu / trouvé
public class CorrespondanceService {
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
            if (existe(c)) continue;
            c.setId(prochainId++);
            correspondances.add(c);
            notifications.enregistrer(smartMatch.notifierCorrespondance(c));   // BF26
        }
    }
    // BF25 : les correspondances concernant les objets perdus du citoyen connecté
    public ArrayList<Correspondance> mesCorrespondances() {
        int id = Acces.citoyen(utilisateurs).getId();
        ArrayList<Correspondance> r = new ArrayList<>();
        for (Correspondance c : correspondances)
            if (c.getAnnoncePerdue().getAuteurId() == id) r.add(c);
        return r;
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
