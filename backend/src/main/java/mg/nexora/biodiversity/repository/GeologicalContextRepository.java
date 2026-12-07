package mg.nexora.biodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mg.nexora.biodiversity.model.GeologicalContext;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface GeologicalContextRepository extends JpaRepository<GeologicalContext, Integer>, JpaSpecificationExecutor<GeologicalContext> {
}
