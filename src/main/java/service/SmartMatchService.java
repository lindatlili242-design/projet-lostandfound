package service;

import model.*;

// Service d'accès au calcul de similarité (la détection automatique est faite
// par CorrespondanceService.detecter(), appelée à la publication d'une annonce)
public class SmartMatchService {

    private final SmartMatch smartMatch = new SmartMatch();

    // Comparer une annonce perdue avec une annonce trouvée
    public Correspondance comparerAnnonces(AnnoncePerdue perdue, AnnonceTrouvee trouvee) {
        return smartMatch.comparerAnnonces(perdue, trouvee);
    }

    // Calculer le score de similarité
    public double calculerScoreSimilarite(AnnoncePerdue perdue, AnnonceTrouvee trouvee) {
        return smartMatch.calculerScoreSimilarite(perdue, trouvee);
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
