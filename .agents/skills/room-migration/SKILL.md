---
name: room-migration
description: >-
  Perform a safe Room 3 database schema change on CalendarDatabase with exported schemas,
  explicit Migration(N, N+1), and migration tests. Use whenever modifying Entities or DAOs.
---

# Room 3 Safe Schema Migration Workflow

`CalendarDatabase` uses Room 3 (`androidx.room3`, KSP, bundled SQLite) and **forbids destructive migrations**.

## Steps

1. **Inspect current schema:**
   - Read `app/src/main/java/.../data/db/CalendarDatabase.kt`, `Entities.kt`, and the latest `app/schemas/.../<N>.json`.
   - Read [docs/DATABASE.md](../../docs/DATABASE.md).
2. **Update entity & bump DB version:**
   - Modify or add `@Entity` classes and DAOs.
   - Increment `version = N + 1` in `@Database(...)`.
3. **Write explicit `Migration(N, N + 1)`:**
   - Implement `override suspend fun migrate(connection: SQLiteConnection)` in `CalendarDatabase.Companion`.
   - Register the migration in `AppModule.provideDatabase(...)`.
   - Match column types, nullability, defaults, foreign keys, and indices **exactly** with Room's generated schema JSON.
4. **Export schema & write migration test:**
   - Build or run KSP (`./gradlew :app:kspDebugKotlin`) so `app/schemas/.../<N+1>.json` is generated.
   - Add a migration test verifying `N -> N + 1` preserves existing rows and passes schema validation.
   - Never delete historical `app/schemas/.../*.json` files.
5. **Update documentation & version:**
   - Update [docs/DATABASE.md](../../docs/DATABASE.md) and bump `version.properties`.
