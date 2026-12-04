package com.betterreads.web;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResponseEnvelopeOpenApiCustomizerTest {

    private static final String TEXT_PLAIN = "text/plain";

    @Test
    @DisplayName("should leave plain text answers unwrapped")
    void shouldLeavePlainTextAnswersUnwrapped() {
        final StringSchema schema = new StringSchema();
        final MediaType media = new MediaType().schema(schema);
        final Operation operation = new Operation().responses(new ApiResponses()
            .addApiResponse("200", new ApiResponse().content(new Content().addMediaType(TEXT_PLAIN, media))));
        final OpenAPI openApi = new OpenAPI()
            .components(new Components())
            .paths(new Paths().addPathItem("/version", new PathItem().get(operation)));

        new ResponseEnvelopeOpenApiCustomizer().responseEnvelopeCustomizer().customise(openApi);

        assertThat(media.getSchema()).isSameAs(schema);
    }
}
