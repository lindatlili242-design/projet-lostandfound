
package service;

import database.DataBaseConnexion;
import model.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class SmartMatchService {

    private final SmartMatch smartMatch;
    private final AnnonceService annonceService;
    private final CorrespondanceService correspondanceService;
    private final NotificationService notificationService =
            new NotificationService();

    public SmartMatchService() {
        this.smartMatch = new SmartMatch();
        this.annonceService = new AnnonceService();
        this.correspondanceService = new CorrespondanceService();
    }

    // Comparer une annonce perdue avec une annonce trouvée
    public Correspondance comparerAnnonces(
            AnnoncePerdue perdue,
            AnnonceTrouvee trouvee) {

        return smartMatch.comparerAnnonces(perdue, trouvee);
    }

    // Calculer le score de similarité
    public double calculerScoreSimilarite(
            AnnoncePerdue perdue,
            AnnonceTrouvee trouvee) {

        return smartMatch.calculerScoreSimilarite(perdue, trouvee);
    }

    // Détecter les correspondances d'une nouvelle annonce
    public List<Correspondance> detecterCorrespondances(
            Annonce nouvelleAnnonce) throws SQLException {

        List<Correspondance> resultats = new ArrayList<>();

        if (!(nouvelleAnnonce instanceof AnnoncePerdue)
                && !(nouvelleAnnonce instanceof AnnonceTrouvee)) {
            return resultats;
        }

        List<Annonce> annonces =
                annonceService.afficherToutesLesAnnonces();

        for (Annonce autre : annonces) {

            // Ignorer la même annonce
            if (autre.getId() == nouvelleAnnonce.getId()) {
                continue;
            }

            // Ignorer les annonces clôturées
            if (autre.getStatut() != StatutAnnonce.DISPONIBLE) {
                continue;
            }

            Correspondance correspondance = null;

            if (nouvelleAnnonce instanceof AnnoncePerdue
                    && autre instanceof AnnonceTrouvee) {

                correspondance = comparerAnnonces(
                        (AnnoncePerdue) nouvelleAnnonce,
                        (AnnonceTrouvee) autre
                );

            } else if (nouvelleAnnonce instanceof AnnonceTrouvee
                    && autre instanceof AnnoncePerdue) {

                correspondance = comparerAnnonces(
                        (AnnoncePerdue) autre,
                        (AnnonceTrouvee) nouvelleAnnonce
                );
            }

            if (correspondance != null
                    && correspondance.verifierCorrespondance()) {

                // Enregistrer uniquement une nouvelle correspondance
                boolean enregistree =
                        correspondanceService.enregistrer(correspondance);

                if (enregistree) {
                    resultats.add(correspondance);
                }
            }
        }

        return resultats;
    }

    // Vérifier si le score atteint le seuil
    public boolean estCorrespondanceValide(double score) {
        return score >= SmartMatch.SEUIL;
    }

    // Obtenir le seuil de correspondance
    public double getSeuil() {
        return SmartMatch.SEUIL;
    }
}
