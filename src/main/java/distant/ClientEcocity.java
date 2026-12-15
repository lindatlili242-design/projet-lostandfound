package distant;

import com.google.gson.Gson;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class ClientEcocity {
    private static final Gson JSON = new Gson();
    private final URI adresse;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private volatile Protocole.Session session;

    public ClientEcocity(String adresse) {
        var uri = URI.create(adresse.strip());
        boolean boucleLocale = "localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                || (!"https".equalsIgnoreCase(uri.getScheme())
                    && !("http".equalsIgnoreCase(uri.getScheme()) && boucleLocale))) {
            throw new IllegalArgumentException("Utilise une adresse HTTPS pour le serveur distant.");
        }
        this.adresse = uri;
    }

    public Protocole.Session session() { return session; }

    public void connecter(Protocole.Connexion valeurs) throws IOException, InterruptedException {
        session = envoyer("/connexion", valeurs, Protocole.Session.class);
    }

    public void inscrire(Protocole.Inscription valeurs) throws IOException, InterruptedException {
        session = envoyer("/inscription", valeurs, Protocole.Session.class);
    }

    public void deconnecter() throws IOException, InterruptedException {
        try {
            envoyer("/deconnexion", new Protocole.Texte(""), Protocole.Texte.class);
        } finally {
            session = null;
        }
    }

    public <T> T lire(String route, Class<T> type) throws IOException, InterruptedException {
        return appeler(route, null, type);
    }

    public <T> T envoyer(String route, Object corps, Class<T> type) throws IOException, InterruptedException {
        return appeler(route, corps, type);
    }

    private <T> T appeler(String route, Object corps, Class<T> type) throws IOException, InterruptedException {
        var requete = HttpRequest.newBuilder(adresse.resolve(route)).timeout(Duration.ofSeconds(20));
        var identite = session;
        if (identite != null) requete.header("Authorization", "Bearer " + identite.jeton());
        if (corps == null) requete.GET();
        else requete.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(corps)));
        var reponse = client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() == 401) session = null;
        if (reponse.statusCode() != 200) {
            String message = "Le serveur ECOCITY a répondu avec le code " + reponse.statusCode() + ".";
            if (reponse.headers().firstValue("Content-Type").orElse("").startsWith("application/json")) {
                var erreur = JSON.fromJson(reponse.body(), Protocole.Erreur.class);
                if (erreur != null && erreur.erreur() != null) message = erreur.erreur();
            }
            throw new IllegalStateException(message);
        }
        return JSON.fromJson(reponse.body(), type);
    }
}
