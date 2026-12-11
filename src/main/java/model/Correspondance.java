package model;

import java.io.Serializable;
import java.util.Date;

public class Correspondance implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private AnnoncePerdue annoncePerdue;
    private AnnonceTrouvee annonceTrouvee;
    private double scoreSimilarite;
    private Date dateDetection;
    private String statut;   // "EN_ATTENTE" ou "CONSULTEE"

    public Correspondance(int id, AnnoncePerdue annoncePerdue, AnnonceTrouvee annonceTrouvee,
                          double scoreSimilarite, Date dateDetection, String statut) {
        this.id = id;
        this.annoncePerdue = annoncePerdue;
        this.annonceTrouvee = annonceTrouvee;
        this.scoreSimilarite = scoreSimilarite;
        this.dateDetection = dateDetection;
        this.statut = statut;
    }

    public int getId() { return id; }
    public AnnoncePerdue getAnnoncePerdue() { return annoncePerdue; }
    public AnnonceTrouvee getAnnonceTrouvee() { return annonceTrouvee; }
    public double getScoreSimilarite() { return scoreSimilarite; }
    public Date getDateDetection() { return dateDetection; }
    public String getStatut() { return statut; }

    public void setId(int id) { this.id = id; }
    public void setStatut(String statut) { this.statut = statut; }

    // La description détaillée de l'objet trouvé reste masquée (règle 3.1)
    public String consulterDetails() {
        this.statut = "CONSULTEE";
        return "Correspondance #" + id + " (" + String.format("%.0f", scoreSimilarite) + " %)"
                + "\nVotre annonce : " + annoncePerdue.getTitre()
                + "\nObjet trouvé : " + annonceTrouvee.getTitre()
                + "\nLieu : " + annonceTrouvee.getLieuTrouvaille()
                + "\nDate : " + annonceTrouvee.getDateTrouvaille()
                + "\n(La description détaillée reste masquée jusqu'à la réclamation.)"
                + "\nCeci est une suggestion, pas une preuve de propriété.";
    }

    // Score >= 60, même catégorie, objet trouvé pas avant la perte
    public boolean verifierCorrespondance() {
        boolean memeCategorie = annoncePerdue.getCategorie() != null
                && annonceTrouvee.getCategorie() != null
                && annoncePerdue.getCategorie().getId() == annonceTrouvee.getCategorie().getId();

        boolean dateCoherente = annoncePerdue.getDatePerte() == null
                || annonceTrouvee.getDateTrouvaille() == null
                || !annonceTrouvee.getDateTrouvaille().before(annoncePerdue.getDatePerte());

        return scoreSimilarite >= SmartMatch.SEUIL && memeCategorie && dateCoherente;
    }

    @Override
    public String toString() {
        return "Correspondance #" + id + " [" + statut + "] "
                + String.format("%.0f", scoreSimilarite) + " % : "
                + annoncePerdue.getTitre() + " <-> " + annonceTrouvee.getTitre();
    }
}