// Runs SQLite for the web app. Implements the messages documented at androidx.sqlite.driver.web.WebWorkerSQLiteDriver.
//
// Only for databases in memory: the web app keeps no data in the browser (docs/PLAN.md §6.1).
import sqlite3InitModule from "@sqlite.org/sqlite-wasm";

const databases = new Map();
const statements = new Map();
let nextId = 1;

const sqlite3 = sqlite3InitModule();

const commands = {
    open(sqlite, { fileName }) {
        if (fileName !== ":memory:") throw new Error(`Only :memory: is supported, not "${fileName}"`);
        const databaseId = nextId++;
        databases.set(databaseId, new sqlite.oo1.DB(":memory:"));
        return { databaseId };
    },

    prepare(sqlite, { databaseId, sql }) {
        const statement = databases.get(databaseId).prepare(sql);
        const statementId = nextId++;
        statements.set(statementId, { statement, databaseId });
        return {
            statementId,
            parameterCount: statement.parameterCount,
            columnNames: statement.columnCount > 0 ? statement.getColumnNames([]) : [],
        };
    },

    step(sqlite, { statementId, bindings }) {
        const { statement } = statements.get(statementId);
        const rows = [];
        const columnTypes = [];
        try {
            statement.clearBindings();
            bindings.forEach((value, index) => statement.bind(index + 1, value ?? null));
            while (statement.step()) {
                if (rows.length === 0) {
                    for (let column = 0; column < statement.columnCount; column++) {
                        columnTypes.push(sqlite.capi.sqlite3_column_type(statement.pointer, column));
                    }
                }
                // The driver cannot read a BigInt, which SQLite uses for integers above 2^53.
                rows.push(statement.get([]).map((value) => (typeof value === "bigint" ? Number(value) : value)));
            }
        } finally {
            statement.reset();
        }
        return { rows, columnTypes };
    },

    close(sqlite, { statementId, databaseId }) {
        if (statementId != null) {
            statements.get(statementId)?.statement.finalize();
            statements.delete(statementId);
        }
        if (databaseId != null) {
            for (const [id, entry] of statements) {
                if (entry.databaseId === databaseId) {
                    entry.statement.finalize();
                    statements.delete(id);
                }
            }
            databases.get(databaseId)?.close();
            databases.delete(databaseId);
        }
    },
};

self.onmessage = async ({ data: { id, data } }) => {
    try {
        const sqlite = await sqlite3;
        const result = commands[data.cmd](sqlite, data);
        // "close" is the only command without an answer.
        if (result !== undefined) self.postMessage({ id, data: result });
    } catch (error) {
        self.postMessage({ id, error: error?.message ?? String(error) });
    }
};
