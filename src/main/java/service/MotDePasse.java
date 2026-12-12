package service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class MotDePasse {
    private static final String PREFIXE = "pbkdf2-sha256:";
    private static final int ITERATIONS = 600_000;
    private static final SecureRandom ALEATOIRE = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private MotDePasse() {}

    public static String hacher(String motDePasse) {
        byte[] sel = new byte[16];
        ALEATOIRE.nextBytes(sel);
        return PREFIXE + HEX.formatHex(sel) + ":" + HEX.formatHex(deriver(motDePasse, sel));
    }

    public static boolean verifier(String motDePasse, String empreinte) {
        if (motDePasse == null || empreinte == null) return false;
        try {
            if (estAncienne(empreinte)) {
                byte[] calculee = MessageDigest.getInstance("SHA-256")
                        .digest(motDePasse.getBytes(StandardCharsets.UTF_8));
                return MessageDigest.isEqual(calculee, HEX.parseHex(empreinte));
            }
            String[] champs = empreinte.split(":");
            if (champs.length != 3) return false;
            byte[] sel = HEX.parseHex(champs[1]);
            byte[] attendue = HEX.parseHex(champs[2]);
            return sel.length == 16 && attendue.length == 32
                    && MessageDigest.isEqual(deriver(motDePasse, sel), attendue);
        } catch (IllegalArgumentException erreurFormat) {
            return false;
        } catch (GeneralSecurityException erreur) {
            throw new IllegalStateException("Vérification du mot de passe indisponible.", erreur);
        }
    }

    static boolean estAncienne(String empreinte) {
        return !empreinte.startsWith(PREFIXE);
    }

    private static byte[] deriver(String motDePasse, byte[] sel) {
        var parametres = new PBEKeySpec(motDePasse.toCharArray(), sel, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(parametres).getEncoded();
        } catch (GeneralSecurityException erreur) {
            throw new IllegalStateException("Hachage du mot de passe indisponible.", erreur);
        } finally {
            parametres.clearPassword();
        }
    }
}
