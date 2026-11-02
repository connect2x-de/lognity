package de.connect2x.lognity.config

import de.connect2x.lognity.api.backend.Backend
import de.connect2x.lognity.api.logger.Logger
import de.connect2x.lognity.backend.DefaultBackend
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.io.Buffer
import kotlinx.io.writeString

class UnnamedLoggerFilterTest {
    @Test
    fun `JSON name exclusions keep unnamed loggers and reject only matching prefixes`() {
        val previousConfig = DefaultBackend.configSpec
        val previousOut = System.out
        val bytes = ByteArrayOutputStream()
        val capture = PrintStream(bytes)
        try {
            Backend.set(DefaultBackend)
            SerializableConfig uses CoreConfigExtension
            val source =
                Buffer().apply {
                    writeString(
                        """
                        {
                          "version": 1, "level": "DEBUG", "enabled": true,
                          "appenders": [
                            {
                              "type": "system_console", "name": "filtered",
                              "pattern": "filtered:{{message}}", "formatter": "default",
                              "filter": { "conditions": [
                                { "type": "and", "conditions": [
                                  { "type": "logger_name", "condition": "NOT_STARTS_WITH",
                                    "value": "de.connect2x.trixnity.client.store" },
                                  { "type": "logger_name", "condition": "NOT_STARTS_WITH",
                                    "value": "de.connect2x.trixnity.client.MatrixClient" }
                                ] }
                              ] }
                            },
                            {
                              "type": "system_console", "name": "unfiltered",
                              "pattern": "unfiltered:{{message}}", "formatter": "default"
                            }
                          ]
                        }
                        """
                            .trimIndent()
                    )
                }
            val config = SerializableConfig.load(source).asConfig()
            DefaultBackend.configSpec = { setFrom(config) }
            System.setOut(capture)
            Logger().debug { "unnamed" }
            Logger("de.connect2x.trixnity.client.store.Store").debug { "excluded-store" }
            Logger("de.connect2x.trixnity.client.MatrixClient").debug { "excluded-client" }
            Logger("my.application").debug { "allowed" }
            Logger("").debug { "empty-name" }
            capture.flush()
            val lines =
                bytes.toString(Charsets.UTF_8).lineSequence().filter { it.isNotEmpty() }.toList()
            assertEquals(
                listOf(
                    "filtered:unnamed",
                    "unfiltered:unnamed",
                    "unfiltered:excluded-store",
                    "unfiltered:excluded-client",
                    "filtered:allowed",
                    "unfiltered:allowed",
                    "filtered:empty-name",
                    "unfiltered:empty-name",
                ),
                lines,
            )
        } finally {
            System.setOut(previousOut)
            capture.close()
            DefaultBackend.configSpec = previousConfig
            Backend.reset()
        }
    }
}
