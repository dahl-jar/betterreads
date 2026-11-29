package com.betterreads.ratelimit;

// PMD.AvoidUsingHardCodedIP: client IPs are fixtures from the 203.0.113.0/24 documentation range.
@SuppressWarnings("PMD.AvoidUsingHardCodedIP")
final class RateLimitFixtures {

    static final String CLIENT_A = "203.0.113.10";

    static final String CLIENT_B = "203.0.113.20";

    static final String PROXY = "203.0.113.1";

    static final String PROXY_CIDR = "203.0.113.1/32";

    static final String XFF_HEADER = "X-Forwarded-For";

    static final String CF_CONNECTING_IP_HEADER = "CF-Connecting-IP";

    private RateLimitFixtures() {
    }
}
