package mg.nexora.biodiversity.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import mg.nexora.biodiversity.model.EventReference;
import mg.nexora.biodiversity.model.keys.EventReferenceKey;
import mg.nexora.biodiversity.service.EventReferenceService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/event-references")
public class EventReferenceController {
    private final EventReferenceService service;

    public EventReferenceController(EventReferenceService service) {
        this.service = service;
    }

    @GetMapping
    public Page<EventReference> findAll(@RequestParam Map<String, String> params, Pageable pageable) {
        return service.findAll(params, pageable);
    }

    @GetMapping("/{eventIDId}/{referenceIDId}")
    public ResponseEntity<EventReference> findById(@PathVariable Integer eventIDId, @PathVariable Integer referenceIDId) {
        EventReferenceKey id = new EventReferenceKey();
        id.setEvent(eventIDId);
        id.setReference(referenceIDId);
        return service.findById(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<EventReference> create(@RequestBody EventReference entity) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(entity));
    }

    @DeleteMapping("/{eventIDId}/{referenceIDId}")
    public ResponseEntity<Void> delete(@PathVariable Integer eventIDId, @PathVariable Integer referenceIDId) {
        EventReferenceKey id = new EventReferenceKey();
        id.setEvent(eventIDId);
        id.setReference(referenceIDId);
        if (service.findById(id).isEmpty()) return ResponseEntity.notFound().build();
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
