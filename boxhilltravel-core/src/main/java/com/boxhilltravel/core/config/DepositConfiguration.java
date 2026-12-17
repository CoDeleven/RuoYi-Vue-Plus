package com.boxhilltravel.core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({DepositProperties.class, TailorMadeProperties.class})
public class DepositConfiguration {
}
