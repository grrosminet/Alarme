# Alarme

Alarme est une application Android de réveil avec des alarmes récurrentes,
des restrictions liées aux calendriers et des périodes de vacances. Elle propose
notamment une sonnerie progressive, des vibrations et une simulation d’aube.

L’application peut afficher l’alarme et la simulation d’aube sur l’écran
externe du Galaxy Z Flip5 (SM-F731) fermé. Lorsque la fenêtre `Presentation`
est refusée, elle ouvre une activité dédiée sur l’écran externe, après
vérification de l’autorisation système. Ce fonctionnement a été validé par
l’utilisateur sous Android 17 / One UI 9 avec la v39.

À l’ouverture de l’application sous Android 14 ou supérieur, Alarme vérifie
l’autorisation des alertes plein écran. Si elle manque, un dialogue permet
d’ouvrir directement le réglage Android pour l’activer. Le contrôle est répété
au retour des paramètres et lors des ouvertures suivantes. L’enregistrement
et le partage des traces de diagnostic des versions de test ont été retirés
en v40 ; les anciens fichiers générés sur le téléphone sont supprimés.

## Captures d’écran

| Liste des alarmes | Conditions liées aux calendriers |
| --- | --- |
| <img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/1.jpg" alt="Liste des alarmes avec horaires, jours de répétition et conditions de déclenchement" width="260"> | <img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/2.jpg" alt="Configuration d’une alarme selon les vacances scolaires, jours fériés et congés" width="260"> |

| Sonnerie et simulation d’aube | Période de vacances |
| --- | --- |
| <img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/3.jpg" alt="Réglages de la simulation d’aube, des vibrations et du volume progressif" width="260"> | <img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/4.jpg" alt="Sélection de la date et de l’heure de fin d’une période de vacances" width="260"> |

## Disponible sur IzzyOnDroid

<a href="https://apt.izzysoft.de/packages/tf.charles.droid.alarme"><img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroidButtonGreyBorder_nofont.png" alt="Disponible sur IzzyOnDroid" width="220"></a>

Installer Alarme et recevoir ses mises à jour depuis le dépôt IzzyOnDroid
avec un client compatible F-Droid.

<!-- izzypublish:obtainium -->
## Installation et mises à jour

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22tf.charles.droid.alarme%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fgrrosminet%2FAlarme%22%2C%22author%22%3A%22grrosminet%22%2C%22name%22%3A%22Alarme%22%7D"><img src=".github/badge_obtainium.png" alt="Get it on Obtainium" width="220"></a>

- [Dernière version et APK signé](https://github.com/grrosminet/Alarme/releases/latest)
- [Obtainium](https://github.com/ImranR98/Obtainium)
- [Ajouter dans Obtainium](obtainium://add/https://github.com/grrosminet/Alarme)

1. Installer Obtainium sur Android, puis autoriser l'installation d'applications lorsque demandé.
2. Dans Obtainium, ajouter l'URL `https://github.com/grrosminet/Alarme` (ou ouvrir le lien d'ajout ci-dessus depuis Android).
3. Installer l'APK proposé. Conserver les préversions désactivées.

Obtainium vérifie les GitHub Releases et signale les nouvelles versions ; l'installation
automatique dépend des réglages et des permissions Android. Les mises à jour utilisent
le même identifiant Android et la même clé de signature. Le même APK est destiné
à Obtainium et à IzzyOnDroid ; la disponibilité dans le catalogue IzzyOnDroid dépend
de son inclusion par les mainteneurs.
<!-- /izzypublish:obtainium -->
