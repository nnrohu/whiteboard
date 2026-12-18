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
 * contracts/canvas-ops.schema.json against its fixtures: every file in fixtures/canvas-ops/valid
 * must validate, and every file in fixtures/canvas-ops/invalid must be rejected.
 */
class CanvasOpsSchemaTest {
    // Gradle runs tests with the module directory (contracts/) as the working directory.
    private val schemaFile = File("canvas-ops.schema.json")
    private val fixtures = File("fixtures/canvas-ops")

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
            val errors = validate(file)
            assertTrue(errors.isEmpty(), "${file.name} should be valid but: $errors")
        }
    }

    @TestFactory
    fun `invalid fixtures are rejected`() = fixtureFiles("invalid").map { file ->
        DynamicTest.dynamicTest(file.name) {
            assertTrue(validate(file).isNotEmpty(), "${file.name} should be rejected but validated")
        }
    }

    private fun validate(file: File) = schema.validate(file.readText(), InputFormat.JSON) { context ->
        // Format keywords (date-time) only annotate by default in 2020-12; we want them enforced.
        context.executionConfig { it.formatAssertionsEnabled(true) }
    }

    private fun fixtureFiles(kind: String): List<File> =
        File(fixtures, kind).listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
}
