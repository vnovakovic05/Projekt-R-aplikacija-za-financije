# Backend

Backend je REST API izrađen u Javi 25 koristeći Spring Boot. Maven Wrapper pokreće Maven bez zasebne instalacije. PostgreSQL je baza, Flyway verzionira promjene sheme, a Spring Data JPA mapira podatke uz Hibernate `ddl-auto=validate`.

## Autentifikacija

Registracija prima `name`, `email` i `password` na `POST /api/auth/register`.
Lozinka mora imati najmanje 8 znakova i najviše 72 UTF-8 bajta, a email mora
biti jedinstven.
Lozinke se pohranjuju kao BCrypt hash. Prijava na `POST /api/auth/login`
prima email i lozinku, a vraća `accessToken`, `tokenType`, `expiresIn` (7200
sekundi) i korisnički profil. Token se šalje kao `Authorization: Bearer <token>`.
Sve rute osim registracije, prijave i `GET /api/health` zahtijevaju valjan JWT.

JWT ključ je obavezna varijabla okruženja `JWT_SECRET` i mora sadržavati
najmanje 32 bajta. Za lokalni Docker Compose razvoj kopirajte `.env.example`
u `.env` ili generirajte ključ, primjerice `openssl rand -base64 32`.
Koristite zaseban ključ za svako okruženje i nemojte ga pohranjivati u repozitorij.
Pri izravnom pokretanju backenda postavite `JWT_SECRET` u okruženju procesa
prije `spring-boot:run`.

## Pokretanje

Iz korijena repozitorija pokrenite:

```bash
Uđite u direktorij `backend`, zatim pokrenite na Windowsu:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Na macOS/Linuxu:

```bash
cd backend
./mvnw spring-boot:run
```
```

Provjera dostupnosti API-ja: `GET http://localhost:8080/api/health`.

## Testovi

```bash
Iz direktorija `backend`, na Windowsu:

```powershell
.\mvnw.cmd test
```

Na macOS/Linuxu:

```bash
./mvnw test
```
```

Testovi se pišu u `src/test/java` koristeći JUnit 5 i Spring MockMvc; uključuju
provjeru zdravstvene rute te dnevno/mjesečno generiranje i idempotentnost
ponavljajućih transakcija za kategorije prihoda i rashoda.

Flyway migracije nalaze se u `src/main/resources/db/migration`. Pojedinosti o
lokalnom pokretanju, baselineu postojeće baze i dodavanju budućih migracija
nalaze se u [`../db/Readme.md`](../db/Readme.md).
