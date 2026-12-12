package service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Hachage simple des mots de passe avec SHA-256. */
public final class MotDePasse {

    // Constructeur privé : on n'a pas besoin de créer d'objet MotDePasse
    private MotDePasse() { }

    // Transforme le mot de passe en empreinte (texte hexadécimal)
    public static String hacher(String motDePasse) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] octets = md.digest(motDePasse.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : octets) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // Hache le mot de passe saisi et compare avec celui enregistré
    public static boolean verifier(String motDePasse, String stocke) {
        return hacher(motDePasse).equals(stocke);
    }
}
