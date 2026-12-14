# Appli Android du poêle (widgets)

Petite appli dont le seul rôle est d'offrir des widgets d'écran d'accueil. L'appli elle-même reste la PWA
installée par Chrome (et ses notifications Web Push) : un appui sur l'icône ou sur un widget d'état ouvre la PWA.

- **État du poêle** : 🔥 en marche / ❄️ éteint / ⚠️ alarme, température du salon, consigne. L'heure du relevé
  s'affiche quand il date de plus de 10 minutes ou que le relais ne répond pas.
- **Réservoir du poêle** : jauge du réservoir du salon (même calcul que la jauge de l'appli), temps de chauffe restant.
- **Marche / arrêt du poêle** : l'état du poêle. Sans jeton, un appui ouvre la PWA ; avec le jeton GitHub saisi dans
  les réglages, un appui propose d'allumer ou d'éteindre, avec confirmation (POST /commande du relais).

Les widgets lisent `GET /widget?cle=…&format=json` sur le relais (lecture seule, même clé que KWGT), à la pose,
toutes les 15 minutes environ, à l'ouverture de l'appli et après une commande.

- Installer : télécharger `https://btapin.github.io/poele-app/poele.apk` sur le téléphone et accepter l'installation
  d'une appli hors Play Store. Au premier lancement, saisir l'adresse du relais et la clé du widget (on peut coller
  l'adresse KWGT complète). Réglages ensuite : appui long sur l'icône › « Réglages des widgets ».
- Widgets : appui long sur l'écran d'accueil › Widgets › Poêle.
- Compiler : `android/build.sh` (outils et clé de signature : voir l'en-tête du script). Monter le numéro dans
  `version.txt` à chaque nouvelle version.
