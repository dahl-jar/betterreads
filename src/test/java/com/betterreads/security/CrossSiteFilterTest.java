package com.betterreads.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CrossSiteFilterTest {

    private final CrossSiteFilter filter = new CrossSiteFilter(List.of("https://trusted.example"));

    private final MockFilterChain chain = new MockFilterChain();

    @ParameterizedTest
    @CsvSource({
        "POST,,https://other.example", "PUT,,https://other.example",
        "PATCH,,https://other.example", "DELETE,,https://other.example",
        "POST,same-origin,https://host:bad", "PUT,,https://host:bad",
        "POST,same-site,", "POST,cross-site,", "POST,unknown,",
        "POST,same-site,http://localhost", "POST,cross-site,http://localhost", "POST,unknown,http://localhost"
    })
    void shouldRefuseForeignWrites(final String method, final String site, final String origin) throws Exception {
        final MockHttpServletRequest request = request(method, site, origin);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
        assertThat(response.getContentAsByteArray()).isEmpty();
        assertThat(chain.getRequest()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
        "cross-site,https://trusted.example", "same-origin,", "none,", ",",
        "'',http://localhost", ",http://localhost"
    })
    void shouldPassAllowedWrites(final String site, final String origin) throws Exception {
        final MockHttpServletRequest request = request("POST", site, origin);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "OPTIONS"})
    void shouldPassForeignReads(final String method) throws Exception {
        final MockHttpServletRequest request = request(method, "cross-site", "https://other.example");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    private static MockHttpServletRequest request(final String method, final String site, final String origin) {
        final MockHttpServletRequest request = new MockHttpServletRequest(method, "/version");
        if (site != null) {
            request.addHeader("Sec-Fetch-Site", site);
        }
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        return request;
    }
}
