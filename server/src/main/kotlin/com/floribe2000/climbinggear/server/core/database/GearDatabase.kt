package com.floribe2000.climbinggear.server.core.database

import com.floribe2000.climbinggear.server.core.logging.logger
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import java.sql.SQLException

private const val MAX_CONNECTIONS = 10
private const val CONNECTION_TIMEOUT_MILLIS = 5_000L

/** Requests are short. If one hangs, for example because the network broke, it must not keep the write lock. */
private const val LIMITS =
    "SET statement_timeout = '20s'; SET lock_timeout = '10s'; SET idle_in_transaction_session_timeout = '20s'"
private const val SOCKET_TIMEOUT_SECONDS = "30"

/** The Postgres database. Opening it brings the schema up to date. */
class GearDatabase private constructor(
    private val dataSource: HikariDataSource,
) : AutoCloseable {
    // Clients repeat requests themselves.
    private val database = Database.connect(dataSource, databaseConfig = DatabaseConfig { defaultMaxAttempts = 1 })

    suspend fun <T> read(block: JdbcTransaction.() -> T): T =
        inTransaction(Connection.TRANSACTION_READ_COMMITTED, readOnly = true, block)

    /** All queries of [block] see the same state, even if somebody writes in between. */
    suspend fun <T> readSnapshot(block: JdbcTransaction.() -> T): T =
        inTransaction(Connection.TRANSACTION_REPEATABLE_READ, readOnly = true, block)

    suspend fun <T> write(block: JdbcTransaction.() -> T): T =
        inTransaction(Connection.TRANSACTION_READ_COMMITTED, readOnly = false, block)

    suspend fun isReachable(): Boolean =
        try {
            read { exec("SELECT 1") { it.next() } ?: false }
        } catch (e: DatabaseException) {
            log.w { "The database cannot be reached: ${e.message}" }
            false
        }

    override fun close() = dataSource.close()

    private suspend fun <T> inTransaction(
        isolation: Int,
        readOnly: Boolean,
        block: JdbcTransaction.() -> T,
    ): T =
        withContext(Dispatchers.IO) {
            try {
                transaction(database, isolation, readOnly, block)
            } catch (e: SQLException) {
                throw e.withoutValues()
            }
        }

    companion object {
        private val log = logger<GearDatabase>()

        fun open(jdbcUrl: String): GearDatabase {
            // With a connection of its own: a migration may take longer than a request.
            Flyway
                .configure()
                .dataSource(jdbcUrl, null, null)
                .load()
                .migrate()
            val config =
                HikariConfig().apply {
                    this.jdbcUrl = jdbcUrl
                    maximumPoolSize = MAX_CONNECTIONS
                    connectionTimeout = CONNECTION_TIMEOUT_MILLIS
                    connectionInitSql = LIMITS
                    addDataSourceProperty("socketTimeout", SOCKET_TIMEOUT_SECONDS)
                    // Otherwise messages of the database quote the values that caused an error.
                    addDataSourceProperty("logServerErrorDetail", "false")
                }
            return GearDatabase(HikariDataSource(config))
        }
    }
}

/** A failed statement. Unlike the original exception it does not contain the SQL with the user's data. */
class DatabaseException(
    val sqlState: String?,
    kind: String,
) : RuntimeException("The database reported $kind, SQL state ${sqlState ?: "unknown"}") {
    /** The database is down, overloaded or busy, so the same request can work later. */
    val isTemporary: Boolean = sqlState == null || sqlState.take(2) in temporaryClasses

    private companion object {
        /** No connection, rollback because of others, out of resources, lock not available, shut down or cancelled. */
        val temporaryClasses = setOf("08", "40", "53", "55", "57")
    }
}

internal fun SQLException.withoutValues(): DatabaseException {
    val origin = generateSequence<Throwable>(this) { it.cause }.filterIsInstance<SQLException>().last()
    val state = sqlState?.ifEmpty { null } ?: origin.sqlState?.ifEmpty { null }
    return DatabaseException(state, origin::class.java.simpleName).also { it.stackTrace = stackTrace }
}
