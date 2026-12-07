package mg.nexora.biodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mg.nexora.biodiversity.model.NucleotideSequence;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
public interface NucleotideSequenceRepository extends JpaRepository<NucleotideSequence, Integer>, JpaSpecificationExecutor<NucleotideSequence> {
}
