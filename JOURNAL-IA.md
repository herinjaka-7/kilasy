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
