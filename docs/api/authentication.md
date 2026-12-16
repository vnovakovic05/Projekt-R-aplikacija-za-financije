# API ugovor: autentifikacija

Dokument opisuje HTTP endpointe koji su trenutačno implementirani u backendu.
API koristi JSON. Lokalno je backend dostupan na `http://localhost:8080`, a
frontend prema zadanim postavkama pristupa API-ju preko relativnog prefiksa
`/api`.

## Pregled endpointa

| Metoda | Putanja | Autentifikacija | Namjena |
|---|---|---|---|
| `POST` | `/api/auth/register` | Nije potrebna | Registracija korisnika |
| `POST` | `/api/auth/login` | Nije potrebna | Prijava i izdavanje JWT-a |
| `GET` | `/api/health` | Nije potrebna | Provjera dostupnosti API-ja |

Ostali zahtjevi zahtijevaju valjan JWT. U backendu trenutačno nema
implementiranih CRUD endpointa za financijske podatke; postojeći modeli i
tablice baze sami po sebi nisu dostupni kroz HTTP API.

## Registracija

`POST /api/auth/register`

Zahtjev:

```http
Content-Type: application/json
```

```json
{
  "name": "Ana Horvat",
  "email": "ana@example.com",
  "password": "sigurna-lozinka"
}
```

| Polje | Tip | Pravila |
|---|---|---|
| `name` | string | Obavezno, nije samo prazan tekst, najviše 100 znakova |
| `email` | string | Obavezno, valjan format emaila, najviše 255 znakova |
| `password` | string | Obavezno, 8–72 znaka i najviše 72 UTF-8 bajta |

Email se sprema bez rubnih razmaka i pretvara u mala slova. Ime se sprema bez
rubnih razmaka. Lozinka se u bazi pohranjuje kao BCrypt hash, nikada kao čisti
tekst.

Uspješan odgovor: `201 Created`

```json
{
  "id": 1,
  "name": "Ana Horvat",
  "email": "ana@example.com"
}
```

Registracija ne prijavljuje korisnika i ne vraća token. Nakon nje klijent treba
pozvati endpoint za prijavu.

## Prijava

`POST /api/auth/login`

Zahtjev:

```http
Content-Type: application/json
```

```json
{
  "email": "ana@example.com",
  "password": "sigurna-lozinka"
}
```

| Polje | Tip | Pravila |
|---|---|---|
| `email` | string | Obavezno, valjan format emaila, najviše 255 znakova |
| `password` | string | Obavezno, 8–72 znaka i najviše 72 UTF-8 bajta |

Uspješan odgovor: `200 OK`

```json
{
  "accessToken": "<JWT>",
  "tokenType": "Bearer",
  "expiresIn": 7200,
  "user": {
    "id": 1,
    "name": "Ana Horvat",
    "email": "ana@example.com"
  }
}
```

`expiresIn` je trajanje tokena u sekundama (7200 sekundi, odnosno dva sata).
Odgovor nikada ne sadrži lozinku ni njezin hash.

## Pozivi koji zahtijevaju prijavu

Klijent treba poslati JWT u zaglavlju svakog zahtjeva prema zaštićenoj ruti:

```http
Authorization: Bearer <JWT>
```

Backend je bezsesijski (`STATELESS`): ne sprema prijavnu sesiju, nego provjerava
token priložen uz svaki zahtjev. Token se potpisuje algoritmom HS256. Sadrži
izdavatelja (`iss`), email korisnika (`sub`), ID korisnika (`userId`), vrijeme
izdavanja (`iat`) i vrijeme isteka (`exp`). Backend provjerava potpis,
izdavatelja i valjanost tokena, uključujući istek.

Potpisivanje i provjera koriste `JWT_SECRET`, koji mora sadržavati barem 32
bajta i mora biti konfiguriran u okruženju backenda. JWT je potpisan, ali nije
šifriran; klijent ne smije u njega spremati tajne podatke.

Frontend API klijent (`frontend/src/services/apiClient.ts`) trenutačno čita
token iz `localStorage` pod ključem `token` i automatski ga šalje kao Bearer
token. Backendov endpoint za prijavu vraća `accessToken`, no frontend još nema
implementirano spremanje tog odgovora, prikaz forme za prijavu/registraciju ni
odjavu. Frontend koji implementira prijavu treba po uspješnom odgovoru spremiti
`accessToken` pod ključem `token` ili uskladiti API klijent s odabranim
mehanizmom pohrane.

## Provjera dostupnosti

`GET /api/health`

Ne zahtijeva autentifikaciju.

Uspješan odgovor: `200 OK`

```json
{
  "status": "healthy"
}
```

## Greške

API greške koje obrađuje aplikacija vraćaju JSON objekt oblika:

```json
{
  "error": "Invalid request"
}
```

| HTTP status | Primjer `error` | Značenje |
|---|---|---|
| `400 Bad Request` | `Invalid request` | Nedostajuća ili nevaljana polja; nevaljani zahtjev |
| `401 Unauthorized` | `Invalid email or password` | Neispravni podaci za prijavu |
| `401 Unauthorized` | `Unauthorized` | Nema valjanog tokena za zaštićenu rutu |
| `409 Conflict` | `Email already registered` | Email je već registriran |
| `403 Forbidden` | `Forbidden` | Zahtjev je odbijen zbog nedostatnih ovlasti |
| `500 Internal Server Error` | `Request could not be completed` | Neočekivana greška integriteta baze |

Nevaljani JWT ili JWT kojem je istekao rok također rezultira odgovorom
`401 Unauthorized`. Greške validacije zahtjeva ne vraćaju pojedinačne poruke
po polju; frontend može prikazati opću poruku uz vlastitu validaciju obrazaca.
