package mg.nexora.biodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mg.nexora.biodiversity.model.NucleotideAnalysis;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NucleotideAnalysisRepository extends JpaRepository<NucleotideAnalysis, Integer>, JpaSpecificationExecutor<NucleotideAnalysis> {
}
