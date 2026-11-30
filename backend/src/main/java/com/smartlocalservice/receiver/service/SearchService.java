package com.smartlocalservice.receiver.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.location.service.GeoSuggestion;
import com.smartlocalservice.location.service.LocationService;
import com.smartlocalservice.provider.domain.ServiceCategory;
import com.smartlocalservice.provider.domain.ServiceListing;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.receiver.dto.SearchResultDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Category + radius search (lld.md §2.4, §3.5). */
@Service
public class SearchService {

    public static final double DEFAULT_RADIUS_KM = 3.0;

    private final LocationService locationService;
    private final ServiceListingRepository listingRepository;
    private final ServiceCategoryRepository categoryRepository;

    public SearchService(LocationService locationService,
                         ServiceListingRepository listingRepository,
                         ServiceCategoryRepository categoryRepository) {
        this.locationService = locationService;
        this.listingRepository = listingRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchResultDto> search(String category, Double lat, Double lng,
                                                Double radiusKm, int page, int size) {
        if (!categoryRepository.existsById(category)) {
            throw new BusinessException(ErrorCode.INVALID_CATEGORY, "Unknown service category");
        }
        double radius = radiusKm == null ? DEFAULT_RADIUS_KM : radiusKm;
        String displayName = categoryRepository.findById(category)
                .map(ServiceCategory::getDisplayName)
                .orElse(category);

        List<SearchResultDto> items = new ArrayList<>();
        for (GeoSuggestion suggestion : locationService.searchNearby(category, lat, lng, radius)) {
            for (ServiceListing listing : listingRepository
                    .findByProviderIdAndCategoryAndActiveTrue(suggestion.providerId(), category)) {
                items.add(new SearchResultDto(
                        listing.getId(), listing.getTitle(), listing.getPrice(),
                        listing.getPriceUnit().name(),
                        suggestion.providerId(), suggestion.providerName(), suggestion.providerPhotoPath(),
                        suggestion.category(), displayName,
                        suggestion.ratingAvg(), suggestion.ratingCount(), suggestion.jobCount(),
                        Math.round(suggestion.distanceKm() * 10.0) / 10.0,
                        suggestion.latitude(), suggestion.longitude()));
            }
        }

        int from = Math.min(page * size, items.size());
        int to = Math.min(from + size, items.size());
        return PageResponse.of(items.subList(from, to), page, size, items.size());
    }
}
