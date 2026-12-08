package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.MaterialEntity;
import mg.nexora.biodiversity.repository.MaterialEntityRepository;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class MaterialEntityService extends SecuredService<MaterialEntity> {
    private final MaterialEntityRepository repository;

    public MaterialEntityService(MaterialEntityRepository repository, AccessGuard guard) {
        super(repository, guard, "occurrence_material_entity.occurrence.event.dataset.recherche", "materialEntityID");
        this.repository = repository;
    }

    // @Transactional(readOnly = true)
    // public Optional<MaterialEntity> findById(Integer id) {
    //     return repository.findById(id);
    // }

    public MaterialEntity save(MaterialEntity entity) {
        return repository.save(entity);
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
    public Optional<MaterialEntity> partialUpdate(Integer id, MaterialEntity entity) {
        return repository.findById(id)
                .map(existing -> {
                    if (entity.getInstitutionCode() != null) existing.setInstitutionCode(entity.getInstitutionCode());
                    if (entity.getCollectionCode() != null) existing.setCollectionCode(entity.getCollectionCode());
                    if (entity.getCatalogNumber() != null) existing.setCatalogNumber(entity.getCatalogNumber());
                    if (entity.getPreparations() != null) existing.setPreparations(entity.getPreparations());
                    if (entity.getDisposition() != null) existing.setDisposition(entity.getDisposition());
                    if (entity.getMaterialEntityRemarks() != null) existing.setMaterialEntityRemarks(entity.getMaterialEntityRemarks());
                    if (entity.getMaterialEntityCategory() != null) existing.setMaterialEntityCategory(entity.getMaterialEntityCategory());
                    if (entity.getMaterialEntityType() != null) existing.setMaterialEntityType(entity.getMaterialEntityType());
                    return repository.save(existing);
                });
    }
}
