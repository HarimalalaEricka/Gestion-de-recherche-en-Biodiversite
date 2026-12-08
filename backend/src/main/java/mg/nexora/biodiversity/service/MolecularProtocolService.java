package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.MolecularProtocol;
import mg.nexora.biodiversity.repository.MolecularProtocolRepository;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;
@Service
@Transactional
public class MolecularProtocolService {
    private final MolecularProtocolRepository repository;

    public MolecularProtocolService(MolecularProtocolRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<MolecularProtocol> findAll(Map<String, String> params, Pageable pageable) {
        return repository.findAll(FilterSpec.<MolecularProtocol>from(params), pageable);
    }

    @Transactional(readOnly = true)
    public Optional<MolecularProtocol> findById(Integer id) {
        return repository.findById(id);
    }

    public MolecularProtocol save(MolecularProtocol entity) {
        return repository.save(entity);
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
    public Optional<MolecularProtocol> partialUpdate(Integer id, MolecularProtocol entity) {
        return repository.findById(id)
                .map(existing -> {
                    if (entity.getAssayType() != null) existing.setAssayType(entity.getAssayType());
                    if (entity.getMolecularProtocolRemarks() != null) existing.setMolecularProtocolRemarks(entity.getMolecularProtocolRemarks());
                    if (entity.getProtocol() != null) existing.setProtocol(entity.getProtocol());
                    return repository.save(existing);
                });
    }
}
