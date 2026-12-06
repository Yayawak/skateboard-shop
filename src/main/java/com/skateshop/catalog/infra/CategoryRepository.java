package com.skateshop.catalog.infra;

import com.skateshop.catalog.domain.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findBySlug(String slug);

    boolean existsBySlug(String slug);

    @Query("select c from Category c left join fetch c.parent order by c.sortOrder, c.name")
    List<Category> findAllOrdered();
}
