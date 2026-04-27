# Expense Split App (Micronaut + MySQL)

Simple full-stack starter for splitting group expenses.

## Features

- Register / login (token-based)
- Create groups and add members
- Add equal-split expenses
- View balances (`who owes whom`)
- Record settlements
- Basic browser UI at `/`

## Tech Stack

- Micronaut (Java 17)
- MySQL (JDBC + HikariCP)
- Static HTML/CSS/JS frontend

## Setup

1. Ensure MySQL is running.
2. Update credentials in `src/main/resources/application.yml` if needed:
   - `datasources.default.username`
   - `datasources.default.password`
3. Run:

```bash
mvn mn:run
```

4. Open:

```text
http://localhost:8080
```

## API Endpoints

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/groups`
- `POST /api/groups`
- `POST /api/groups/{groupId}/members`
- `POST /api/groups/{groupId}/expenses`
- `GET /api/groups/{groupId}/expenses`
- `GET /api/groups/{groupId}/balances`
- `POST /api/groups/{groupId}/settlements`

## Notes

- This is an MVP starter with simple in-memory auth tokens.
- For production, replace token map with JWT and add stronger validation, authorization rules, and tests.
