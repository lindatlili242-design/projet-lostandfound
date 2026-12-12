package service;

import model.*;
import model.TableauDeBord;

// BF23, BF28 : tableau de bord de l'administrateur
public class StatistiqueService {
    private final UtilisateurService utilisateurs;
    private final TableauDeBord tableau;

    public StatistiqueService(UtilisateurService utilisateurs, AnnonceService annonces) {
        this.utilisateurs = utilisateurs;
        this.tableau = new TableauDeBord(utilisateurs.listerComptes(), annonces.liste());
    }
    // BF23 : les chiffres sont recalculés à chaque consultation
    public TableauDeBord consulter() {
        Acces.admin(utilisateurs);
        tableau.actualiserStatistiques();
        return tableau;
    }
    // BF28
    public void actualiser() {
        Acces.admin(utilisateurs);
        tableau.actualiserStatistiques();
    }
}
