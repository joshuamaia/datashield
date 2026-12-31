package br.com.joshuamaia.datashield.playground.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.playground.application.ports.in.Playground;
import br.com.joshuamaia.datashield.playground.domain.Scenario;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
class PlaygroundController {

    record EvaluateRequest(@NotNull @Size(max = 100) List<@Size(max = 100) String> identifiedFields, @NotNull @Size(max = 30) Map<DataType, @NotNull ProtectionTechnique> choices) { }

    private final Playground playground;

    PlaygroundController(Playground playground) { this.playground = playground; }

    @GetMapping("/scenarios") List<Scenario> scenarios() { return playground.scenarios(); }

    @GetMapping("/scenarios/{id}") Playground.Opened open(CurrentUser user, @PathVariable String id) { return playground.open(user, id); }

    @PostMapping("/scenarios/{id}/evaluate")
    Playground.Result evaluate(CurrentUser user, @PathVariable String id, @Valid @RequestBody EvaluateRequest r) { return playground.evaluate(user, id, r.identifiedFields(), r.choices()); }

    @GetMapping("/samples") List<Playground.Sample> samples() { return playground.samples(); }

    @GetMapping("/samples/{name}")
    ResponseEntity<byte[]> sample(@PathVariable String name) {
        byte[] content = playground.sample(name);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString()).body(content);
    }
}
