package com.smartlocalservice.provider.repository;

import com.smartlocalservice.provider.domain.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, String> {

    List<ServiceCategory> findByActiveTrue();
}
