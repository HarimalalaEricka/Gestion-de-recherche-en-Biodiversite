package mg.nexora.biodiversity.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import mg.nexora.biodiversity.model.OccurrenceMaterialEntity;
import mg.nexora.biodiversity.model.keys.OccurrenceMaterialEntityKey;
import mg.nexora.biodiversity.service.OccurrenceMaterialEntityService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/occurrence-material-entitys")
public class OccurrenceMaterialEntityController {
    private final OccurrenceMaterialEntityService service;

    public OccurrenceMaterialEntityController(OccurrenceMaterialEntityService service) {
        this.service = service;
    }

    @GetMapping
    public Page<OccurrenceMaterialEntity> findAll(@RequestParam Map<String, String> params, Pageable pageable) {
        return service.findAll(params, pageable);
    }

    @GetMapping("/{occurrenceIDId}/{materialEntityIDId}")
    public ResponseEntity<OccurrenceMaterialEntity> findById(@PathVariable Integer occurrenceIDId, @PathVariable Integer materialEntityIDId) {
        OccurrenceMaterialEntityKey id = new OccurrenceMaterialEntityKey();
        id.setOccurrence(occurrenceIDId);
        id.setMaterialEntity(materialEntityIDId);
        return service.findById(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<OccurrenceMaterialEntity> create(@RequestBody OccurrenceMaterialEntity entity) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(entity));
    }

    @DeleteMapping("/{occurrenceIDId}/{materialEntityIDId}")
    public ResponseEntity<Void> delete(@PathVariable Integer occurrenceIDId, @PathVariable Integer materialEntityIDId) {
        OccurrenceMaterialEntityKey id = new OccurrenceMaterialEntityKey();
        id.setOccurrence(occurrenceIDId);
        id.setMaterialEntity(materialEntityIDId);
        if (service.findById(id).isEmpty()) return ResponseEntity.notFound().build();
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
