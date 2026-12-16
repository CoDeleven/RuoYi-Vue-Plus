package com.boxhilltravel.core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({CustomerAuthProperties.class, ContentAiAuthProperties.class})
public class CustomerAuthConfiguration {
}
