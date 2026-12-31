package br.com.joshuamaia.datashield.shared.infrastructure.web;

import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.core.jackson.TypeNameResolver;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OpenApiConfig {

    /** Schemas are keyed by simple name, so two nested types called {@code Result} would be published as one. */
    @Bean
    ModelResolver modelResolver(ObjectMapperProvider mapper) {
        return new ModelResolver(mapper.jsonMapper(), new QualifiedNames());
    }

    private static final class QualifiedNames extends TypeNameResolver {
        @Override protected String getNameOfClass(Class<?> type) {
            Class<?> owner = type.getEnclosingClass();
            String name = super.getNameOfClass(type);
            return owner == null || owner.getSimpleName().endsWith("Controller") ? name : owner.getSimpleName() + name;
        }
    }
}
