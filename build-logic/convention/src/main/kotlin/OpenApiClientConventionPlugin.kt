import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask
import java.io.File

private data class OpenApiServiceSpec(
    val service: String,
    val taskSuffix: String,
    val operationFilter: String,
)

class OpenApiClientConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.pluginManager.apply("org.openapi.generator")

        val specs =
            listOf(
                OpenApiServiceSpec(
                    service = "exam",
                    taskSuffix = "Exam",
                    operationFilter =
                        listOf(
                            "StudentExamController_findMine",
                            "StudentExamController_start",
                            "SessionExamController_questions",
                            "SessionExamController_answers",
                            "SessionExamController_save",
                            "SessionExamController_saveBatch",
                            "SessionExamController_violations",
                            "SessionExamController_events",
                            "SessionExamController_heartbeatNow",
                            "SessionExamController_suspension",
                            "SessionExamController_resume",
                            "SessionExamController_submit",
                            "SessionExamController_file",
                        ).joinToString("|", prefix = "operationId:"),
                ),
                OpenApiServiceSpec(
                    service = "identity",
                    taskSuffix = "Identity",
                    operationFilter =
                        listOf(
                            "NativeAuthController_login",
                            "NativeAuthController_refresh",
                            "NativeAuthController_logout",
                        ).joinToString("|", prefix = "operationId:"),
                ),
                OpenApiServiceSpec(
                    service = "student",
                    taskSuffix = "Student",
                    operationFilter =
                        listOf(
                            "StudentController_findMine",
                            "StudentController_findMyClassroom",
                            "StudentController_findMyParticipantNumber",
                        ).joinToString("|", prefix = "operationId:"),
                ),
            )

        val generateTasks =
            specs.map { spec ->
                val outDir = target.layout.buildDirectory.dir("generated/openapi/${spec.service}")
                target.tasks.register<GenerateTask>("generate${spec.taskSuffix}OpenApi") {
                    generatorName.set("kotlin")
                    library.set("jvm-retrofit2")
                    inputSpec.set("${target.projectDir}/contracts/${spec.service}.openapi.json")
                    outputDir.set(outDir)
                    val basePkg = "id.sch.mts241alikhlash.istiqra.api.${spec.service}"
                    packageName.set(basePkg)
                    apiPackage.set("$basePkg.apis")
                    modelPackage.set("$basePkg.models")
                    generateApiTests.set(false)
                    generateModelTests.set(false)
                    generateApiDocumentation.set(false)
                    generateModelDocumentation.set(false)
                    openapiNormalizer.set(
                        mapOf(
                            "FILTER" to spec.operationFilter,
                        ),
                    )
                    typeMappings.set(
                        mapOf(
                            "UUID" to "kotlin.String",
                            "DateTime" to "kotlin.String",
                            "Date" to "kotlin.String",
                            "number" to "kotlin.Int",
                            "decimal" to "kotlin.Double",
                            "AnyType" to "JsonElement",
                            "object" to "JsonElement",
                        ),
                    )
                    importMappings.set(
                        mapOf(
                            "JsonElement" to "kotlinx.serialization.json.JsonElement",
                        ),
                    )
                    configOptions.set(
                        mapOf(
                            "library" to "jvm-retrofit2",
                            "dateLibrary" to "string",
                            "serializationLibrary" to "kotlinx_serialization",
                            "useCoroutines" to "true",
                            "omitGradleWrapper" to "true",
                        ),
                    )
                    doFirst {
                        target.delete(outDir)
                    }
                    doLast {
                        val pkgPath = basePkg.replace('.', '/')
                        target.delete(
                            outDir.map { it.file("src/main/kotlin/$pkgPath/infrastructure/ApiClient.kt") },
                            target.fileTree(outDir.map { it.dir("src/main/kotlin/$pkgPath/models") }) {
                                include("HealthControllerCheck*.kt")
                            },
                        )
                        val infraDir = outDir.get().dir("src/main/kotlin/$pkgPath/infrastructure").asFile
                        val javaTimeAdapters = listOf("LocalDate", "LocalDateTime", "OffsetDateTime")
                        javaTimeAdapters.forEach { File(infraDir, "${it}Adapter.kt").delete() }
                        val serializer = File(infraDir, "Serializer.kt")
                        serializer.writeText(
                            serializer
                                .readLines()
                                .filterNot { line ->
                                    line.startsWith("import java.time.") ||
                                        javaTimeAdapters.any { line.contains("contextual($it::class, ${it}Adapter)") }
                                }.joinToString("\n", postfix = "\n"),
                        )
                        val modelsDir = outDir.get().dir("src/main/kotlin/$pkgPath/models").asFile
                        modelsDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                            var text = file.readText()
                            text =
                                text.replace(
                                    "@Contextual @SerialName(value = \"answer\")",
                                    "@SerialName(value = \"answer\")",
                                )
                            text = Regex("kotlin\\.Int\\(\"(\\d+)\"\\)").replace(text, "$1")
                            when (file.name) {
                                "PaperQuestionDto.kt" -> {
                                    text = text.replace("val points: kotlin.Int", "val points: kotlin.Double")
                                }
                                "MyExamDto.kt" -> {
                                    text =
                                        text
                                            .replace("val subjectName: kotlin.String?,", "val subjectName: kotlin.String? = null,")
                                            .replace("val minSubmitMinutes: kotlin.Int,", "val minSubmitMinutes: kotlin.Int = 0,")
                                            .replace("val sessionId: kotlin.String?,", "val sessionId: kotlin.String? = null,")
                                            .replace("val activityId: kotlin.String?,", "val activityId: kotlin.String? = null,")
                                            .replace("val activityStatus: MyExamDto.ActivityStatus?,", "val activityStatus: MyExamDto.ActivityStatus? = null,")
                                            .replace("val eventId: kotlin.String?,", "val eventId: kotlin.String? = null,")
                                            .replace("val eventName: kotlin.String?,", "val eventName: kotlin.String? = null,")
                                            .replace("val roomName: kotlin.String?,", "val roomName: kotlin.String? = null,")
                                            .replace("val seatNumber: kotlin.Int?,", "val seatNumber: kotlin.Int? = null,")
                                            .replace("val participantNumber: kotlin.String?,", "val participantNumber: kotlin.String? = null,")
                                            .replace("val makeup: kotlin.Boolean,", "val makeup: kotlin.Boolean = false,")
                                            .replace("val deliveryMode: MyExamDto.DeliveryMode,", "val deliveryMode: MyExamDto.DeliveryMode = MyExamDto.DeliveryMode.ONLINE,")
                                            .replace("val hasPackage: kotlin.Boolean,", "val hasPackage: kotlin.Boolean? = null,")
                                            .replace("val offlineKind: MyExamDto.OfflineKind?\n", "val offlineKind: MyExamDto.OfflineKind? = null\n")
                                }
                                "StartedSessionDto.kt" -> {
                                    text =
                                        text
                                            .replace("val deadline: kotlin.Int", "val deadline: kotlin.Long")
                                            .replace("val serverTime: kotlin.Int", "val serverTime: kotlin.Long")
                                            .replace("val policy: ExamPolicyDto", "val policy: ExamPolicyDto = ExamPolicyDto()")
                                }
                                "ExamPolicyDto.kt" -> {
                                    text =
                                        text
                                            .replace("val violationLimit: kotlin.Int", "val violationLimit: kotlin.Int = 3")
                                            .replace("val focusThresholdMs: kotlin.Int", "val focusThresholdMs: kotlin.Long = 10_000L")
                                            .replace("val heartbeatIntervalMs: kotlin.Int", "val heartbeatIntervalMs: kotlin.Long = 15_000L")
                                            .replace("val gapRecordedMs: kotlin.Int", "val gapRecordedMs: kotlin.Long = 60_000L")
                                            .replace("val gapTokenMs: kotlin.Int", "val gapTokenMs: kotlin.Long = 300_000L")
                                            .replace("val gapViolationFrom: kotlin.Int", "val gapViolationFrom: kotlin.Int = 2")
                                            .replace("val tokenSlotSeconds: kotlin.Int", "val tokenSlotSeconds: kotlin.Int = 600")
                                            .replace("val lateToleranceMinutes: kotlin.Int", "val lateToleranceMinutes: kotlin.Int = 15")
                                            .replace("val minSubmitMinutes: kotlin.Int", "val minSubmitMinutes: kotlin.Int = 0")
                                            .replace("val autoOpenLeadMinutes: kotlin.Int", "val autoOpenLeadMinutes: kotlin.Int = 0")
                                            .replace("val autoCloseGraceMinutes: kotlin.Int", "val autoCloseGraceMinutes: kotlin.Int = 0")
                                            .replace("val shuffleQuestions: kotlin.Boolean", "val shuffleQuestions: kotlin.Boolean = true")
                                            .replace("val shuffleChoices: kotlin.Boolean", "val shuffleChoices: kotlin.Boolean = true")
                                            .replace("val allowWeb: kotlin.Boolean", "val allowWeb: kotlin.Boolean = true")
                                }
                                "NativeAuthResponseDto.kt" -> {
                                    text = text.replace("val expiresIn: kotlin.Int", "val expiresIn: kotlin.Long")
                                }
                            }
                            file.writeText(text)
                        }
                    }
                }
            }

        target.extensions.configure<ApplicationExtension> {
            sourceSets.getByName("main") {
                specs.forEach { spec ->
                    kotlin.srcDir(
                        target.layout.buildDirectory.dir("generated/openapi/${spec.service}/src/main/kotlin"),
                    )
                }
            }
        }

        target.tasks.withType(KotlinCompile::class.java).configureEach {
            dependsOn(generateTasks)
        }
        target.tasks.matching { it.name.startsWith("ksp") || it.name.startsWith("spotless") || it.name.startsWith("lint") }.configureEach {
            dependsOn(generateTasks)
        }
    }
}
