package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.EventReference;
import mg.nexora.biodiversity.repository.EventReferenceRepository;
import mg.nexora.biodiversity.model.keys.*;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class EventReferenceService extends SecuredService<EventReference> {
    private final EventReferenceRepository repository;

    public EventReferenceService(EventReferenceRepository repository, AccessGuard guard) {
        super(repository, guard, "event.dataset.recherche");
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<EventReference> findById(EventReferenceKey id) {
        return repository.findById(id);
    }

    public EventReference save(EventReference entity) {
        return repository.save(entity);
    }

    public void deleteById(EventReferenceKey id) {
        repository.deleteById(id);
    }
}
