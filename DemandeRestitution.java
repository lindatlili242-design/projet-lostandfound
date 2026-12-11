package model;

public class DemandeRestitution extends Demande {
    private final String preuve;

    public DemandeRestitution(int id, String message, Citoyen demandeur, AnnonceTrouvee annonce, String preuve) {
        super(id, message, demandeur, annonce);
        this.preuve = preuve;
    }
    public String getPreuve() { return preuve; }
    @Override public void refuser() {
        throw new UnsupportedOperationException("Utiliser refuser(motif)");
    }
}
