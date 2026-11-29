package com.betterreads.clients.websearch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class WebSearchRunnerTest {

    private static final String SCHEMA = "{\"type\":\"object\"}";

    private static final Duration TIMEOUT = Duration.ofSeconds(1);

    private static final String PROMPT = "Red Rising";

    private static final String HOOK = "hook.mjs";

    private static final long CHILD_EXIT_SECONDS = 5;

    private static final String PASSED_ENV = "PATH|HOME|USER|LANG|CLAUDE_CONFIG_DIR|CLAUDE_CODE_OAUTH_TOKEN"
        + "|WEB_SEARCH_ALLOWED_DOMAINS|PWD|SHLVL|_";

    @TempDir
    private Path dir;

    private Optional<JsonNode> runStub(final String script) throws IOException {
        return answer(runStubForResult(script, HOOK));
    }

    private static Optional<JsonNode> answer(final SearchAttempt attempt) {
        return attempt instanceof SearchAttempt.Answered answered ? Optional.of(answered.answer()) : Optional.empty();
    }

    private SearchAttempt runStubForResult(final String script, final String hookName) throws IOException {
        Files.writeString(dir.resolve(HOOK), "");
        final Path stub = dir.resolve("stub.sh");
        Files.writeString(stub, "#!/bin/sh\n" + script + "\n");
        Files.setPosixFilePermissions(stub, PosixFilePermissions.fromString("rwx------"));
        final WebSearchProperties properties =
            WebSearchSamples.properties(stub.toString(), TIMEOUT, dir.resolve(hookName).toString());
        return new WebSearchRunner(properties).run(PROMPT, SCHEMA, WebSearchSamples.DOMAINS);
    }

    private static String echoOutput(final String structuredOutput) {
        return "cat > /dev/null; echo \"{\\\"is_error\\\":false,\\\"structured_output\\\":" + structuredOutput + "}\"";
    }

    @Nested
    class Output {

        @Test
        void shouldReturnTheRunUsage() throws IOException {
            final Path promptFile = dir.resolve("prompt.txt");
            final String script = "read -r line; printf %s \"$line\" > " + promptFile
                + "; echo '{\"is_error\":false,\"structured_output\":{},"
                + "\"num_turns\":1,\"total_cost_usd\":0.0221228,\"duration_ms\":1611,"
                + "\"permission_denials\":[{\"tool_name\":\"WebFetch\"}]}'";

            final SearchAttempt result = runStubForResult(script, HOOK);

            assertThat(result)
                .isEqualTo(new SearchAttempt.Answered(new JsonMapper().createObjectNode(), WebSearchSamples.USAGE));
            assertThat(Files.readString(promptFile)).isEqualTo(PROMPT);
        }

        @Test
        void shouldHideOtherEnvironment() throws IOException {
            final Optional<JsonNode> output = runStub(echoOutput(
                "{\\\"env\\\":\\\"$(env | cut -d= -f1 | tr '\\n' ' ')\\\","
                    + "\\\"domains\\\":\\\"$WEB_SEARCH_ALLOWED_DOMAINS\\\",\\\"path\\\":\\\"$PATH\\\"}"));

            assertThat(output).get().satisfies(node -> {
                assertThat(Arrays.asList(node.get("env").asString().split(" ")))
                    .allMatch(name -> name.isEmpty() || name.matches(PASSED_ENV));
                assertThat(node.get("domains").asString()).isEqualTo("isfdb.org,en.wikipedia.org");
                assertThat(node.get("path").asString()).isEqualTo(System.getenv("PATH"));
            });
        }
    }

    @Nested
    class Failures {

        @Test
        void shouldFailWithoutHook() throws IOException {
            final SearchAttempt attempt = runStubForResult(echoOutput("{}"), "missing.mjs");

            assertThat(attempt).isInstanceOf(SearchAttempt.Failed.class);
        }

        @Test
        void shouldStopTheChildProcessesOnTimeout() throws IOException {
            final Path pidFile = dir.resolve("child.pid");

            final SearchAttempt attempt = runStubForResult("sleep 30 & echo $! > " + pidFile + "; wait", HOOK);

            assertThat(attempt).isInstanceOf(SearchAttempt.Failed.class);
            final long childPid = Long.parseLong(Files.readString(pidFile).strip());
            ProcessHandle.of(childPid).map(ProcessHandle::onExit)
                .ifPresent(exit -> exit.completeOnTimeout(null, CHILD_EXIT_SECONDS, TimeUnit.SECONDS).join());
            assertThat(ProcessHandle.of(childPid).filter(ProcessHandle::isAlive)).isEmpty();
        }
    }
}
