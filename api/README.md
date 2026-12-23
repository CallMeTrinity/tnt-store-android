# API de TNT Store

Elle garde, pour chaque compte, la liste des apps du catalogue installées sur chaque téléphone. L'app s'en sert pour tout réinstaller sur un nouvel appareil. Symfony 8.2, PHP 8.4, MariaDB.

## Développement

Il faut [DDEV](https://ddev.com). Toutes les commandes se lancent depuis `api/`.

```sh
ddev start
ddev composer install
ddev exec bin/console doctrine:migrations:migrate -n
ddev exec bin/console doctrine:database:create --env=test --if-not-exists
ddev exec bin/console doctrine:migrations:migrate -n --env=test
ddev composer qa      # style, PHPStan niveau max et tests
```

L'API répond sur `https://tnt-store-api.ddev.site`. Les emails arrivent dans Mailpit : `ddev mailpit`.

## Routes

| Méthode | Route | Rôle |
|---|---|---|
| `GET` | `/v1/health` | Vérifie que l'API répond |
| `POST` | `/v1/auth/code` | Envoie un code à `{email}` |
| `POST` | `/v1/auth/verify` | Échange `{email, code}` contre `{token, email}` |
| `POST` | `/v1/reports` | Signale un échec d'installation |
| `POST` | `/v1/auth/logout` | Ferme la session |
| `GET`, `DELETE` | `/v1/me` | Lit ou supprime le compte |
| `GET` | `/v1/devices` | Liste les appareils et leurs apps |
| `PUT`, `DELETE` | `/v1/devices/{uuid}` | Enregistre ou retire un appareil |

Sauf les quatre premières, toutes demandent `Authorization: Bearer <token>`.

## Signalements

`/v1/reports` est anonyme : ni compte, ni adresse IP enregistrée. Le premier signalement d'un problème (même app, même version, même erreur) envoie un email à `MAILER_FROM`, dans la limite de 10 par jour. Tout est effacé après 180 jours, au signalement suivant.

```sh
ddev exec bin/console app:reports              # en local
/opt/php8.4/bin/php bin/console app:reports    # sur le serveur, dans le dossier de l'API
```

## Choix de sécurité

- **Pas de mot de passe.** Un code à 6 chiffres part par email. Il dure 10 minutes, ne sert qu'une fois et meurt après 5 essais.
- Les codes et les jetons ne sont enregistrés que sous forme d'empreinte.
- Une session se ferme après 180 jours sans utilisation.
- L'envoi des codes est limité par adresse, par IP et au total (`config/packages/rate_limiter.yaml`).
- Supprimer un compte efface aussitôt ses appareils et ses sessions.

## Déploiement

Un push sur `main` qui touche `api/` lance les tests, puis le déploiement (`.github/workflows/api.yml`). La variable de dépôt `API_DEPLOY` doit valoir `true` ; toute autre valeur suspend le déploiement.

Secrets de l'environnement GitHub `production`, réservé à la branche `main` :

| Nom | Contenu |
|---|---|
| `SSH_PRIVATE_KEY` | Clé SSH de l'hébergement |
| `SSH_HOST`, `SSH_USER` | Accès SSH Infomaniak |
| `SSH_KNOWN_HOSTS` | Empreinte du serveur |

Le site doit pointer sur `public/`. Son `.env.local` se crée à la main, à côté de `composer.json` :

```dotenv
APP_ENV=prod
APP_SECRET=
DATABASE_URL="mysql://utilisateur:motdepasse@hote:3306/base?serverVersion=10.11.2-MariaDB&charset=utf8mb4"
MAILER_DSN="smtp://contact%40antoninpamart.fr:motdepasse@mail.infomaniak.com:587"
MAILER_FROM=contact@antoninpamart.fr
```

Le mot de passe de `MAILER_DSN` est un mot de passe d'appareil, créé dans Infomaniak pour TNT Store seulement. Les caractères spéciaux des deux mots de passe doivent être encodés (`@` devient `%40`).

Pour encoder un mot de passe sans l'afficher ni le laisser dans l'historique du terminal :

```sh
php -r 'system("stty -echo"); $p = rtrim(fgets(STDIN), "\n"); system("stty echo"); echo rawurlencode($p), "\n";'
```
