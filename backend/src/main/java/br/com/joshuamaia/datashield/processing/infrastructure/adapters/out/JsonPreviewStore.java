package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles.PreviewRow;
import br.com.joshuamaia.datashield.processing.application.ports.out.PreviewStore;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
class JsonPreviewStore implements PreviewStore {

    private final JsonMapper mapper;

    JsonPreviewStore(JsonMapper mapper) { this.mapper = mapper; }

    @Override public void write(Path file, List<PreviewRow> rows) throws IOException { Files.write(file, mapper.writeValueAsBytes(rows)); }

    @Override public List<PreviewRow> read(Path file) throws IOException { return mapper.readValue(Files.readAllBytes(file), new TypeReference<>() { }); }
}
