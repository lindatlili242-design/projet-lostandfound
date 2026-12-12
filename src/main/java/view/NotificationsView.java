package view;

import javafx.scene.Node;
import model.Citoyen;

import java.text.DateFormat;

import static view.Ui.*;

final class NotificationsView {
    private NotificationsView() {}

    static Node create(Navigation nav) {
        var notifications = nav.notifications.mesNotifications();
        var screen = page(row(12, label("Notifications", "title"),
                label(nav.notifications.nombreNonLues() + " non lues", "badge")));

        var actions = flow(8);
        if (nav.users.getConnecte() instanceof Citoyen) {
            actions.getChildren().add(button("Smart Match", "outline", nav::correspondances));
        }
        if (notifications.stream().anyMatch(n -> !n.isEstLue())) {
            actions.getChildren().add(button("Tout marquer comme lu", "link", () -> {
                nav.notifications.marquerToutesLues();
                nav.notices();
            }));
        }
        if (!actions.getChildren().isEmpty()) screen.getChildren().add(actions);
        if (notifications.isEmpty()) screen.getChildren().add(label("Aucune notification.", "muted"));

        var matches = nav.users.getConnecte() instanceof Citoyen
                ? nav.correspondances.mesCorrespondances() : java.util.List.<model.Correspondance>of();
        for (var notification : notifications.reversed()) {
            var card = box("panel", 9,
                    row(10, label(notification.isEstLue() ? "Lue" : "Non lue",
                            notification.isEstLue() ? "badge" : "badge-warm"),
                            label(DateFormat.getDateTimeInstance().format(notification.getDateEnvoi()), "muted")),
                    label(notification.getContenu(), "card-title"));
            var links = flow(8);
            if (matches.stream().anyMatch(c -> c.getId() == notification.getIdCorrespondance())) {
                links.getChildren().add(button("Voir la correspondance", "primary", () -> {
                    nav.notifications.marquerLue(notification.getId());
                    nav.correspondance(notification.getIdCorrespondance());
                }));
            }
            if (!notification.isEstLue()) {
                links.getChildren().add(button("Marquer comme lue", "link", () -> {
                    nav.notifications.marquerLue(notification.getId());
                    nav.notices();
                }));
            }
            if (!links.getChildren().isEmpty()) card.getChildren().add(links);
            screen.getChildren().add(card);
        }
        return screen;
    }
}
