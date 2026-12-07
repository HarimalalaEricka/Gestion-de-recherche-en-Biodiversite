package mg.nexora.biodiversity.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import mg.nexora.biodiversity.model.NucleotideSequence;
import mg.nexora.biodiversity.repository.NucleotideSequenceRepository;
import mg.nexora.biodiversity.util.FilterSpec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class NucleotideSequenceService {
    private final NucleotideSequenceRepository repository;

    public NucleotideSequenceService(NucleotideSequenceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<NucleotideSequence> findAll(Map<String, String> params, Pageable pageable) {
        return repository.findAll(FilterSpec.<NucleotideSequence>from(params), pageable);
    }

    @Transactional(readOnly = true)
    public Optional<NucleotideSequence> findById(Integer id) {
        return repository.findById(id);
    }

    public NucleotideSequence save(NucleotideSequence entity) {
        return repository.save(entity);
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
    public Optional<NucleotideSequence> partialUpdate(Integer id, NucleotideSequence entity) {
        return repository.findById(id)
                .map(existing -> {
                    if (entity.getSequence() != null) existing.setSequence(entity.getSequence());
                    if (entity.getNucleotideSequenceRemarks() != null) existing.setNucleotideSequenceRemarks(entity.getNucleotideSequenceRemarks());
                    return repository.save(existing);
                });
    }
}
