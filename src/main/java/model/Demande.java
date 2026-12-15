package model;

import java.io.Serializable;
import java.util.Date;

public abstract class Demande implements Serializable {
    private static final long serialVersionUID = 326873281061843570L;
    private final int id;
    private final Date dateDemande = new Date();
    private final String message;
    private StatutDemande statut = StatutDemande.EN_ATTENTE;
    private final Citoyen demandeur;
    private final Annonce annonce;

    protected Demande(int id, String message, Citoyen demandeur, Annonce annonce) {
        this.id = id;
        this.message = message;
        this.demandeur = demandeur;
        this.annonce = annonce;
    }

    public void accepter() {
        if (annonce.getStatut() != StatutAnnonce.DISPONIBLE)
            throw new IllegalStateException("Annonce indisponible");
        changer(StatutDemande.ACCEPTEE);
        annonce.reserver();
    }
    public void refuser() { changer(StatutDemande.REFUSEE); }
    public void annuler() {
        if (statut == StatutDemande.ACCEPTEE) {
            if (annonce.getStatut() == StatutAnnonce.CLOTUREE) throw new IllegalStateException("Annonce clôturée");
            statut = StatutDemande.ANNULEE;
            annonce.liberer();
            demandeur.recevoir("Demande sur « " + annonce.getTitre() + " » : " + statut);
        } else changer(StatutDemande.ANNULEE);
    }

    private void changer(StatutDemande nouveau) {
        if (statut != StatutDemande.EN_ATTENTE) throw new IllegalStateException("Demande déjà traitée");
        statut = nouveau;
        demandeur.recevoir("Demande sur « " + annonce.getTitre() + " » : " + nouveau);
    }

    protected final void changerDepuis(StatutDemande attendu, StatutDemande nouveau) {
        if (statut != attendu) throw new IllegalStateException("La demande doit d'abord être acceptée.");
        statut = nouveau;
    }

    public int getId() { return id; }
    public Date getDateDemande() { return dateDemande; }
    public String getMessage() { return message; }
    public StatutDemande getStatut() { return statut; }
    public Citoyen getDemandeur() { return demandeur; }
    public Annonce getAnnonce() { return annonce; }
    private String motifRefus;
    public void refuser(String motif) {
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Motif obligatoire");
        changer(StatutDemande.REFUSEE);
        motifRefus = motif;
        demandeur.recevoir("Motif du refus : " + motif);
    }
    public String getMotifRefus() { return motifRefus; }
}
