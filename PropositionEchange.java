package model;

public class PropositionEchange extends Demande {
    public PropositionEchange(int id, String message, Citoyen demandeur, OffreEchange offre) {
        super(id, message, demandeur, offre);
    }
}
