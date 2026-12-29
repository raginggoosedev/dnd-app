import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.PathItem
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.parser.OpenAPIV3Parser
import io.swagger.v3.parser.core.models.ParseOptions
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.openapitools.codegen.DefaultGenerator
import org.openapitools.codegen.config.CodegenConfigurator
import org.openapitools.codegen.config.GlobalSettings
import java.io.File

/** First line of every generated file. Files starting with it are owned by the generator. */
const val GENERATED_HEADER = "// Generated from api/openapi.yaml by `mise run generate:server`. Do not edit."

/** Feature for schemas used by more than one feature (or by none). */
private const val COMMON_FEATURE = "common"

/**
 * Generates Spring interfaces and DTOs from the OpenAPI contract into each
 * feature's `api` package:
 *
 * - Operations are grouped by their (single) tag: tag `Health` -> `<basePackage>.health.api`.
 * - A schema used only by one feature's operations goes to that feature's `api`
 *   package; a schema used by several features goes to `<basePackage>.common.api`.
 * - Every generated file starts with [GENERATED_HEADER]. Generated files that are no
 *   longer produced (removed operations, renamed schemas, removed features) are
 *   deleted. Files without the header are never touched.
 */
@UntrackedTask(because = "Writes into the source tree; runs on demand via `mise run generate:server`")
abstract class GenerateServerApi : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val spec: RegularFileProperty

    /** Kotlin source root the feature packages live in (server/src/main/kotlin). */
    @get:Internal
    abstract val sourceRoot: DirectoryProperty

    /** Package containing the feature packages, e.g. dnd.server. */
    @get:Input
    abstract val basePackage: Property<String>

    /** kotlin-spring generator options. */
    @get:Input
    abstract val generatorOptions: MapProperty<String, String>

    /** Scratch directory for raw generator output. */
    @get:Internal
    abstract val workDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val specFile = spec.get().asFile
        val base = basePackage.get()
        val root = sourceRoot.get().asFile
        val plan = FeaturePlan.from(parse(specFile))

        val written = mutableSetOf<File>()
        for (feature in plan.features) {
            val files = generateFeature(specFile, base, feature, plan)
            written += files
            logger.lifecycle("{}: {}", feature, files.joinToString { it.name }.ifEmpty { "(nothing)" })
        }

        val removed = deleteStale(root, base, written)
        if (removed.isNotEmpty()) logger.lifecycle("removed: {}", removed.joinToString { it.relativeTo(root).path })
    }

    private fun generateFeature(
        specFile: File,
        base: String,
        feature: String,
        plan: FeaturePlan,
    ): List<File> {
        val pkg = "$base.$feature.api"
        val out =
            workDir
                .get()
                .dir(feature)
                .asFile
                .apply { deleteRecursively() }
        val configurator =
            CodegenConfigurator()
                .setGeneratorName("kotlin-spring")
                .setInputSpec(specFile.absolutePath)
                .setOutputDir(out.absolutePath)
                .setApiPackage(pkg)
                .setModelPackage(pkg)
                .setValidateSpec(true)
        generatorOptions.get().forEach { (k, v) -> configurator.addAdditionalProperty(k, v) }

        // Only this feature's interface and DTOs. Leaving `supportingFiles` unset
        // skips everything else (ApiUtil.kt, README, pom.xml, ...).
        plan.tagOf[feature]?.let { configurator.addGlobalProperty("apis", it) }
        val owned = plan.schemasOwnedBy(feature)
        if (owned.isNotEmpty()) configurator.addGlobalProperty("models", owned.joinToString(","))
        listOf("apiTests", "modelTests", "apiDocs", "modelDocs").forEach { configurator.addGlobalProperty(it, "false") }

        // Schemas owned by other features are imported from their packages, not regenerated here.
        plan.owner.filterValues { it != feature }.forEach { (schema, owner) ->
            configurator.addSchemaMapping(schema, "$base.$owner.api.$schema")
        }

        try {
            DefaultGenerator().opts(configurator.toClientOptInput()).generate()
        } finally {
            GlobalSettings.reset()
        }

        val pkgPath = pkg.replace('.', '/')
        val generatedDir = File(out, "src/main/kotlin/$pkgPath")
        val targetDir = File(sourceRoot.get().asFile, pkgPath)
        return generatedDir.listFiles { f -> f.extension == "kt" }.orEmpty().sortedBy { it.name }.map { src ->
            val target = File(targetDir, src.name)
            val content = GENERATED_HEADER + "\n" + src.readText()
            // Only touch files whose content changed, so unchanged files keep their
            // timestamps (no needless recompiles or dev-server restarts).
            if (!target.isFile || target.readText() != content) {
                target.parentFile.mkdirs()
                target.writeText(content)
            }
            target
        }
    }

    /** Deletes generated files that weren't produced this run, then empty `api` folders. */
    private fun deleteStale(
        root: File,
        base: String,
        written: Set<File>,
    ): List<File> {
        val removed = mutableListOf<File>()
        for (apiDir in apiDirs(root, base)) {
            apiDir
                .listFiles { f -> f.isFile }
                .orEmpty()
                .filter { it !in written && it.isGenerated() }
                .forEach {
                    it.delete()
                    removed += it
                }
            if (apiDir.listFiles().isNullOrEmpty()) {
                apiDir.delete()
                apiDir.parentFile.takeIf { it.listFiles().isNullOrEmpty() }?.delete()
            }
        }
        return removed
    }
}

/** Fails if any `api` folder contains a file without [GENERATED_HEADER] (i.e. hand-written). */
@UntrackedTask(because = "Checks the source tree")
abstract class CheckServerApiFolders : DefaultTask() {
    @get:Internal
    abstract val sourceRoot: DirectoryProperty

    @get:Input
    abstract val basePackage: Property<String>

    @TaskAction
    fun check() {
        val root = sourceRoot.get().asFile
        val handWritten =
            apiDirs(root, basePackage.get())
                .flatMap { dir -> dir.listFiles { f -> f.isFile }.orEmpty().filterNot { it.isGenerated() } }
        if (handWritten.isNotEmpty()) {
            throw GradleException(
                "These files in api/ folders aren't generated. api/ folders are reserved for code " +
                    "generated from api/openapi.yaml; move them to the feature folder:\n" +
                    handWritten.joinToString("\n") { "  " + it.relativeTo(root).path },
            )
        }
    }
}

/** Every `<base>/<feature>/api` directory under [root]. */
private fun apiDirs(
    root: File,
    base: String,
): List<File> =
    File(root, base.replace('.', '/'))
        .listFiles { f -> f.isDirectory }
        .orEmpty()
        .map { File(it, "api") }
        .filter { it.isDirectory }
        .sortedBy { it.path }

private fun File.isGenerated(): Boolean = useLines { it.firstOrNull() == GENERATED_HEADER }

private fun parse(specFile: File): OpenAPI {
    val options = ParseOptions().apply { isResolve = false } // keep $refs so schema names stay visible
    val result = OpenAPIV3Parser().readLocation(specFile.absolutePath, null, options)
    return result.openAPI ?: throw GradleException(
        "Could not parse ${specFile.name}:\n" + result.messages.orEmpty().joinToString("\n"),
    )
}

/** Which feature each operation tag and schema belongs to. */
private class FeaturePlan(
    /** feature -> the tag whose operations it holds. */
    val tagOf: Map<String, String>,
    /** schema name -> owning feature. */
    val owner: Map<String, String>,
) {
    val features: List<String> = (tagOf.keys + owner.values).toSortedSet().toList()

    fun schemasOwnedBy(feature: String): List<String> = owner.filterValues { it == feature }.keys.sorted()

    companion object {
        private val featureName = Regex("[a-z][a-z0-9]*")

        fun from(api: OpenAPI): FeaturePlan {
            val components = api.components
            val schemas = components?.schemas.orEmpty()
            val tagOf = mutableMapOf<String, String>()
            val usedBy = mutableMapOf<String, MutableSet<String>>()

            for ((path, item) in api.paths.orEmpty()) {
                for ((method, op) in item.readOperationsMap()) {
                    val tag =
                        op.tags?.singleOrNull()
                            ?: throw GradleException("$method $path must have exactly one tag (it decides the feature package)")
                    val feature = tag.lowercase()
                    if (!featureName.matches(feature) || feature == COMMON_FEATURE) {
                        throw GradleException("Tag '$tag' ($method $path) must be one word of letters/digits and not '$COMMON_FEATURE'")
                    }
                    tagOf.putIfAbsent(feature, tag)?.let { existing ->
                        if (existing != tag) throw GradleException("Tags '$existing' and '$tag' both map to package '$feature'")
                    }
                    closure(directRefs(api, item, op), schemas).forEach { usedBy.getOrPut(it) { mutableSetOf() } += feature }
                }
            }

            val owner = schemas.keys.associateWith { name -> usedBy[name]?.singleOrNull() ?: COMMON_FEATURE }
            return FeaturePlan(tagOf, owner)
        }

        /** Schema names referenced directly by an operation (parameters, request body, responses). */
        private fun directRefs(
            api: OpenAPI,
            item: PathItem,
            op: Operation,
        ): Set<String> {
            val c = api.components
            val refs = mutableSetOf<String>()

            fun content(content: Content?) = content?.values?.forEach { schemaRefs(it.schema, refs) }

            (item.parameters.orEmpty() + op.parameters.orEmpty()).forEach { p ->
                val param = p.`$ref`?.let { c?.parameters?.get(it.refName()) } ?: p
                schemaRefs(param.schema, refs)
                content(param.content)
            }
            op.requestBody?.let { b -> content((b.`$ref`?.let { c?.requestBodies?.get(it.refName()) } ?: b).content) }
            op.responses?.values?.forEach { r ->
                val response = r.`$ref`?.let { c?.responses?.get(it.refName()) } ?: r
                content(response.content)
                response.headers?.values?.forEach { h -> schemaRefs((h.`$ref`?.let { c?.headers?.get(it.refName()) } ?: h).schema, refs) }
            }
            return refs
        }

        /** [start] plus every schema they reference, transitively. */
        private fun closure(
            start: Set<String>,
            schemas: Map<String, Schema<*>>,
        ): Set<String> {
            val seen = mutableSetOf<String>()
            val queue = ArrayDeque(start)
            while (queue.isNotEmpty()) {
                val name = queue.removeFirst()
                if (!seen.add(name)) continue
                val nested = mutableSetOf<String>()
                schemaRefs(schemas[name], nested)
                queue += nested
            }
            return seen
        }

        private fun schemaRefs(
            schema: Schema<*>?,
            out: MutableSet<String>,
        ) {
            if (schema == null) return
            schema.`$ref`?.let {
                out += it.refName()
                return
            }
            schema.properties?.values?.forEach { schemaRefs(it, out) }
            schemaRefs(schema.items, out)
            listOf(schema.allOf, schema.anyOf, schema.oneOf).forEach { list -> list?.forEach { schemaRefs(it, out) } }
            schemaRefs(schema.not, out)
            (schema.additionalProperties as? Schema<*>)?.let { schemaRefs(it, out) }
        }

        private fun String.refName() = substringAfterLast('/')
    }
}
