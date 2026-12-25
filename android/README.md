# Appli Android du poêle

Une seule appli : la page `https://btapin.github.io/poele-app/` en plein écran, et des widgets d'écran d'accueil.

La page est affichée par Chrome en « Trusted Web Activity » (`Navigateur.java`) : elle partage donc le stockage de Chrome
(jeton, réglages) et ses notifications Web Push avec la PWA, qui n'a plus besoin d'être installée. Chrome retire sa barre
d'adresse grâce à `https://btapin.github.io/.well-known/assetlinks.json` (dépôt `btapin/btapin.github.io`), qui contient
l'empreinte de la clé de signature : changer de clé impose de changer ce fichier. Les notifications s'affichent au nom de
l'appli par `NotificationsService`. `aidl/` décrit le protocole de Chrome (extrait d'androidx.browser).

- **État du poêle** : 🔥 en marche / ❄️ éteint / ⚠️ alarme, température du salon, consigne. L'heure du relevé
  s'affiche quand il date de plus de 10 minutes ou que le relais ne répond pas.
- **Réservoir du poêle** : jauge du réservoir du salon (même calcul que la jauge de l'appli), temps de chauffe restant.
- **Marche / arrêt du poêle** : l'état du poêle. Sans jeton, un appui ouvre l'appli ; avec le jeton GitHub reçu de
  la page, un appui propose d'allumer ou d'éteindre, avec confirmation (POST /commande du relais).

Les widgets lisent `GET /widget?cle=…&format=json` sur le relais (lecture seule, même clé que KWGT), à la pose,
toutes les 15 minutes environ, à l'ouverture de l'appli et après une commande.

- Installer : télécharger `https://btapin.github.io/poele-app/poele.apk` sur le téléphone et accepter l'installation
  d'une appli hors Play Store. Relier les widgets : Réglages de l'appli › « Activer les widgets Android ».
- Widgets : appui long sur l'écran d'accueil › Widgets › Poêle.
- Compiler : `android/build.sh` (outils et clé de signature : voir l'en-tête du script). Monter le numéro dans
  `version.txt` à chaque nouvelle version.
