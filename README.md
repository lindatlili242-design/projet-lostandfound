# projet-lostandfound
## Lancer ECOCITY

Avec un JDK 25, Maven et une session graphique, lancer depuis la racine du projet :

```sh
mvn compile javafx:run
```

Maven sélectionne les bibliothèques natives JavaFX du système. Sous Windows,
`run-frontend.ps1` utilise la même commande et peut trouver le Maven intégré à IntelliJ.

Le fichier local `ecocity-data.ser` est chargé au démarrage et sauvegardé à la
fermeture normale de l’application.
