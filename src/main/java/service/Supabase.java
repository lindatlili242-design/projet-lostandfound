package service;

import com.google.gson.Gson;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

final class Supabase {
    private static final Gson JSON = new Gson();
    private static final String PHOTOS = "/storage/v1/object/ecocity-photos/";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final URI url;
    private final String publique;
    private final String privee;

    record Profil(String nom, String prenom, String telephone) {}
    record Identite(String id, Profil user_metadata) {}
    private record ResultatAuth(String access_token, Identite user) {}

    Supabase(String adresse, String publique, String privee) {
        url = URI.create(adresse);
        if (!"https".equals(url.getScheme()) || url.getHost() == null || url.getUserInfo() != null)
            throw new IllegalArgumentException("Adresse HTTPS Supabase invalide.");
        if (publique == null || publique.isBlank() || privee == null || privee.isBlank())
            throw new IllegalArgumentException("Renseignez les clés Supabase sur le serveur.");
        this.publique = publique;
        this.privee = privee;
    }

    void inscrire(String email, String secret, Profil profil) throws IOException {
        var resultat = auth("/auth/v1/signup", Map.of("email", email, "password", secret, "data", profil));
        if (resultat.access_token() == null)
            throw new IllegalStateException("Vérifie ton e-mail pour confirmer le compte, puis connecte-toi.");
    }

    Identite connecter(String email, String secret) throws IOException {
        var resultat = auth("/auth/v1/token?grant_type=password", Map.of("email", email, "password", secret));
        if (resultat.access_token() == null || resultat.user() == null || resultat.user().id() == null)
            throw new IOException("Réponse Auth incomplète.");
        return resultat.user();
    }

    private ResultatAuth auth(String chemin, Map<String, ?> valeurs) throws IOException {
        var requete = requete(chemin, publique).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(valeurs))).build();
        var resultat = envoyer(requete);
        if (resultat.statusCode() >= 500) throw new IOException("Supabase Auth indisponible.");
        if (resultat.statusCode() == 429) throw new IllegalStateException("Trop de tentatives. Réessaie plus tard.");
        if (resultat.statusCode() >= 400)
            throw new IllegalStateException("Auth a refusé la demande. Vérifie l’adresse, la confirmation et le mot de passe.");
        return JSON.fromJson(new String(resultat.body(), java.nio.charset.StandardCharsets.UTF_8), ResultatAuth.class);
    }

    String stocker(byte[] photo) throws IOException {
        String type = photo[0] == (byte) 0x89 ? "image/png" : "image/jpeg";
        String cle = UUID.randomUUID() + (type.equals("image/png") ? ".png" : ".jpg");
        var requete = requete(PHOTOS + cle, privee).header("Content-Type", type)
                .POST(HttpRequest.BodyPublishers.ofByteArray(photo)).build();
        verifierStockage(envoyer(requete));
        return cle;
    }

    byte[] lirePhoto(String cle) throws IOException {
        var resultat = envoyer(requete("/storage/v1/object/authenticated/ecocity-photos/" + cle, privee).GET().build());
        verifierStockage(resultat);
        return resultat.body();
    }

    private HttpRequest.Builder requete(String chemin, String cle) {
        var builder = HttpRequest.newBuilder(url.resolve(chemin)).timeout(Duration.ofSeconds(30)).header("apikey", cle);
        if (cle.startsWith("eyJ")) builder.header("Authorization", "Bearer " + cle);
        return builder;
    }

    private HttpResponse<byte[]> envoyer(HttpRequest requete) throws IOException {
        try {
            return http.send(requete, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException erreur) {
            Thread.currentThread().interrupt();
            throw new IOException("Requête Supabase interrompue.", erreur);
        }
    }

    private static void verifierStockage(HttpResponse<?> resultat) throws IOException {
        if (resultat.statusCode() / 100 != 2)
            throw new IOException("Supabase Storage a refusé la requête (" + resultat.statusCode() + ").");
    }
}
