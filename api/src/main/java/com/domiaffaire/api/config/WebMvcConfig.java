package com.domiaffaire.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configuration Spring MVC gardée de l'ancienne SwaggerConfig (springfox retiré, action 3).
 * Le client Angular lit les dates en tableau [année, mois, jour…] : Jackson 3 écrit des chaînes ISO par défaut,
 * on garde donc les réglages de Jackson 2 (JsonMapper.builderWithJackson2Defaults, guide de migration Jackson 3)
 * et ceux que Spring 6 appliquait avec @EnableWebMvc (Jackson2ObjectMapperBuilder).
 * Le format est figé par FormatJsonDatesIT.
 */
@Configuration
@EnableWebMvc
public class WebMvcConfig implements WebMvcConfigurer {

    static JsonMapper jsonMapper() {
        return JsonMapper.builderWithJackson2Defaults()
                .enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(MapperFeature.DEFAULT_VIEW_INCLUSION)
                .build();
    }

    @Override
    public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
        builder.withJsonConverter(new JacksonJsonHttpMessageConverter(jsonMapper()));
    }
}
