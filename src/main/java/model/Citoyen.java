package model;

// Héritage : Citoyen récupère tous les attributs et méthodes d'Utilisateur
public class Citoyen extends Utilisateur {
    private static final long serialVersionUID = 1L;

    // super(...) appelle le constructeur de la classe mère
    public Citoyen(int id, String nom, String prenom, String email,
                   String telephone, String motDePasseHache) {
        super(id, nom, prenom, email, telephone, motDePasseHache);
    }

    // Redéfinition de la méthode abstraite (polymorphisme)
    @Override
    public String getRole() { return "Citoyen"; }
}
