package com.ecochallenge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    // Static public exposure of uploaded proofs is intentionally disabled.
    // Files are served through authenticated endpoints.
}
