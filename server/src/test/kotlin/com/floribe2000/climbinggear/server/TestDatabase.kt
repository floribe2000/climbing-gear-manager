package com.floribe2000.climbinggear.server

import com.floribe2000.climbinggear.server.core.database.GearDatabase
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.sql.DriverManager

/** One Postgres for the whole test run. Tests stay apart by using a new user each. */
object TestDatabase {
    private val container by lazy {
        val image =
            DockerImageName
                .parse("public.ecr.aws/docker/library/postgres:18.7-alpine")
                .asCompatibleSubstituteFor("postgres")
        PostgreSQLContainer(image).apply { start() }
    }

    val shared: GearDatabase by lazy { GearDatabase.open(jdbcUrl()) }

    /** An empty database for tests that need one of their own. */
    fun create(name: String): String {
        execute(jdbcUrl(), "CREATE DATABASE $name")
        return jdbcUrl(name)
    }

    fun jdbcUrl(name: String = container.databaseName): String =
        "jdbc:postgresql://${container.host}:${container.firstMappedPort}/$name" +
            "?user=${container.username}&password=${container.password}"

    fun execute(
        url: String,
        sql: String,
    ) {
        DriverManager.getConnection(url).use { connection -> connection.createStatement().use { it.execute(sql) } }
    }
}
