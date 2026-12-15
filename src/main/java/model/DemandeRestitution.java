package model;

public class DemandeRestitution extends Demande {
    private static final long serialVersionUID = 7256010833728779255L;
    private final String preuve;

    public DemandeRestitution(int id, String message, Citoyen demandeur, AnnonceTrouvee annonce, String preuve) {
        super(id, message, demandeur, annonce);
        this.preuve = preuve;
    }
    public String getPreuve() { return preuve; }

    public void restituer() {
        if (getStatut() != StatutDemande.ACCEPTEE)
            throw new IllegalStateException("La réclamation doit d'abord être acceptée.");
        if (getAnnonce().getStatut() != StatutAnnonce.RESERVEE)
            throw new IllegalStateException("L'annonce n'est pas réservée pour cette restitution.");
        changerDepuis(StatutDemande.ACCEPTEE, StatutDemande.RESTITUEE);
    }

    @Override public void refuser() {
        throw new UnsupportedOperationException("Utiliser refuser(motif)");
    }
}
