package com.payos.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI payOsOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayOS-Lite Payment Orchestration & Ledger Engine API")
                        .description("High-performance real-time payment orchestration engine with multi-rail settlement (ACH/RTP/WIRE), double-entry immutable ledger, strict idempotency enforcement, and embedded Spring AI compliance agent.")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("PayOS Engineering Team")
                                .url("https://github.com/payos-lite"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://spring.io/")));
    }
}
