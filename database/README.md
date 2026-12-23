# EcoChallenge 2.0 - Database

## Engine
- MySQL 8.x (tested with MySQL 8.4)

## Files
- `schema.sql` - drops/creates database `ecochallenge` and all tables/constraints/indexes.
- `data.sql` - demo seed data (roles, users, categories, challenges, participations, points, teams, rewards, notifications, audit logs).

## Recreate from scratch
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/data.sql
```

## Demo accounts (password for all: `Password123!`)
- admin@ecochallenge.local (ADMIN, PARTICIPANT)
- moderator@ecochallenge.local (MODERATOR, PARTICIPANT)
- ali@ecochallenge.local (PARTICIPANT)
- sara@ecochallenge.local (PARTICIPANT)
- youssef@ecochallenge.local (PARTICIPANT)

## Notes
- Passwords are stored as BCrypt hashes (never plain text).
- `point_transactions.reference` is UNIQUE to enforce idempotent point awards.
- `users.total_points` is a denormalized cache kept in sync by the service during transactional approval.
- `participations` has UNIQUE(challenge_id, user_id) to prevent duplicate submissions per challenge.
