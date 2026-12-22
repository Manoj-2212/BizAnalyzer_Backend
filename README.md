# BizAnalyzer Backend

Spring Boot 3 REST API for [BizAnalyzer](https://biz-analyzer-frontend.vercel.app): products, sales, stock alerts and an AI business assistant.

**Stack:** Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, MySQL / TiDB, Groq API

The Maven project is in `BizAnalyzer_Backend/`.

## Configuration

| Variable | Required | Purpose |
| --- | --- | --- |
| `DB_URL` | yes | JDBC URL, e.g. `jdbc:mysql://host:4000/bizanalyzer?sslMode=REQUIRED` |
| `DB_USERNAME`, `DB_PASSWORD` | yes | Database login |
| `JWT_SECRET` | yes | Random string, at least 32 characters |
| `GROQ_API_KEY` | yes | Key for the AI assistant |
| `ADMIN_PASSWORD` | recommended | Password for `admin`. Applied on every start, so it also resets a lost password |
| `STAFF_PASSWORD` | no | Password for the demo `staff` account (default `staff123`) |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated frontend origins |
| `GROQ_MODEL` | no | Groq model name |

Never commit real values. If `ADMIN_PASSWORD` is not set on an empty database, a random one is generated and written to the startup log.

## Run

```bash
cd BizAnalyzer_Backend
mvn spring-boot:run   # http://localhost:8080
mvn verify            # tests, on an in-memory database
```

On an empty database the app adds 500 sample products and 1,200 sample sales. Existing data is never overwritten.

## API

All routes except `/api/auth/**` need an `Authorization: Bearer <token>` header.

| Route | Purpose |
| --- | --- |
| `POST /api/auth/login` | Sign in |
| `/api/products` | Catalogue and stock (delete: admin only) |
| `/api/sales` | Sales, with search, filters and paging (delete: admin only) |
| `/api/analytics` | Dashboard and report figures by year and month |
| `/api/admin/users` | Team accounts (admin only) |
| `/api/alerts` | Stock alerts |
| `POST /api/chat` | AI assistant |
