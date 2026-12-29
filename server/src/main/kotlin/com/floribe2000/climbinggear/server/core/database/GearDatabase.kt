package com.floribe2000.climbinggear.server.core.database

import com.floribe2000.climbinggear.server.core.logging.logger
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import java.sql.SQLException

private const val MAX_CONNECTIONS = 10
private const val CONNECTION_TIMEOUT_MILLIS = 5_000L

/** The Postgres database. Opening it brings the schema up to date. */
class GearDatabase private constructor(
    private val dataSource: HikariDataSource,
) : AutoCloseable {
    private val database = Database.connect(dataSource)

    suspend fun <T> read(block: JdbcTransaction.() -> T): T =
        inTransaction(Connection.TRANSACTION_READ_COMMITTED, readOnly = true, block)

    /** All queries of [block] see the same state, even if somebody writes in between. */
    suspend fun <T> readSnapshot(block: JdbcTransaction.() -> T): T =
        inTransaction(Connection.TRANSACTION_REPEATABLE_READ, readOnly = true, block)

    /** [block] may run more than once if the connection fails, so it must not change anything outside the database. */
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
            val config =
                HikariConfig().apply {
                    this.jdbcUrl = jdbcUrl
                    maximumPoolSize = MAX_CONNECTIONS
                    connectionTimeout = CONNECTION_TIMEOUT_MILLIS
                    // Otherwise messages of the database quote the values that caused an error.
                    addDataSourceProperty("logServerErrorDetail", "false")
                }
            val dataSource = HikariDataSource(config)
            Flyway
                .configure()
                .dataSource(dataSource)
                .load()
                .migrate()
            return GearDatabase(dataSource)
        }
    }
}

/** A failed statement. Unlike the original exception it does not contain the SQL with the user's data. */
class DatabaseException(
    val sqlState: String?,
) : RuntimeException("The database reported error ${sqlState ?: "without a code"}")

internal fun SQLException.withoutValues(): DatabaseException =
    DatabaseException(sqlState ?: cause?.let { it as? SQLException }?.sqlState).also { it.stackTrace = stackTrace }
