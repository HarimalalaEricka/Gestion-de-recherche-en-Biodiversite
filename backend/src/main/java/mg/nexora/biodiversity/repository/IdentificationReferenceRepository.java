package mg.nexora.biodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mg.nexora.biodiversity.model.IdentificationReference;
import mg.nexora.biodiversity.model.keys.IdentificationReferenceKey;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface IdentificationReferenceRepository extends JpaRepository<IdentificationReference, IdentificationReferenceKey>, JpaSpecificationExecutor<IdentificationReference> {
}
