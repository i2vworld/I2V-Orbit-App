package com.attendance.management.repository;

import com.attendance.management.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BrandRepository extends JpaRepository<Brand, String> {

    /** Active product categories from the dbo.ProductCategory master. */
    @Query(value = """
            SELECT ProductCategoryName
            FROM dbo.ProductCategory
            WHERE LOWER(LTRIM(RTRIM(IsActive))) IN ('1', 'true')
            """, nativeQuery = true)
    List<String> findActiveProductCategoryNames();
}
