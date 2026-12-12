package service;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import model.Annonce;
import model.TableauDeBord;

// BF23, BF28 : tableau de bord de l'administrateur
public class StatistiqueService {
    private final UtilisateurService utilisateurs;
    private final TableauDeBord tableau;
    private final AnnonceService annonces;

    public StatistiqueService(UtilisateurService utilisateurs, AnnonceService annonces) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
        this.tableau = new TableauDeBord(utilisateurs.comptesPourStatistiques(), annonces.liste());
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

    public Map<YearMonth, Integer> annoncesParMois() {
        Map<YearMonth, Integer> resultat = new TreeMap<>();
        for (Annonce a : annonces.listerTout()) {
            if (a.getDatePublication() == null) continue;
            YearMonth mois = YearMonth.from(Instant.ofEpochMilli(a.getDatePublication().getTime())
                    .atZone(ZoneId.systemDefault()));
            resultat.put(mois, resultat.getOrDefault(mois, 0) + 1);
        }
        return resultat;
    }

    public Map<String, Integer> annoncesParType() {
        Map<String, Integer> resultat = new LinkedHashMap<>();
        for (Annonce a : annonces.listerTout()) {
            String type = a.getType();
            resultat.put(type, resultat.getOrDefault(type, 0) + 1);
        }
        return resultat;
    }
}
