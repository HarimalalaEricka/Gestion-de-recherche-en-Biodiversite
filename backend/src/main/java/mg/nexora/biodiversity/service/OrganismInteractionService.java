package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.OrganismInteraction;
import mg.nexora.biodiversity.repository.OrganismInteractionRepository;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class OrganismInteractionService extends SecuredService<OrganismInteraction> {
    private final OrganismInteractionRepository repository;

    public OrganismInteractionService(OrganismInteractionRepository repository, AccessGuard guard) {
        super(repository, guard, "occurrence.event.dataset.recherche", "organismInteractionID");
        this.repository = repository;
    }

    // @Transactional(readOnly = true)
    // public Optional<OrganismInteraction> findById(Integer id) {
    //     return repository.findById(id);
    // }

    public OrganismInteraction save(OrganismInteraction entity) {
        return repository.save(entity);
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
    public Optional<OrganismInteraction> partialUpdate(Integer id, OrganismInteraction entity) {
        return repository.findById(id)
                .map(existing -> {
                    if (entity.getOrganismInteractionDescription() != null) existing.setOrganismInteractionDescription(entity.getOrganismInteractionDescription());
                    if (entity.getOccurrence() != null) existing.setOccurrence(entity.getOccurrence());
                    if (entity.getOccurrenceID1() != null) existing.setOccurrenceID1(entity.getOccurrenceID1());
                    if (entity.getEvent() != null) existing.setEvent(entity.getEvent());
                    if (entity.getOrganismInteractionType() != null) existing.setOrganismInteractionType(entity.getOrganismInteractionType());
                    return repository.save(existing);
                });
    }
}
