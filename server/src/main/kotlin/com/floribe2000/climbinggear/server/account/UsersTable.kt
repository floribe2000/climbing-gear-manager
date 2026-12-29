package com.floribe2000.climbinggear.server.account

import org.jetbrains.exposed.v1.core.Table

internal object UsersTable : Table("users") {
    val id = uuid("id")
    val issuer = text("issuer")
    val subject = text("subject")
    val username = text("username")
    val email = text("email").nullable()

    override val primaryKey = PrimaryKey(id)
}
