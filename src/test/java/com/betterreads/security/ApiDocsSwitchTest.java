package com.betterreads.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.betterreads.ratelimit.RateLimitFilter;
import com.betterreads.web.RequestIdFilter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(classes = {SecurityConfig.class, RequestIdFilter.class})
@EnableConfigurationProperties(CorsProperties.class)
@ImportAutoConfiguration({
    DispatcherServletAutoConfiguration.class,
    WebMvcAutoConfiguration.class,
    HttpMessageConvertersAutoConfiguration.class,
    JacksonAutoConfiguration.class,
    SpringDocConfiguration.class,
    SpringDocConfigProperties.class,
    SpringDocWebMvcConfiguration.class,
    SwaggerConfig.class,
    SwaggerUiConfigProperties.class,
    SwaggerUiOAuthProperties.class
})
@MockitoBean(types = {JwtAuthenticationFilter.class, RateLimitFilter.class})
class ApiDocsSwitchTest {

    private static final String API_DOCS = "/v3/api-docs";

    private static final String SWAGGER_UI_INDEX = "/swagger-ui/index.html";

    private static final String ROBOTS_HEADER = "X-Robots-Tag";

    private static final String ROBOTS_NOINDEX = "noindex, nofollow";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
    }

    @Nested
    @DisplayName("springdoc keys false")
    @TestPropertySource(properties = {"springdoc.api-docs.enabled=false", "springdoc.swagger-ui.enabled=false"})
    class DocsOff {

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {API_DOCS, SWAGGER_UI_INDEX})
        @DisplayName("should answer 404 through the docs chain when keys are false")
        void shouldAnswerNotFoundThroughDocsChainWhenKeysAreFalse(final String path) throws Exception {
            mockMvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andExpect(header().string(ROBOTS_HEADER, ROBOTS_NOINDEX));
        }
    }

    @Nested
    @DisplayName("springdoc keys unset")
    class DocsOn {

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {API_DOCS, SWAGGER_UI_INDEX})
        @DisplayName("should serve docs when keys are unset")
        void shouldServeDocsWhenKeysAreUnset(final String path) throws Exception {
            mockMvc.perform(get(path))
                .andExpect(status().isOk());
        }
    }
}
