# Mini Trading — démo Quarkus Data Hibernate

Ce projet montre comment utiliser l’extension expérimentale
[`quarkus-data-hibernate`](https://quarkus.io/guides/quarkus-data-hibernate)
avec Quarkus 4.0.1 et PostgreSQL, sans Panache ni repository écrit à la main.
Les entités étendent `ManagedEntity` pour hériter d’un identifiant `Long` et de
méthodes telles que `persist()`. Le processeur d’annotations génère à la
compilation les métamodèles `Account_`, `Stock_` et `PricePoint_`, utilisés pour
interroger les tables, par exemple avec `Stock_.managed().list("symbol", symbol)`.

La démo prend la forme d’un jeu de bourse monopartie : le joueur dispose
initialement de 10 000 en liquidités et peut acheter ou vendre dix actions
fictives. Une fois la partie lancée, les cours évoluent toutes les cinq secondes
et l’interface se met à jour en temps réel.

## Lancer en mode dev

**Prérequis :** un JDK 25, Docker démarré et accessible, et le port `11000` libre.
Le projet fournit le wrapper Maven : pas besoin d’installer Maven séparément.
Au premier lancement, le téléchargement des dépendances Maven et de l’image
`postgres:18` peut nécessiter un accès réseau.

Depuis la racine du projet :

```bash
./mvnw quarkus:dev
```

Ouvrir [Mini Trading](http://localhost:11000/) pour jouer ou la
[Dev UI](http://localhost:11000/q/dev/) pour inspecter l’application.
Quarkus Dev Services démarre PostgreSQL 18 dans Docker et Hibernate crée ou met
à jour le schéma. Aucune URL JDBC ni aucun identifiant n’est nécessaire. Si une
connexion externe a déjà été configurée, retirer les variables
`QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME` et
`QUARKUS_DATASOURCE_PASSWORD` de l’environnement de lancement.

## Architecture

L’application est un module Maven unique. La page XHTML appelle l’API Quarkus
REST pour les actions du joueur et s’abonne à un flux
**Server-Sent Events (SSE)** pour recevoir l’état initial puis ses mises à jour.
Le service `Game` exécute les opérations métier dans des transactions Hibernate
et persiste l’état du jeu dans PostgreSQL via JDBC.

### Classes et interface

| Composant | Rôle |
| --- | --- |
| [`GameResource`](src/main/java/ch/lupogryph/GameResource.java) | Redirige `/` vers l’interface et expose l’API REST et le flux SSE. |
| [`Game`](src/main/java/ch/lupogryph/Game.java) | Initialise la partie si aucun compte n’existe, gère les achats et ventes, simule les cours avec le scheduler Quarkus et publie l’état du jeu. |
| `Game.State` et `Game.StockView` | Records sérialisés en JSON pour l’interface ; la valeur du portefeuille est calculée à partir des liquidités et des actions détenues. |
| [`Account`](src/main/java/ch/lupogryph/Account.java), [`Stock`](src/main/java/ch/lupogryph/Stock.java), [`PricePoint`](src/main/java/ch/lupogryph/PricePoint.java) | Entités JPA persistées avec Quarkus Data Hibernate. |
| [`index.xhtml`](src/main/resources/META-INF/resources/index.xhtml) | Interface servie par Quarkus, en XHTML, CSS et JavaScript, sans compilation front-end. |

### Entités et tables PostgreSQL

| Entité | Table | Données persistées |
| --- | --- | --- |
| `Account` | `account` | `id` (PK), `cash` (liquidités), `started` et `lost` (état de la partie). Le jeu utilise un seul compte. |
| `Stock` | `stock` | `id` (PK), `symbol`, `name`, `kind` (profil d’évolution, stocké comme texte), `price`, `prev` (cours précédent), `owned` (quantité détenue), `age` et `peak` (paramètres de simulation). |
| `PricePoint` | `pricepoint` | `id` (PK), `stock_id` (FK vers `stock.id`), `gen` (numéro du tick) et `price` (cours enregistré). Le jeu conserve jusqu’à 20 points par action. |

```mermaid
erDiagram
    account {
        bigint id PK
    }
    stock {
        bigint id PK
    }
    pricepoint {
        bigint id PK
        bigint stock_id FK
    }
    stock |o..o{ pricepoint : "historique des cours"
```

`PricePoint.stock` est une relation JPA `@ManyToOne` : la clé étrangère est
nullable dans le schéma, mais chaque point créé par le jeu référence une action.
Une action peut avoir plusieurs points.
`Account` n’a pas de clé étrangère vers `Stock` : la démo gère une seule partie
et stocke la quantité détenue directement dans `stock.owned`.

### API HTTP

| Méthode et route | Rôle |
| --- | --- |
| `GET /api/state` | Lire l’état courant en JSON. |
| `GET /api/stream` | Recevoir l’état courant puis les mises à jour en SSE. |
| `POST /api/start` | Lancer la simulation des cours. |
| `POST /api/reset` | Réinitialiser la partie, les cours et le portefeuille. |
| `POST /api/buy/{symbol}/{qty}` | Acheter une quantité d’actions. |
| `POST /api/sell/{symbol}/{qty}` | Vendre une quantité d’actions. |

## Tests et application packagée

`./mvnw test` exécute les tests HTTP de
[`GameResourceTest`](src/test/java/ch/lupogryph/GameResourceTest.java) sur un
conteneur PostgreSQL 18 distinct de celui du mode dev. Docker est donc aussi
nécessaire pour `./mvnw package`, qui exécute les tests par défaut.

Contrairement au mode dev, l’application packagée attend un serveur PostgreSQL
déjà démarré. Créer une base et un utilisateur, puis adapter les valeurs suivantes :

```bash
export QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/quarkus_demo
export QUARKUS_DATASOURCE_USERNAME=quarkus
read -rsp 'Mot de passe PostgreSQL : ' QUARKUS_DATASOURCE_PASSWORD; echo
export QUARKUS_DATASOURCE_PASSWORD
```

Pour démarrer un serveur PostgreSQL local avec ces paramètres :

```bash
docker run -d --name quarkus-demo-postgres \
  -p 127.0.0.1:5432:5432 -v quarkus-demo-pgdata:/var/lib/postgresql \
  -e POSTGRES_DB=quarkus_demo -e POSTGRES_USER="$QUARKUS_DATASOURCE_USERNAME" \
  -e POSTGRES_PASSWORD="$QUARKUS_DATASOURCE_PASSWORD" postgres:18
```

```bash
./mvnw package
java -jar target/quarkus-app/quarkus-run.jar
```

Hibernate valide le schéma sans le modifier. Pour initialiser une base vide
réservée à la démo, démarrer une fois avec
`QUARKUS_HIBERNATE_ORM_SCHEMA_MANAGEMENT_STRATEGY=update`, puis retirer ce
paramètre.

Autres formats : `./mvnw package -Dquarkus.package.jar.type=uber-jar` produit
un JAR autonome dans `target/`, et `./mvnw package -Dnative` produit un
exécutable natif. Sans GraalVM local, ajouter
`-Dquarkus.native.container-build=true` pour compiler dans un conteneur.

## Pour aller plus loin

- [Quarkus Data Hibernate](https://quarkus.io/guides/quarkus-data-hibernate)
- [Dev Services pour les bases de données](https://quarkus.io/guides/databases-dev-services)
- [Configuration des datasources](https://quarkus.io/guides/datasource)
- [Quarkus REST](https://quarkus.io/guides/rest)
