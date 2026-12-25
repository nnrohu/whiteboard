package com.chalkmate.contracts

import com.networknt.schema.InputFormat
import com.networknt.schema.Schema
import com.networknt.schema.SchemaLocation
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import com.networknt.schema.dialect.Dialects
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File
import kotlin.test.assertTrue

/**
 * Validates contracts/agent-tools.schema.json against shared fixtures in fixtures/agent-tools/
 * (also validated in Python by backend/agent-gateway contract tests per ADR 0005 / ADR 0017).
 */
class AgentToolsSchemaTest {
    private val schemaFile = File("agent-tools.schema.json")
    private val fixtures = File("fixtures/agent-tools")

    private val schema: Schema = SchemaRegistry
        .withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(schemaFile.readText(), InputFormat.JSON)

    @Test
    fun `schema is a valid JSON Schema 2020-12 document`() {
        val metaSchema = SchemaRegistry.withDialect(Dialects.getDraft202012())
            .getSchema(SchemaLocation.of(Dialects.getDraft202012().id))
        val errors = metaSchema.validate(schemaFile.readText(), InputFormat.JSON)
        assertTrue(errors.isEmpty(), "Schema does not match the 2020-12 meta-schema: $errors")
    }

    @Test
    fun `both fixture folders have fixtures`() {
        assertTrue(fixtureFiles("valid").isNotEmpty(), "No valid fixtures found in ${fixtures.absolutePath}")
        assertTrue(fixtureFiles("invalid").isNotEmpty(), "No invalid fixtures found in ${fixtures.absolutePath}")
    }

    @TestFactory
    fun `valid fixtures validate`() = fixtureFiles("valid").map { file ->
        DynamicTest.dynamicTest(file.name) {
            val errors = schema.validate(file.readText(), InputFormat.JSON) { context ->
                context.executionConfig { it.formatAssertionsEnabled(true) }
            }
            assertTrue(errors.isEmpty(), "${file.name} should be valid but: $errors")
        }
    }

    @TestFactory
    fun `invalid fixtures are rejected`() = fixtureFiles("invalid").map { file ->
        DynamicTest.dynamicTest(file.name) {
            val errors = schema.validate(file.readText(), InputFormat.JSON) { context ->
                context.executionConfig { it.formatAssertionsEnabled(true) }
            }
            assertTrue(errors.isNotEmpty(), "${file.name} should be rejected but validated")
        }
    }

    private fun fixtureFiles(kind: String): List<File> =
        File(fixtures, kind).listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
}
