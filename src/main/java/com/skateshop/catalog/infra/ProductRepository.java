package com.skateshop.catalog.infra;

import com.skateshop.catalog.domain.Product;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("select p from Product p join fetch p.brand join fetch p.category c left join fetch c.parent where p.slug = :slug")
    Optional<Product> findBySlugWithRefs(String slug);

    @Query("select p from Product p join fetch p.brand join fetch p.category where p.id = :id")
    Optional<Product> findByIdWithRefs(Long id);

    boolean existsBySlug(String slug);

    long countByBrandId(Long brandId);

    long countByCategoryId(Long categoryId);
}
