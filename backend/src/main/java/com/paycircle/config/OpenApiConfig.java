package com.paycircle.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;

import io.swagger.v3.oas.models.info.Contact;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;


import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;

import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        
        final String securitySchemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("PayCircle REST API")
                      
                        .version("1.0.0")
                        .description("Split Smart. Pay Fair. Stay Connected. Complete backend REST API documentation for PayCircle group expense management, settlement engine, UPI payment requests, and budget analytics.")
                        .contact(new Contact().name("PayCircle Engineering").email("support@paycircle.app"))
                      
                      
                      
                        .license(new License().name("Apache 2.0").url("https://springdoc.org")))
            
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
            
            
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName,
                                            
                                new SecurityScheme()
                                        .name(securitySchemeName)
                                            
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Enter your JWT Bearer token to authorize requests")));
    }
}
