package com.smartlocalservice.common.config;

import com.smartlocalservice.provider.domain.ServiceCategory;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class DataSeeder implements CommandLineRunner {

    private final ServiceCategoryRepository categoryRepository;

    public DataSeeder(ServiceCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(String... args) {
        Map.of(
                "ELECTRICIAN", "Electrician",
                "MECHANIC", "Mechanic",
                "PLUMBER", "Plumber",
                "LPG_GAS", "LPG Gas Service",
                "MAID", "Maid Service",
                "GROOMING", "Grooming Service"
        ).forEach((code, displayName) -> {
            if (!categoryRepository.existsById(code)) {
                ServiceCategory cat = new ServiceCategory();
                cat.setCode(code);
                cat.setDisplayName(displayName);
                categoryRepository.save(cat);
            }
        });
    }
}
