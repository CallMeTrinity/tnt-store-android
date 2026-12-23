# TNT Store pour Android

La version Android de [TNT Store](https://store.antoninpamart.fr) : elle installe les applications du catalogue, compare les versions installées aux dernières publiées et propose les mises à jour. Un compte facultatif retient les applications installées, pour tout retrouver sur un nouveau téléphone.

Le dépôt contient l'app Android, à la racine, et l'[API des comptes](api/README.md), dans `api/`.

## Fonctionnement

- Le catalogue vient du site : `https://store.antoninpamart.fr/apps.json`. Chaque entrée doit avoir un `packageName`.
- Les apps sont rangées par propriétaire GitHub (`owner`), compte personnel ou organisation. Le filtre en haut de la liste apparaît dès qu'il y en a plusieurs.
- Les versions, les notes et les APK viennent des releases GitHub de chaque dépôt.
- Une mise à jour est proposée quand le tag de la release (`v1.2.0`) dépasse le `versionName` installé. **Le tag et le `versionName` de l'APK doivent donc être identiques**, au `v` près.
- Chaque APK est comparé à l'empreinte SHA-256 fournie par GitHub, puis Android vérifie sa signature.
- Une première installation demande toujours une confirmation. Ensuite, Android peut mettre à jour sans rien demander.

### Versions bêta

- Une release GitHub marquée « pre-release » est une bêta. Elle n'est proposée qu'à ceux qui ont activé les versions bêta de cette app, sauf si l'app n'a encore aucune version stable.
- La plus haute version l'emporte : la stable `1.3.0` remplace `1.3.0-beta.4`.
- Désactiver les bêtas ne réinstalle pas l'ancienne version, car Android refuse de revenir en arrière.

### Signalements

Quand une installation échoue, le bouton « Signaler » envoie à l'API l'app, sa version, l'erreur, le modèle du téléphone, la version d'Android et celle de TNT Store. Rien ne part sans ce geste, et rien ne le relie à un compte. Les pannes de réseau et le manque de place ne se signalent pas.

### Compte et restauration

- Sans compte, aucune liste d'apps ne part du téléphone.
- Avec un compte, l'app envoie le nom du téléphone et les apps **du catalogue** qui y sont installées, à chaque changement. Jamais les autres apps.
- La restauration installe la dernière version de chaque app, pas celle d'avant. Leurs données ne sont pas restaurées.
- L'identifiant du téléphone est calculé à partir de `ANDROID_ID` et n'est pas enregistré. Copié sur un nouveau téléphone, il lui ferait écraser la liste de l'ancien.
- La session est dans `noBackupFilesDir`, hors des sauvegardes Android.

## Où est quoi

| Dossier | Rôle |
|---|---|
| `data/` | Catalogue, releases, versions installées. `StoreRepository` croise le tout. |
| `install/` | Téléchargement, vérification et installation avec `PackageInstaller`. |
| `account/` | Session, appels à l'API et envoi des apps installées. |
| `update/` | Recherche périodique des mises à jour et notification. |
| `ui/` | Écrans Compose et `StoreViewModel`. |

Les polices de `res/font` viennent de Google Fonts, sous licence OFL (voir `licenses/`).

## Développement

```sh
./gradlew installDebug        # installe « .debug », à côté de la version publiée
./gradlew testDebugUnitTest   # tests unitaires
./gradlew lintDebug           # analyse statique
```

Pour utiliser un autre catalogue ou un faux serveur GitHub qui tourne sur le Mac :

```sh
adb reverse tcp:8000 tcp:8000
./gradlew installDebug -PtntCatalogUrl=http://127.0.0.1:8000/apps.json -PtntGithubApi=http://127.0.0.1:8000
```

`adb reverse` fait passer les requêtes par le câble. Sans lui, Android 17 bloque l'accès au réseau local.

Pour utiliser l'API locale, avec le port donné par `ddev describe` (ligne `web`, `web:80`) :

```sh
adb reverse tcp:8081 tcp:<port>
./gradlew installDebug -PtntApiUrl=http://127.0.0.1:8081
```

## Publier une version

1. Ajouter une section `## [X.Y.Z]` dans `CHANGELOG.md`.
2. Pousser un tag `vX.Y.Z`.

Pour une bêta, utiliser `X.Y.Z-beta.N` aux deux endroits : la release est alors marquée « pre-release ».

Le workflow `release.yml` construit l'APK, le signe, vérifie sa version et sa signature, puis crée la release. Il utilise les secrets `ANDROID_KEYSTORE_BASE64` et `ANDROID_KEYSTORE_PASSWORD` ; l'alias de la clé est `tntstore`.
