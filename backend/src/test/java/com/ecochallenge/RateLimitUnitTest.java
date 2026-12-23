package com.ecochallenge;

import com.ecochallenge.security.RateLimitFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitUnitTest {

    @Test
    void loginAttemptsAreLimitedAndReturnUniform429() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(3, 60);
        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest ok = new MockHttpServletRequest("POST", "/api/auth/login");
            ok.setRemoteAddr("10.0.0.1");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(ok, res, new MockFilterChain());
            assertEquals(200, res.getStatus());
        }
        MockHttpServletRequest blocked = new MockHttpServletRequest("POST", "/api/auth/login");
        blocked.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(blocked, res, new MockFilterChain());
        assertEquals(429, res.getStatus());
        assertTrue(res.getContentAsString().contains("\"status\":429"));
        assertTrue(res.getContentAsString().contains("\"path\":\"/api/auth/login\""));

        // Une autre origine n'est pas bloquée.
        MockHttpServletRequest other = new MockHttpServletRequest("POST", "/api/auth/login");
        other.setRemoteAddr("10.0.0.2");
        MockHttpServletResponse otherRes = new MockHttpServletResponse();
        filter.doFilter(other, otherRes, new MockFilterChain());
        assertEquals(200, otherRes.getStatus());
    }

    @Test
    void contactFormIsLimitedToo() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, 60);
        int[] expected = {200, 429};
        for (int status : expected) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/public/contact");
            req.setRemoteAddr("10.0.0.3");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertEquals(status, res.getStatus());
        }
    }
}
