package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.OccurrenceMaterialEntity;
import mg.nexora.biodiversity.repository.OccurrenceMaterialEntityRepository;
import mg.nexora.biodiversity.model.keys.*;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class OccurrenceMaterialEntityService extends SecuredService<OccurrenceMaterialEntity> {
    private final OccurrenceMaterialEntityRepository repository;

    public OccurrenceMaterialEntityService(OccurrenceMaterialEntityRepository repository, AccessGuard guard) {
        super(repository, guard, "occurrence.event.dataset.recherche", "occurrenceID");
        this.repository = repository;
    }

    // @Transactional(readOnly = true)
    // public List<OccurrenceMaterialEntity> findAll() {
    //     return repository.findAll();
    // }

    @Transactional(readOnly = true)
    public Optional<OccurrenceMaterialEntity> findById(OccurrenceMaterialEntityKey id) {
        return repository.findById(id);
    }

    public OccurrenceMaterialEntity save(OccurrenceMaterialEntity entity) {
        return repository.save(entity);
    }

    public void deleteById(OccurrenceMaterialEntityKey id) {
        repository.deleteById(id);
    }
}
