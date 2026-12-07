package com.epam.gym.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class RestWebConfigTest {
    @Test
    void configuresIsoDateJsonAndBeanValidation() throws Exception {
        var config = new RestWebConfig();
        var converter = new MappingJackson2HttpMessageConverter(new ObjectMapper());
        var converters = new ArrayList<HttpMessageConverter<?>>();
        converters.add(converter);
        config.extendMessageConverters(converters);
        assertTrue(converter.getObjectMapper().getRegisteredModuleIds().contains(new JavaTimeModule().getTypeId()));
        assertEquals("\"2025-03-10\"", converter.getObjectMapper().writeValueAsString(LocalDate.of(2025, 3, 10)));

        LocalValidatorFactoryBean validator = (LocalValidatorFactoryBean) config.validator();
        validator.afterPropertiesSet();
        assertNotNull(validator.getValidator());
        validator.destroy();
    }
}
