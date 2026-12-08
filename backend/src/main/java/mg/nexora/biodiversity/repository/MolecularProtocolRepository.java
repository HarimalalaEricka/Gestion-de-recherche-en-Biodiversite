package mg.nexora.biodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mg.nexora.biodiversity.model.MolecularProtocol;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MolecularProtocolRepository extends JpaRepository<MolecularProtocol, Integer>, JpaSpecificationExecutor<MolecularProtocol> {
}
