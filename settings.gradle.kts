import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64

val codeartifactUrlProperty = "codeartifactUrl"
val codeartifactUrl: String by lazy {
    providers.gradleProperty(codeartifactUrlProperty).orNull
        ?: throw GradleException("$codeartifactUrlProperty is unset: set it in ~/.gradle/gradle.properties or pass -PdependencySource=public")
}
val codeartifactUsername = "aws"
val codeartifactTokenVariable = "CODEARTIFACT_AUTH_TOKEN"
val publicSourceName = "public"
val codeartifactTokenProbePath = "org/springframework/boot/org.springframework.boot.gradle.plugin/maven-metadata.xml"
val codeartifactTokenProbeTimeout: Duration = Duration.ofSeconds(10)
val refusedTokenStatuses = setOf(401, 403)

val dependencyMirrorDir = providers.gradleProperty("dependencyMirrorDir")
val dependencySource = providers.gradleProperty("dependencySource")
val codeartifactToken = providers.environmentVariable(codeartifactTokenVariable).getOrElse("")

val usesMirror = dependencyMirrorDir.isPresent
if (usesMirror && !File(dependencyMirrorDir.get()).isAbsolute) {
    throw GradleException("dependencyMirrorDir must be an absolute path, got '${dependencyMirrorDir.get()}'")
}
val usesPublicSource = when (val source = dependencySource.orNull) {
    null -> false
    publicSourceName -> if (usesMirror) throw GradleException("dependencySource '$publicSourceName' and dependencyMirrorDir are both set, set only one") else true
    else -> throw GradleException("dependencySource must be '$publicSourceName' or unset, got '$source'")
}

fun codeartifactRefusalStatus(token: String): Int? {
    val credentials = Base64.getEncoder().encodeToString("$codeartifactUsername:$token".toByteArray())
    val request = HttpRequest.newBuilder(URI(codeartifactUrl + codeartifactTokenProbePath))
        .method("HEAD", HttpRequest.BodyPublishers.noBody())
        .header("Authorization", "Basic $credentials")
        .timeout(codeartifactTokenProbeTimeout)
        .build()
    return try {
        HttpClient.newBuilder().connectTimeout(codeartifactTokenProbeTimeout).build().use { client ->
            client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode().takeIf { it in refusedTokenStatuses }
        }
    } catch (e: IOException) {
        null
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    }
}

val probesCodeartifactToken = !usesMirror && !usesPublicSource && codeartifactToken.isNotEmpty() && !gradle.startParameter.isOffline
if (probesCodeartifactToken) {
    codeartifactRefusalStatus(codeartifactToken)?.let { status ->
        throw GradleException("CodeArtifact refused $codeartifactTokenVariable (HTTP $status): set it to a new CodeArtifact authorization token")
    }
}

fun RepositoryHandler.addLibrarySource() {
    when {
        usesMirror -> maven {
            name = "dependencyMirror"
            url = File(dependencyMirrorDir.get()).toURI()
            metadataSources {
                gradleMetadata()
                mavenPom()
            }
        }
        usesPublicSource -> mavenCentral()
        else -> maven {
            if (codeartifactToken.isEmpty()) {
                logger.warn("$codeartifactTokenVariable is empty: set it to a CodeArtifact authorization token")
            }
            name = "codeartifact"
            url = uri(codeartifactUrl)
            credentials {
                username = codeartifactUsername
                password = codeartifactToken
            }
        }
    }
}

fun RepositoryHandler.addPluginSource() {
    addLibrarySource()
    if (usesPublicSource) {
        gradlePluginPortal()
    }
}

pluginManagement.repositories.addPluginSource()

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories.addLibrarySource()
}

rootProject.name = "betterreads-backend"
