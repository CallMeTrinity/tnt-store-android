# TNT Store pour Android

La version Android de [TNT Store](https://store.antoninpamart.fr) : elle installe les applications du catalogue, compare les versions installées aux dernières publiées et propose les mises à jour.

## Fonctionnement

- Le catalogue vient du site : `https://store.antoninpamart.fr/apps.json`. Chaque entrée doit avoir un `packageName`.
- Les versions, les notes et les APK viennent des releases GitHub de chaque dépôt.
- Une mise à jour est proposée quand le tag de la release (`v1.2.0`) dépasse le `versionName` installé. **Le tag et le `versionName` de l'APK doivent donc être identiques**, au `v` près.
- Chaque APK est comparé à l'empreinte SHA-256 fournie par GitHub, puis Android vérifie sa signature.
- Une première installation demande toujours une confirmation. Ensuite, Android peut mettre à jour sans rien demander.

## Où est quoi

| Dossier | Rôle |
|---|---|
| `data/` | Catalogue, releases, versions installées. `StoreRepository` croise le tout. |
| `install/` | Téléchargement, vérification et installation avec `PackageInstaller`. |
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

## Publier une version

1. Ajouter une section `## [X.Y.Z]` dans `CHANGELOG.md`.
2. Pousser un tag `vX.Y.Z`.

Le workflow `release.yml` construit l'APK, le signe, vérifie sa version et sa signature, puis crée la release. Il utilise les secrets `ANDROID_KEYSTORE_BASE64` et `ANDROID_KEYSTORE_PASSWORD` ; l'alias de la clé est `tntstore`.
