package model;

// Administrateur : ses droits sont vérifiés dans UtilisateurService
public class Admin extends Utilisateur {
    private static final long serialVersionUID = 1L;

    // super(...) appelle le constructeur de la classe mère
    public Admin(int id, String nom, String prenom, String email,
                          String telephone, String motDePasseHache) {
        super(id, nom, prenom, email, telephone, motDePasseHache);
    }

    // Rôle propre à cette classe
    @Override
    public String getRole() { return "Administrateur"; }
}
