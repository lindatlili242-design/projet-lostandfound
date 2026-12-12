package model;

import java.text.Normalizer;
import java.util.*;

public class SmartMatch implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    public static final double SEUIL = 60.0;

    // Pondérations du cahier de conception (total = 100)
    private double poidsCategorie = 40;
    private double poidsLieu = 20;
    private double poidsDate = 15;
    private double poidsCouleur = 10;
    private double poidsMotsCles = 15;

    private static final Set<String> COULEURS = new HashSet<>(Arrays.asList(
            "noir", "noire", "blanc", "blanche", "rouge", "bleu", "bleue", "vert", "verte",
            "jaune", "orange", "rose", "violet", "violette", "gris", "grise", "marron",
            "beige", "dore", "argent", "black", "white", "red", "blue", "green", "yellow",
            "grey", "gray", "pink", "brown", "gold", "silver"));

    private static final Set<String> MOTS_VIDES = new HashSet<>(Arrays.asList(
            "le", "la", "les", "un", "une", "des", "de", "du", "et", "ou", "au", "aux",
            "dans", "sur", "avec", "pour", "par", "est", "ete", "mon", "ma", "mes",
            "que", "qui", "ce", "cet", "cette", "ses", "son", "sa", "pas", "plus"));

    // ===== Méthodes du diagramme de classes =====

    public Correspondance comparerAnnonces(AnnoncePerdue perdue, AnnonceTrouvee trouvee) {
        double score = calculerScoreSimilarite(perdue, trouvee);
        if (score < SEUIL) return null;
        return new Correspondance(0, perdue, trouvee, score, new Date(), "EN_ATTENTE");
    }

    public double calculerScoreSimilarite(AnnoncePerdue p, AnnonceTrouvee t) {
        if (p.getCategorie() == null || t.getCategorie() == null
                || p.getCategorie().getId() != t.getCategorie().getId()) {
            return 0;
        }
        if (p.getDatePerte() != null && t.getDateTrouvaille() != null
                && t.getDateTrouvaille().before(p.getDatePerte())) {
            return 0;
        }

        double score = poidsCategorie;
        score += poidsLieu * scoreLieu(p.getLieuPerte(), t.getLieuTrouvaille());
        score += poidsDate * scoreDate(p.getDatePerte(), t.getDateTrouvaille());
        score += poidsCouleur * scoreCouleur(texte(p), texte(t));
        score += poidsMotsCles * scoreMotsCles(texte(p), texte(t));
        return Math.min(100.0, score);
    }

    // Appelée à la publication d'une annonce (BF24)
    public List<Correspondance> identifierCorrespondances(Annonce nouvelle, List<Annonce> toutes) {
        List<Correspondance> resultat = new ArrayList<>();
        for (Annonce autre : toutes) {
            if (autre.getStatut() != StatutAnnonce.DISPONIBLE) continue;

            Correspondance c = null;
            if (nouvelle instanceof AnnoncePerdue && autre instanceof AnnonceTrouvee) {
                c = comparerAnnonces((AnnoncePerdue) nouvelle, (AnnonceTrouvee) autre);
            } else if (nouvelle instanceof AnnonceTrouvee && autre instanceof AnnoncePerdue) {
                c = comparerAnnonces((AnnoncePerdue) autre, (AnnonceTrouvee) nouvelle);
            }
            if (c != null && c.verifierCorrespondance()) {
                resultat.add(c);
            }
        }
        return resultat;
    }

    // Notification pour l'auteur de l'annonce perdue (BF26)
    public Notification notifierCorrespondance(Correspondance c) {
        String contenu = "Correspondance potentielle ("
                + String.format("%.0f", c.getScoreSimilarite())
                + " %) détectée pour votre annonce « " + c.getAnnoncePerdue().getTitre() + " ».";
        return new Notification(0, c.getAnnoncePerdue().getAuteurId(), contenu);
    }

    // ===== Critères (valeur entre 0 et 1) =====

    private double scoreLieu(String lieu1, String lieu2) {
        String a = normaliser(lieu1), b = normaliser(lieu2);
        if (a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b) || a.contains(b) || b.contains(a)) return 1.0;
        return chevauchement(mots(a), mots(b));
    }

    private double scoreDate(Date perte, Date trouvaille) {
        if (perte == null || trouvaille == null) return 0;
        long jours = (trouvaille.getTime() - perte.getTime()) / 86_400_000L;
        if (jours <= 1) return 1.0;
        if (jours <= 3) return 0.8;
        if (jours <= 7) return 0.6;
        if (jours <= 30) return 0.3;
        return 0;
    }

    private double scoreCouleur(String texte1, String texte2) {
        Set<String> c1 = couleurs(texte1);
        Set<String> c2 = couleurs(texte2);
        if (c1.isEmpty() || c2.isEmpty()) return 0;
        c1.retainAll(c2);
        return c1.isEmpty() ? 0 : 1.0;
    }

    private double scoreMotsCles(String texte1, String texte2) {
        return chevauchement(mots(normaliser(texte1)), mots(normaliser(texte2)));
    }

    // ===== Utilitaires =====

    private String texte(Annonce a) {
        return (a.getTitre() == null ? "" : a.getTitre()) + " "
                + (a.getDescription() == null ? "" : a.getDescription());
    }

    private String normaliser(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private Set<String> mots(String normalise) {
        Set<String> res = new HashSet<>();
        for (String m : normalise.split(" ")) {
            if (m.length() > 2 && !MOTS_VIDES.contains(m)) res.add(m);
        }
        return res;
    }

    private Set<String> couleurs(String texte) {
        Set<String> res = new HashSet<>();
        for (String m : normaliser(texte).split(" ")) {
            if (COULEURS.contains(m)) res.add(m);
        }
        return res;
    }

    // |A ∩ B| / min(|A|, |B|)
    private double chevauchement(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        return (double) inter.size() / Math.min(a.size(), b.size());
    }

    public double getPoidsCategorie() { return poidsCategorie; }
    public double getPoidsLieu() { return poidsLieu; }
    public double getPoidsDate() { return poidsDate; }
    public double getPoidsCouleur() { return poidsCouleur; }
    public double getPoidsMotsCles() { return poidsMotsCles; }
}