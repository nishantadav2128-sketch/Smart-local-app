package com.smartlocalservice.provider.repository;

import com.smartlocalservice.provider.domain.ServiceListing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ServiceListingRepository extends JpaRepository<ServiceListing, Long> {

    @EntityGraph(attributePaths = "provider")
    Page<ServiceListing> findByProviderId(Long providerId, Pageable pageable);

    @EntityGraph(attributePaths = "provider")
    List<ServiceListing> findByProviderIdAndCategoryAndActiveTrue(Long providerId, String category);

    long countByProviderIdAndActiveTrue(Long providerId);

    @Modifying
    @Query("update ServiceListing l set l.active = false where l.provider.id = :providerId")
    void deactivateAllByProviderId(@Param("providerId") Long providerId);

    @Query("select l.category as category, count(l.id) as listings from ServiceListing l " +
           "group by l.category order by count(l.id) desc")
    List<CategoryCountProjection> countGroupedByCategory();

    interface CategoryCountProjection {
        String getCategory();

        long getListings();
    }
}
