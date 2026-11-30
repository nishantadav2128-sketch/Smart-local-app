package com.smartlocalservice.provider.service;

import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.provider.domain.ServiceCategory;
import com.smartlocalservice.provider.domain.ServiceListing;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.dto.ListingRequest;
import com.smartlocalservice.provider.dto.ListingResponse;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Listing CRUD with the provider-specialization rule (lld.md §3.4, §11.8):
 * a listing's category must equal the provider's registered category.
 */
@Service
public class ListingService {

    private final ServiceListingRepository listingRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final BookingRepository bookingRepository;

    public ListingService(ServiceListingRepository listingRepository,
                          ServiceProviderRepository providerRepository,
                          ServiceCategoryRepository categoryRepository,
                          BookingRepository bookingRepository) {
        this.listingRepository = listingRepository;
        this.providerRepository = providerRepository;
        this.categoryRepository = categoryRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional
    public ListingResponse create(Long providerUserId, ListingRequest request) {
        ServiceProvider provider = requireProvider(providerUserId);
        validateCategory(request.getCategory(), provider);
        ServiceListing listing = listing(provider, request);
        apply(listing, request);
        return toDto(listingRepository.save(listing));
    }

    @Transactional
    public ListingResponse update(Long providerUserId, Long listingId, ListingRequest request) {
        ServiceProvider provider = requireProvider(providerUserId);
        ServiceListing listing = requireListing(listingId);
        requireOwner(provider, listing);
        validateCategory(request.getCategory(), provider);
        apply(listing, request);
        return toDto(listingRepository.save(listing));
    }

    /** Delete listing. Hard-delete if no bookings exist, otherwise soft-delete. */
    @Transactional
    public void deactivate(Long providerUserId, Long listingId) {
        ServiceProvider provider = requireProvider(providerUserId);
        ServiceListing listing = requireListing(listingId);
        requireOwner(provider, listing);
        if (bookingRepository.existsByListingId(listingId)) {
            listing.setActive(false);
            listingRepository.save(listing);
        } else {
            listingRepository.delete(listing);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingResponse> listByProvider(Long providerUserId, int page, int size) {
        ServiceProvider provider = requireProvider(providerUserId);
        Page<ListingResponse> result = listingRepository
                .findByProviderId(provider.getId(), PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(this::toDto);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ServiceListing getListingEntity(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND, "Listing not found"));
    }

    private ServiceListing listing(ServiceProvider provider, ListingRequest request) {
        ServiceListing listing = new ServiceListing();
        listing.setProvider(provider);
        return listing;
    }

    private void apply(ServiceListing listing, ListingRequest request) {
        listing.setCategory(request.getCategory());
        listing.setTitle(request.getTitle());
        listing.setDescription(request.getDescription());
        listing.setPrice(request.getPrice());
        listing.setPriceUnit(com.smartlocalservice.provider.domain.PriceUnit.valueOf(request.getPriceUnit()));
    }

    private void validateCategory(String category, ServiceProvider provider) {
        if (!categoryRepository.existsById(category)) {
            throw new BusinessException(ErrorCode.INVALID_CATEGORY, "Unknown service category");
        }
        if (!provider.getCategory().equals(category)) {
            throw new BusinessException(ErrorCode.CATEGORY_MISMATCH,
                    "Listings can only be created in your registered category (" + provider.getCategory() + ")");
        }
    }

    private ServiceProvider requireProvider(Long userId) {
        return providerRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROVIDER_NOT_FOUND, "Provider profile not found"));
    }

    private ServiceListing requireListing(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND, "Listing not found"));
    }

    private void requireOwner(ServiceProvider provider, ServiceListing listing) {
        if (!listing.getProvider().getId().equals(provider.getId())) {
            throw new BusinessException(ErrorCode.NOT_OWNER, "You do not own this listing");
        }
    }

    private ListingResponse toDto(ServiceListing listing) {
        String displayName = categoryRepository.findById(listing.getCategory())
                .map(ServiceCategory::getDisplayName)
                .orElse(listing.getCategory());
        return new ListingResponse(listing.getId(), listing.getCategory(), displayName,
                listing.getTitle(), listing.getDescription(), listing.getPrice(),
                listing.getPriceUnit().name(), listing.isActive(), listing.getCreatedAt());
    }
}
