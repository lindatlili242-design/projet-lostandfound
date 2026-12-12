package view;

import javafx.scene.Node;

import static view.Ui.*;

final class CorrespondancesView {
    private CorrespondancesView() {}

    static Node create(Navigation nav) {
        var page = page(row(12, label("Smart Match", "title"),
                button("Retour aux notifications", "link", nav::notices)));
        var matches = nav.correspondances.mesCorrespondances();
        if (matches.isEmpty()) page.getChildren().add(label("Aucune correspondance pour tes annonces.", "muted"));
        for (var match : matches.reversed()) {
            page.getChildren().add(box("panel", 10,
                    label(Math.round(match.getScoreSimilarite()) + " % de similarité", "badge"),
                    label("Objet perdu : " + match.getAnnoncePerdue().getTitre(), "card-title"),
                    label("Objet trouvé : " + match.getAnnonceTrouvee().getTitre(), "card-title"),
                    button("Voir les détails", "primary", () -> nav.correspondance(match.getId()))));
        }
        return page;
    }

    static Node details(Navigation nav, int id) {
        return page(row(12, label("Détails de la correspondance", "title"),
                button("Retour à Smart Match", "link", nav::correspondances)),
                box("panel", 12, label(nav.correspondances.consulterDetails(id), "muted")));
    }
}
