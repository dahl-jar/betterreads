package com.betterreads.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.betterreads.ratelimit.RateLimitFilter;
import com.betterreads.web.PublicVersionController;
import com.betterreads.web.RequestIdFilter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(classes = {SecurityConfig.class, CorsConfig.class,
    RequestIdFilter.class, PublicVersionController.class})
@EnableConfigurationProperties(CorsProperties.class)
@ImportAutoConfiguration({
    DispatcherServletAutoConfiguration.class,
    WebMvcAutoConfiguration.class,
    HttpMessageConvertersAutoConfiguration.class,
    JacksonAutoConfiguration.class
})
@TestPropertySource(properties = "APP_VERSION=1.0.2-abc1234")
class PublicVersionRouteTest {

    private static final String VERSION_PATH = "/version";

    private static final String VERSION = "1.0.2-abc1234";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockitoBean
    private RateLimitFilter rateLimitFilter;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws IOException, ServletException {
        passThrough(this.jwtAuthenticationFilter);
        passThrough(this.rateLimitFilter);
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
    }

    @Test
    @DisplayName("should answer the uncached version text without a token")
    void shouldAnswerTheUncachedVersionTextWithoutAToken() throws Exception {
        mockMvc.perform(get(VERSION_PATH))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().string(VERSION));
    }

    @ParameterizedTest
    @CsvSource({"Origin,https://other.example", "Sec-Fetch-Site,cross-site"})
    void shouldRefuseForeignWritesBeforeRateLimiting(final String name, final String value) throws Exception {
        mockMvc.perform(post(VERSION_PATH).header(name, value))
            .andExpect(status().isForbidden())
            .andExpect(header().exists(RequestIdFilter.HEADER))
            .andExpect(content().string(""));

        verify(rateLimitFilter, never()).doFilter(any(), any(), any());
    }

    private static void passThrough(final Filter filter)
        throws IOException, ServletException {
        doAnswer(invocation -> {
            invocation.<FilterChain>getArgument(2)
                .doFilter(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(filter).doFilter(any(), any(), any());
    }
}
