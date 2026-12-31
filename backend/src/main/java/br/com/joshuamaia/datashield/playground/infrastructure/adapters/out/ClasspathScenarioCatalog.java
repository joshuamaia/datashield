package br.com.joshuamaia.datashield.playground.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.playground.application.ports.in.Playground.Sample;
import br.com.joshuamaia.datashield.playground.application.ports.out.ScenarioCatalog;
import br.com.joshuamaia.datashield.playground.domain.Scenario;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.*;

@Component
class ClasspathScenarioCatalog implements ScenarioCatalog {

    private final List<Scenario> scenarios;
    private final SortedMap<String, byte[]> samples = new TreeMap<>();

    ClasspathScenarioCatalog(JsonMapper mapper) throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        for (Resource resource : resolver.getResources("classpath*:samples/*.*")) {
            samples.put(resource.getFilename(), resource.getContentAsByteArray());
        }
        scenarios = mapper.readValue(resolver.getResource("classpath:scenarios.json").getContentAsByteArray(), new TypeReference<>() { });
        scenarios.forEach(s -> {
            if (!samples.containsKey(s.sample())) throw new IllegalStateException("Missing sample " + s.sample());
        });
    }

    @Override public List<Scenario> scenarios() { return scenarios; }

    @Override
    public List<Sample> samples() {
        return samples.entrySet().stream().map(e -> new Sample(e.getKey(), e.getKey().substring(e.getKey().lastIndexOf('.') + 1), e.getValue().length)).toList();
    }

    @Override
    public byte[] sample(String name) {
        byte[] content = samples.get(name);
        if (content == null) throw DataShieldException.notFound("Sample");
        return content.clone();
    }
}
