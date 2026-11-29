# Journal IA — Kilasy

**Date :** 26 novembre 2026

**Outils utilisés :**
- **ChatGPT (GPT-6)** : mentor technique, analyse de l'architecture, et revue critique des modifications.
- **OpenCode** : exploration du code existant, propositions d'implémentation, et exécution des tests.
- **Environnement :** projet Java/Spring Boot local, IntelliJ IDEA et terminal.

## Changement : pénalité de retard sur les soumissions

### Échange 1 — Analyse de l'existant

**Demande :**
Analyser le fonctionnement actuel de Kilasy avant d'ajouter la pénalité de retard, en respectant les contraintes PROG5 : faire évoluer l'application existante sans réécriture ni refactorisation générale.

**Proposition de l'IA :**
La cartographie du code a révélé :
- 4 calculs de note indépendants dans `SubmissionController.get`, `SubmissionController.grade`, `GradeReport.build` et `CsvExport.export`.
- 4 détections du retard sous forme de booléen dans le code Java.
- 1 expression SQL supplémentaire dans l'export CSV.
- Une divergence d'arrondi : le CSV utilisait `Math.floor`, contrairement aux autres fonctionnalités qui utilisaient `HALF_UP`.
- Un mélange de `double` et de `BigDecimal` dans les calculs.

**Décision :**
Conserver l'architecture existante et limiter les modifications aux composants concernés par la pénalité.

**Pourquoi :**
La duplication du calcul et les différences d'arrondi pouvaient produire des notes différentes selon la fonctionnalité utilisée. Une correction ciblée était préférable à une refactorisation générale.

**Vérification :**
Analyse des contrôleurs, des classes métier et des requêtes SQL existantes.

### Échange 2 — Conception de la règle métier

**Demande :**
Définir une règle de pénalité conforme aux exigences du client :
- 10 % par jour entamé.
- Plafond de 50 %.
- Note jamais négative.
- Aucune pénalité pour une soumission rendue à l'heure.

**Proposition de l'IA :**
Centraliser le calcul dans une classe `GradeCalculator` annotée `@Component`.

Trois possibilités de conception ont été étudiées :
- Placer le calcul dans `GradeReport`.
- Utiliser une méthode statique.
- Créer un composant dédié `GradeCalculator`.

**Décision :**
Retenir `GradeCalculator`.

Conserver `raw_points` comme seule note stockée en base et calculer la note pénalisée à la volée.

Interpréter l'échéance, stockée dans une colonne SQL `DATE`, comme la fin de la journée concernée. Le retard commence à 00 h 00 le lendemain.

Utiliser `BigDecimal` et effectuer un seul arrondi final avec `HALF_UP`, à une décimale.

**Pourquoi :**
Un composant dédié sépare clairement le calcul de la note des responsabilités des contrôleurs et des classes de présentation.

Le calcul à la volée évite de stocker une valeur dérivée susceptible de devenir obsolète.

**Vérification :**
Les exemples du client ont été utilisés pour définir les résultats attendus :
- 16/20 à l'heure : 16.
- 2 heures de retard : 14,4.
- 3 jours de retard : 11,2.
- 8 jours de retard : 8.

### Échange 3 — Choix de la stratégie de tests

**Demande :**
Définir une stratégie de tests permettant de vérifier le calcul et la cohérence des différentes fonctionnalités.

**Proposition de l'IA :**
Trois stratégies ont été proposées :
- Tests unitaires uniquement.
- Tests unitaires et tests de cohérence sans base de données.
- Tests d'intégration avec PostgreSQL.

**Décision :**
Retenir les tests unitaires, les tests de cohérence sans base et les vérifications manuelles avec PostgreSQL.

Écarter les tests d'intégration PostgreSQL du périmètre de C1.

Ajouter `spring-boot-starter-test` dans `pom.xml` et documenter la règle métier dans le README.

**Pourquoi :**
Les tests automatisés indépendants de l'environnement permettent de vérifier le calcul et le câblage des principales fonctionnalités sans imposer une infrastructure PostgreSQL à chaque exécution.

Les requêtes SQL restent vérifiées manuellement. Cette décision ne remplace pas une éventuelle future stratégie de tests d'intégration.

**Vérification :**
Exécution des tests automatisés et préparation des vérifications manuelles avec l'application lancée.

### Échange 4 — Implémentation et corrections

**Demande :**
Implémenter la pénalité dans les fonctionnalités concernées en réutilisant le calcul centralisé.

**Proposition de l'IA :**
Créer `GradeCalculator` et adapter les composants existants :
- `SubmissionController`.
- `GradeReport`.
- `CsvExport`.

Ajouter également la note pénalisée dans `GET /submissions/{id}`.

**Décision :**
Retenir cette évolution ciblée et conserver la note brute en base.

Corriger également la divergence d'arrondi du CSV dans le périmètre de C1.

**Pourquoi :**
La centralisation permet aux fonctionnalités concernées d'utiliser le même algorithme et le même arrondi. Chaque fonctionnalité doit néanmoins transmettre correctement les données nécessaires au calcul.

**Vérification :**
Deux corrections ont été nécessaires pendant l'implémentation :
- Une erreur de compilation liée à une variable `max` encore typée `double`.
- Une attente de test incorrecte proposée par l'IA : au 12 novembre, il y avait deux jours de retard et non un.

La règle métier implémentée était correcte dans le deuxième cas.

### Échange 5 — Vérification et cohérence des résultats

**Demande :**
Vérifier que la note pénalisée est identique dans la correction, le relevé de notes et l'export CSV, puis contrôler les autres comportements concernés.

**Proposition de l'IA :**
Utiliser des tests automatisés de cohérence et compléter les vérifications avec l'application réellement connectée à PostgreSQL et Mailpit.

**Décision :**
Effectuer les tests automatisés et les vérifications manuelles sur l'environnement local.

**Vérification :**

**Tests automatisés :**
- `mvn test` : 11 tests exécutés, 0 échec, 0 erreur.
- `GradeCalculatorTest` : 9 tests couvrant notamment la pénalité, le plafond, l'arrondi et la note jamais négative.
- `GradeConsistencyTest` : 2 tests vérifiant les fonctionnalités `SubmissionController.grade`, `GradeReport.build` et `CsvExport.export`.
- `mvn package` : BUILD SUCCESS, JAR généré.

Les tests de cohérence utilisent un véritable `GradeCalculator`, mais simulent `JdbcTemplate` et `JavaMailSender`. Ils n'interrogent pas directement PostgreSQL.

**Vérifications manuelles :**

Application lancée avec PostgreSQL sur le port local 5433 et Mailpit.

- Emma, Requêtes SQL : note brute 27,5/40, soit 13,8/20 après arrondi. Correction : 13.8 ; relevé : 13.8 ; CSV : 13,8. Avant C1, le CSV affichait 13,7.
- Clara, Tri à bulles : 3 jours de retard, note pénalisée 11,2 dans les trois sorties.
- Exemples du client : Bob 14,4 ; Clara 11,2 ; David 8,0 après application du plafond de 50 %.

Le détail `GET /submissions/{id}` a également été vérifié manuellement sur les soumissions 2, 4, 10 et 11 : 14,4 ; 8,0 ; 12,0 ; 13,8.

L'e-mail de notification a été contrôlé manuellement dans Mailpit. Le message reçu par Clara contenait la note pénalisée : 11.2/20.

La colonne `en_retard` et l'affichage des soumissions non corrigées (note vide) ont conservé leur comportement attendu.

### Échange 6 — Revue technique et limites

**Demande :**
Examiner les résultats, identifier les limites des tests et vérifier les éventuels effets de bord.

**Analyse de l'IA :**

Plusieurs limites ont été identifiées :

- Les requêtes SQL ne sont pas couvertes par les tests automatisés. Leur fonctionnement a été vérifié manuellement.
- `GET /submissions/{id}` a été vérifié manuellement, mais ne possède pas de test automatisé spécifique.
- La validation de l'endpoint `SubmissionController.grade` concernant les points compris entre 0 et le barème a été constatée par lecture du code, sans test automatisé correspondant.
- Lors d'un appel `PUT /submissions/3/grade` avec les mêmes points et le même feedback, le code associe `graded_at = now()`. La valeur de cette colonne n'ayant pas été relevée avant et après l'appel, l'origine d'un éventuel changement n'est pas établie.

**Décision :**
Conserver ces éléments comme limites documentées de C1, sans entreprendre de refactorisation ou de correction supplémentaire hors périmètre.

Les adaptations locales de `compose.yaml` et `application.properties` sont préservées.

Aucun commit ni push n'a été effectué sans autorisation explicite.

## Bilan

La fonctionnalité de pénalité de retard a été implémentée dans Kilasy en respectant le principe d'évolution minimale du code existant.

Le calcul est centralisé dans `GradeCalculator`, la note brute reste stockée en base et les fonctionnalités concernées utilisent la même règle de pénalité et le même arrondi.

Les tests automatisés passent et les vérifications manuelles confirment la cohérence des résultats dans les différentes sorties, y compris le détail de la soumission et l'e-mail de notification.

Les limites de couverture SQL et certains comportements restant à examiner ont été documentés.

## Fichiers modifiés

**Nouveau :**
- `src/main/java/hei/school/GradeCalculator.java`
- `src/test/java/hei/school/GradeCalculatorTest.java`
- `src/test/java/hei/school/GradeConsistencyTest.java`

**Modifiés :**
- `src/main/java/hei/school/SubmissionController.java`
- `src/main/java/hei/school/GradeReport.java`
- `src/main/java/hei/school/CsvExport.java`
- `pom.xml`
- `README.md`

**Préservés :**
- `compose.yaml`
- `application.properties`

## Changement : notification SMS à la publication d'une note

### Échange 1 — Cadrage et décisions de conception

**Demande :**
Ajouter une notification par SMS à la publication d'une note, en plus de l'e-mail existant, sur la branche `feature/C2-notification`, sans réécriture ni décision technique prise à la place du développeur.

**Proposition de l'IA :**
La vérification de l'état Git a confirmé la branche `feature/C2-notification`, créée depuis le commit C1 `db343c0`, avec les adaptations locales `compose.yaml` et `application.properties` préservées hors versionnement.

Deux conceptions ont été étudiées :
- Une classe unique assurant à la fois le formatage et l'affichage du SMS.
- Une interface `SmsSender` associée à une implémentation simulée.

**Décision :**
Retenir l'abstraction `SmsSender` et l'implémentation `LogSmsSender`.

Conserver le bloc e-mail strictement inchangé et ajouter le SMS après lui dans `SubmissionController.grade`.

Formater la note dans le SMS avec une virgule décimale (`grade.toPlainString().replace('.', ',')`), conformément au format demandé par le client.

Ignorer l'envoi et journaliser un message lorsque le numéro de téléphone est absent, sans empêcher la publication de la note.

**Pourquoi :**
L'interface sépare le contrat d'envoi de son implémentation : changer de fournisseur de SMS ne touche pas au code de notation.

Le formatage en virgule répond au format de note demandé par le client pour le SMS.

Un numéro absent n'est pas une erreur de notation : la note doit être publiée dans tous les cas.

**Vérification :**
Lecture de `SubmissionController.grade` pour confirmer que le bloc e-mail n'est pas modifié, et sélection du format de note à virgule.

### Échange 2 — Implémentation de l'envoi SMS

**Demande :**
Implémenter l'envoi simulé du SMS et son câblage dans la publication de note.

**Proposition de l'IA :**
Créer :
- `src/main/java/hei/school/SmsSender.java` : interface avec la méthode `void send(String phone, String message)`.
- `src/main/java/hei/school/LogSmsSender.java` : implémentation `@Component` affichant `[SMS] <numéro> : <message>`.

Dans `SubmissionController` :
- injecter `SmsSender` ;
- appeler `smsSender.send(...)` après le bloc e-mail, avec un `try/catch` ciblé sur `RuntimeException` autour de cet appel uniquement.

Deux options d'affichage ont été démontrées : `System.out.println`, qui produit la sortie exacte `[SMS] …`, et SLF4J, qui ajoute un préfixe de logger.

**Décision :**
Retenir `System.out.println` pour `LogSmsSender`.

Découper le `try/catch` autour de l'appel SMS seul : une exception de SMS ne doit jamais interrompre la publication de la note, et le bloc e-mail reste protégé par sa gestion existante.

**Pourquoi :**
La sortie simulée doit correspondre au format `[SMS] <numéro> : <message>` attendu pour la démonstration ; le préfixe de logger modifierait ce format.

Le `try/catch` ciblé garantit qu'un échec d'envoi laisse la note publiée et l'e-mail envoyé.

**Vérification :**
`mvn compile` : BUILD SUCCESS après l'étape 1 comme après l'étape 2.

### Échange 3 — Stratégie de tests

**Demande :**
Couvrir le nouveau comportement par des tests automatisés.

**Proposition de l'IA :**
Trois scénarios ont été retenus dans `src/test/java/hei/school/SmsNotificationTest.java` :
1. Le SMS est envoyé avec le numéro de l'étudiant et la note.
2. Un échec du SMS n'empêche pas la publication de la note.
3. Un numéro absent supprime l'envoi du SMS mais publie quand même la note.

**Décision :**
Utiliser `ReflectionTestUtils` et Mockito pour injecter un `SmsSender` mocké dans `SubmissionController`, comme pour `JdbcTemplate` et `JavaMailSender` dans les tests de C1.

Ne pas couvrir par les tests l'envoi réel d'un SMS : il n'existe pas de fournisseur réel dans le projet.

**Pourquoi :**
Ces trois scénarios couvrent le comportement normal, la tolérance aux pannes et l'absence de numéro, qui sont les trois issues possibles de l'appel.

**Vérification :**
`mvn test -Dtest=SmsNotificationTest` : 3 tests exécutés, 0 échec, 0 erreur.

### Échange 4 — Validation et vérifications manuelles

**Demande :**
Valider l'ensemble de C2 et contrôler le comportement réel avec l'application lancée.

**Proposition de l'IA :**
Exécuter la suite complète et un scénario manuel sur l'environnement local (PostgreSQL port 5433, Mailpit).

**Décision :**
Effectuer les tests automatisés, le packaging et le scénario manuel sur l'environnement local, puis restaurer les données de démonstration.

**Vérification :**

**Tests automatisés :**
- `mvn test` : 14 tests exécutés, 0 échec, 0 erreur.
  - `GradeCalculatorTest` : 9 tests (C1).
  - `GradeConsistencyTest` : 2 tests (C1).
  - `SmsNotificationTest` : 3 tests (C2).
- `mvn package` : BUILD SUCCESS, JAR `kilasy-1.3.0.jar` généré.

**Vérifications manuelles :**
- Clara, soumission 3 : sortie `[SMS] +261 34 00 000 03 : Votre note pour « Tri à bulles » est disponible : 11,2/20.` et e-mail reçu dans Mailpit (`clara@etu.kilasy.test`, note `11.2/20.`) : l'e-mail de C1 est intact.
- Felix, soumission 12 : numéro NULL → log `Aucun numéro de SMS pour Felix, SMS ignoré`, une seule ligne `[SMS]` dans la sortie, e-mail reçu.
- Restauration et revérification des données de démonstration, puis arrêt de l'application.

### Échange 5 — Revue technique et limites

**Demande :**
Examiner les résultats de C2, identifier les limites des preuves et les points de vigilance.

**Analyse de l'IA :**

Limites documentées pour C2 :
- La panne SMS est simulée avec Mockito, pas provoquée dans l'application réelle.
- `JdbcTemplate` est mocké : les tests vérifient l'appel à `update()`, pas la persistance PostgreSQL.
- Les requêtes SQL ne sont pas vérifiées par des tests automatisés.
- Le format exact de la sortie console `[SMS]` est vérifié manuellement, pas par un test automatisé.
- Aucun fournisseur SMS réel n'a été testé.
- L'ambiguïté d'injection Spring : si plusieurs beans `SmsSender` coexistent, l'injection par type devient ambiguë et une sélection explicite est requise (`@Primary`, `@Qualifier` ou profil). L'ajout d'une classe `@Component` ne suffit pas toujours à garantir l'injection voulue.

**Décision :**
Conserver ces éléments comme limites documentées de C2, sans entreprendre de refactorisation ou de correction supplémentaire hors périmètre.

Les adaptations locales de `compose.yaml` et `application.properties` sont préservées.

**Vérification :**
Lecture du code produit et des sorties de tests et de l'application.

### Bilan de C2

La notification par SMS a été ajoutée à la publication d'une note, en plus de l'e-mail existant, via l'abstraction `SmsSender` et son implémentation simulée `LogSmsSender`.

Un échec d'envoi ou un numéro absent ne compromet jamais la publication de la note ni l'e-mail.

Les 14 tests passent et les vérifications manuelles confirment le format du SMS et le maintien de l'e-mail.

### Fichiers modifiés (C2)

**Nouveau :**
- `SmsSender.java`
- `LogSmsSender.java`
- `SmsNotificationTest.java`

**Modifié :**
- `SubmissionController.java`

**Fichiers locaux préservés (non modifiés par C2) :**
- `compose.yaml`
- `application.properties`
