package com.floribe2000.climbinggear.server.core.logging

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import org.slf4j.LoggerFactory
import org.slf4j.event.Level

/** Hands Kermit's messages to SLF4J, so that Logback alone decides what is printed and how. */
class Slf4jLogWriter : LogWriter() {
    override fun isLoggable(
        tag: String,
        severity: Severity,
    ): Boolean = LoggerFactory.getLogger(tag).isEnabledForLevel(severity.toLevel())

    override fun log(
        severity: Severity,
        message: String,
        tag: String,
        throwable: Throwable?,
    ) {
        LoggerFactory
            .getLogger(tag)
            .atLevel(severity.toLevel())
            .setCause(throwable)
            .log(message)
    }

    private fun Severity.toLevel() =
        when (this) {
            Severity.Verbose -> Level.TRACE
            Severity.Debug -> Level.DEBUG
            Severity.Info -> Level.INFO
            Severity.Warn -> Level.WARN
            Severity.Error, Severity.Assert -> Level.ERROR
        }
}

fun installLogging() {
    Logger.setLogWriters(Slf4jLogWriter())
    Logger.setMinSeverity(Severity.Verbose)
}

/** @param name the class that logs, so that Logback can set levels per package */
fun logger(name: String): Logger = Logger.withTag(name)

inline fun <reified T : Any> logger(): Logger = logger(T::class.java.name)
