import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { DatabaseSync } from "node:sqlite";

/**
 * Lightweight D1Database adapter backed by real SQLite (node:sqlite)
 * so tests execute the exact SQL migrations and atomic queries used in Cloudflare D1.
 */
export function createSqliteD1(): D1Database {
  const sqlite = new DatabaseSync(":memory:");
  const migrationPath = resolve(process.cwd(), "migrations/0001_init.sql");
  const migrationSql = readFileSync(migrationPath, "utf8");
  sqlite.exec(migrationSql);

  const makeStatement = (sql: string, bound: unknown[] = []): D1PreparedStatement => {
    const stmt: D1PreparedStatement = {
      bind(...values: unknown[]) {
        return makeStatement(sql, values);
      },
      async first<T = unknown>(colName?: string): Promise<T | null> {
        const prepared = sqlite.prepare(sql);
        const row = prepared.get(...(bound as never[])) as Record<string, unknown> | undefined;
        if (!row) return null;
        if (colName) return (row[colName] as T) ?? null;
        return row as T;
      },
      async run<T = Record<string, unknown>>(): Promise<D1Result<T>> {
        const prepared = sqlite.prepare(sql);
        const result = prepared.run(...(bound as never[]));
        return {
          results: [] as T[],
          success: true,
          meta: {
            duration: 0,
            size_after: 0,
            rows_read: 0,
            rows_written: Number(result.changes ?? 0),
            last_row_id: Number(result.lastInsertRowid ?? 0),
            changed_db: Number(result.changes ?? 0) > 0,
            changes: Number(result.changes ?? 0),
          },
        };
      },
      async all<T = Record<string, unknown>>(): Promise<D1Result<T>> {
        const prepared = sqlite.prepare(sql);
        const rows = prepared.all(...(bound as never[])) as T[];
        return {
          results: rows,
          success: true,
          meta: {
            duration: 0,
            size_after: 0,
            rows_read: rows.length,
            rows_written: 0,
            last_row_id: 0,
            changed_db: false,
            changes: 0,
          },
        };
      },
      raw: (async <T = unknown[]>(): Promise<T[]> => {
        const prepared = sqlite.prepare(sql);
        const rows = prepared.all(...(bound as never[])) as Record<string, unknown>[];
        return rows.map((r) => Object.values(r)) as T[];
      }) as D1PreparedStatement["raw"],
    };
    return stmt;
  };

  return {
    prepare(query: string) {
      return makeStatement(query);
    },
    async batch<T = unknown>(statements: D1PreparedStatement[]): Promise<D1Result<T>[]> {
      const results: D1Result<T>[] = [];
      for (const s of statements) {
        results.push(await s.all<T>());
      }
      return results;
    },
    async exec(query: string): Promise<D1ExecResult> {
      sqlite.exec(query);
      return { count: 1, duration: 0 };
    },
    async dump(): Promise<ArrayBuffer> {
      return new ArrayBuffer(0);
    },
    withSession(): D1DatabaseSession {
      throw new Error("withSession not implemented in test shim");
    },
  } as unknown as D1Database;
}
