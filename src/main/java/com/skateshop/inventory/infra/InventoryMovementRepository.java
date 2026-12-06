package com.skateshop.inventory.infra;

import com.skateshop.inventory.domain.InventoryMovement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    List<InventoryMovement> findTop50ByVariantIdOrderByCreatedAtDescIdDesc(Long variantId);

    List<InventoryMovement> findByReferenceOrderByIdAsc(String reference);
}
