package com.betterreads.errors;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private static final String UNEXPECTED_ERROR = "database connection lost";

    private static final String STREAM_PATH = "/stream";

    private static final String UNEXPECTED_ERROR_LOG = "Unexpected error";

    private static final String FAILED_SEND = "Failed to send";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Nested
    class WhenForbidden {

        @Test
        void shouldReturn403() {
            final ProblemDetail problem = handler.handleForbidden(new ForbiddenException("not yours"));

            assertThat(problem.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        }
    }

    @Nested
    class WhenUnexpectedErrorOccurs {

        @Test
        void shouldReturn500WithoutInternals() {
            final ProblemDetail problem = handler.handleUnexpected(new RuntimeException(UNEXPECTED_ERROR));

            assertThat(problem)
                    .extracting(ProblemDetail::getStatus, ProblemDetail::getDetail)
                    .containsExactly(HttpStatus.INTERNAL_SERVER_ERROR.value(), "An unexpected error occurred");
        }
    }

    @Nested
    @ExtendWith(OutputCaptureExtension.class)
    class WhenStreamFails {

        @Test
        void shouldLogErrorWhenFirstSendFailsWithClientConnected(final CapturedOutput output) throws Exception {
            final MockMvc mockMvc = failingMvc(
                    new IllegalStateException(FAILED_SEND, new IllegalArgumentException("no converter")));

            final ResultActions result = mockMvc.perform(MockMvcRequestBuilders.get(STREAM_PATH));

            result.andExpect(MockMvcResultMatchers.status().isInternalServerError());
            assertThat(output).contains(UNEXPECTED_ERROR_LOG);
        }

        private MockMvc failingMvc(final IllegalStateException failure) {
            final StandaloneMockMvcBuilder builder = MockMvcBuilders.standaloneSetup(new FailingSend(failure));
            builder.setControllerAdvice(new GlobalExceptionHandler());
            return builder.build();
        }

        @RestController
        static final class FailingSend {

            private final IllegalStateException failure;

            FailingSend(final IllegalStateException failure) {
                this.failure = failure;
            }

            @GetMapping(STREAM_PATH)
            void stream() {
                throw failure;
            }
        }
    }
}
