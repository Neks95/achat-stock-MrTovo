# Guide de lancement — SOA Achat & Stock (Ubuntu)

Ce guide permet à un ami de tester l'application sur un PC **Ubuntu** avec MariaDB, Java 17 et Maven.

## 1. Prérequis à installer

Ouvrir un terminal :

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk maven mariadb-server git
```

Vérifier les versions :

```bash
java -version     # doit afficher Java 17 (ou version compatible)
mvn -v
mariadb --version
```

Démarrer MariaDB et l'activer au démarrage :

```bash
sudo systemctl enable --now mariadb
sudo systemctl status mariadb --no-pager
```

> Si `systemctl` n'est pas disponible (WSL, conteneur…), utiliser :
> ```bash
> sudo service mariadb start
> ```

## 2. Récupérer le projet

Avec Git :

```bash
git clone <URL_DU_DEPOT> achat-stock
cd achat-stock
```

Ou si le projet a été copié/décompressé :

```bash
cd /chemin/vers/achat-stock
```

## 3. Initialiser la base de données

Le script `sql/00_init.sql` recrée complètement la base `achat_stock` et crée l'utilisateur applicatif `achat_user` / `achat2026`.

> ⚠️ Cette étape **supprime et recrée** la base `achat_stock` (données de test remises à zéro).

Sur Ubuntu, MariaDB utilise par défaut l'authentification `unix_socket` pour `root` : il faut donc passer par `sudo mysql`.

```bash
sudo mysql < sql/00_init.sql

for f in \
  sql/base-2026-12-16-authentification.sql \
  sql/base-2026-12-16-da.sql \
  sql/base-2026-12-16-da-proforma.sql \
  sql/base-2026-12-16-da-priorite.sql \
  sql/base-2026-12-16-workflow.sql \
  sql/base-2026-12-16-bc.sql \
  sql/base-2026-12-16-bl.sql \
  sql/base-2026-12-16-br.sql \
  sql/base-2026-12-16-br-retour.sql \
  sql/base-2026-12-16-facture.sql \
  sql/base-2026-12-16-paiement.sql \
  sql/base-2026-12-16-audit.sql \
  sql/base-2026-12-17-evolution-achat.sql \
  sql/base-2026-12-17-notifications.sql \
  sql/base-2026-12-17-finance.sql \
  sql/base-2026-12-17-logins-departements.sql
do
  sudo mysql < "$f"
done
```

> Si `root` MariaDB a un mot de passe, remplacer `sudo mysql` par `mysql -u root -p` dans les commandes ci-dessus.

Vérifier que la base est prête :

```bash
mysql -h 127.0.0.1 -u achat_user -pachat2026 achat_stock \
  -e "SELECT COUNT(*) AS articles FROM article; SELECT COUNT(*) AS demandes FROM demandeAchat;"
```

Résultat attendu : `articles = 21` et `demandes = 8`.

> Alternative : le script `bash sql/init_db.sh` fait la même chose en une commande, mais il suppose que `root` MariaDB accepte une connexion TCP sans mot de passe sur `127.0.0.1:3306`. Sur une installation Ubuntu standard, utiliser plutôt les commandes `sudo mysql` ci-dessus.

## 4. Lancer l'application

Depuis la racine du projet :

```bash
mvn spring-boot:run
```

Au premier lancement, Maven télécharge les dépendances (connexion Internet nécessaire). Attendre le message :

```text
Tomcat started on port 8080 (http)
Started StockApplication in ... seconds
```

Ouvrir ensuite dans le navigateur :

**http://localhost:8080/login**

### Alternative avec le JAR

```bash
mvn -q -DskipTests package
java -jar target/stock-0.0.1-SNAPSHOT.jar
```

### Si le port 8080 est déjà occupé

```bash
ss -ltnp | grep 8080          # voir le processus qui utilise le port
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

Puis ouvrir **http://localhost:8081/login**.

## 5. Comptes de test

Mot de passe unique : **`Pass@1234`**

| Rôle | Email |
|---|---|
| Direction Générale | `hery.andrianarivo@soatech.mg` |
| Service Achat | `toky.randriamampionona@soatech.mg` |
| Magasinier | `jean.rabehasy@soatech.mg` |
| Finance | `lala.ravelomanana@soatech.mg` |
| Chef de département Informatique | `solofo.rakotoarisoa@soatech.mg` |
| Chef de département RH | `voahangy.ratsimbazafy@soatech.mg` |
| Chef de service | `manda.rakotondrabe@soatech.mg` |
| Demandeur Informatique | `tiana.andriatsiferana@soatech.mg` |
| Demandeur RH | `lanto.rasoamanana@soatech.mg` |
| Employé | `fara.rasoanaivo@soatech.mg` |
| Finance (trésorier) | `haja.rasolofoniaina@soatech.mg` |
| Employé DG | `mialy.rasoarimalala@soatech.mg` |
| Chef de département Achats | `faniry.rabemananjara@soatech.mg` |
| Chef de département Finance | `hanta.rasoanaivo@soatech.mg` |
| Chef de département Informatique (2) | `lova.rabenandrasana@soatech.mg` |
| Chef de département RH (2) | `mamy.andriamanana@soatech.mg` |

> La liste complète des 21 comptes (1 `employee` + 1 `chef_departement` par département, plus les comptes historiques) est disponible dans le `README.md`.

## 6. Parcours de test rapide

1. Se connecter en **direction** : consulter le tableau de bord, le **Suivi financier** (`/finance`), la barre de recherche/filtres de `/stock`, le **Journal d'audit** (`/audit`) et tester les exports PDF/CSV/XLSX/XLS.
2. Se connecter en **demandeur** (`tiana...`) : créer une demande d'achat (`/da/form`), consulter le **Suivi des demandes** (`/suivi`) et ouvrir en lecture seule les fiches BC/BL/BR/facture liées à ses demandes (sans export ni action).
3. Se connecter en **chef de département** (`solofo...`) : valider ou rejeter la demande.
4. Se connecter en **magasinier** (`jean...`) : vérifier le stock de la DA, créer un bon de livraison puis un bon de réception.
5. Se connecter en **finance** (`lala...`) : saisir les priorités prix/paiement, contrôler les factures, enregistrer les paiements et consulter le **Suivi financier** (`/finance`, filtres et graphiques).
6. Vérifier les restrictions : un **employé** (`fara...`) ne voit que ses propres DA et le suivi de ses demandes, sans accès aux listes BC/BL/BR/factures/paiements/stock (`/finance`, `/audit` refusés) ; un **chef de département** ne voit que les DA de son département et peut ouvrir en lecture seule les documents liés.

Pour réinitialiser les données de test, refaire l'étape **3**.

## 7. Dépannage

| Problème | Solution |
|---|---|
| `Communications link failure` / connexion MariaDB refusée | `sudo systemctl start mariadb` puis relancer l'application |
| `Access denied for user 'achat_user'` | Réexécuter `sudo mysql < sql/00_init.sql`, vérifier `application.properties` (`achat_user` / `achat2026`) |
| Base déjà existante / données modifiées | Refaire l'étape 3 (réinitialisation complète) |
| Port 8080 déjà utilisé | Lancer sur 8081 avec l'option `--server.port=8081` |
| Maven ne télécharge rien | Vérifier la connexion Internet puis relancer `mvn spring-boot:run` |
| Arrêter l'application | `Ctrl + C` dans le terminal où elle tourne |
| Voir les logs | Ils s'affichent directement dans le terminal de lancement |
