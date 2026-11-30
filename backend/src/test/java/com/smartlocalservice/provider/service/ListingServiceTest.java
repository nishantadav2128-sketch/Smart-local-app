package com.smartlocalservice.provider.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.provider.domain.PriceUnit;
import com.smartlocalservice.provider.domain.ServiceCategory;
import com.smartlocalservice.provider.domain.ServiceListing;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.dto.ListingRequest;
import com.smartlocalservice.provider.dto.ListingResponse;
import com.smartlocalservice.provider.repository.ServiceCategoryRepository;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ListingServiceTest {

    @Mock private ServiceListingRepository listingRepository;
    @Mock private ServiceProviderRepository providerRepository;
    @Mock private ServiceCategoryRepository categoryRepository;
    @Mock private com.smartlocalservice.booking.repository.BookingRepository bookingRepository;

    @InjectMocks private ListingService listingService;

    private ServiceProvider provider;

    @BeforeEach
    void setUp() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(1L);

        provider = mock(ServiceProvider.class);
        when(provider.getId()).thenReturn(10L);
        when(provider.getUser()).thenReturn(user);
        when(provider.getCategory()).thenReturn("ELECTRICIAN");

        when(providerRepository.findByUserId(1L)).thenReturn(Optional.of(provider));
    }

    private ListingRequest buildRequest() {
        ListingRequest req = new ListingRequest();
        req.setCategory("ELECTRICIAN");
        req.setTitle("Home wiring");
        req.setDescription("Complete wiring service");
        req.setPrice(new BigDecimal("350.00"));
        req.setPriceUnit("PER_VISIT");
        return req;
    }

    private ServiceListing buildListing() {
        ServiceListing listing = mock(ServiceListing.class);
        when(listing.getId()).thenReturn(100L);
        when(listing.getProvider()).thenReturn(provider);
        when(listing.getCategory()).thenReturn("ELECTRICIAN");
        when(listing.getTitle()).thenReturn("Home wiring");
        when(listing.getPrice()).thenReturn(new BigDecimal("350.00"));
        when(listing.getPriceUnit()).thenReturn(PriceUnit.PER_VISIT);
        when(listing.isActive()).thenReturn(true);
        return listing;
    }

    @Test
    void createListing_matchingCategory_succeeds() {
        ServiceCategory cat = mock(ServiceCategory.class);
        when(cat.getDisplayName()).thenReturn("Electrician");
        when(categoryRepository.existsById("ELECTRICIAN")).thenReturn(true);
        when(categoryRepository.findById("ELECTRICIAN")).thenReturn(Optional.of(cat));
        when(listingRepository.save(any(ServiceListing.class))).thenAnswer(inv -> inv.getArgument(0));

        ListingResponse result = listingService.create(1L, buildRequest());

        assertThat(result.category()).isEqualTo("ELECTRICIAN");
        assertThat(result.title()).isEqualTo("Home wiring");
        assertThat(result.price()).isEqualByComparingTo(new BigDecimal("350.00"));
    }

    @Test
    void createListing_categoryMismatch_throws() {
        when(categoryRepository.existsById("PLUMBER")).thenReturn(true);
        ListingRequest req = buildRequest();
        req.setCategory("PLUMBER");

        assertThatThrownBy(() -> listingService.create(1L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("CATEGORY_MISMATCH"));
    }

    @Test
    void createListing_unknownCategory_throws() {
        when(categoryRepository.existsById("UNKNOWN")).thenReturn(false);
        ListingRequest req = buildRequest();
        req.setCategory("UNKNOWN");

        assertThatThrownBy(() -> listingService.create(1L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("INVALID_CATEGORY"));
    }

    @Test
    void updateListing_succeeds() {
        ServiceListing listing = buildListing();
        when(categoryRepository.existsById("ELECTRICIAN")).thenReturn(true);
        ServiceCategory cat = mock(ServiceCategory.class);
        when(cat.getDisplayName()).thenReturn("Electrician");
        when(categoryRepository.findById("ELECTRICIAN")).thenReturn(Optional.of(cat));
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));
        when(listingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ListingRequest req = buildRequest();
        req.setTitle("Updated title");

        listingService.update(1L, 100L, req);

        verify(listing).setTitle("Updated title");
        verify(listingRepository).save(listing);
    }

    @Test
    void updateListing_notOwner_throws() {
        User otherUser = mock(User.class);
        when(otherUser.getId()).thenReturn(2L);

        ServiceProvider otherProvider = mock(ServiceProvider.class);
        when(otherProvider.getId()).thenReturn(99L);
        when(otherProvider.getUser()).thenReturn(otherUser);
        when(otherProvider.getCategory()).thenReturn("ELECTRICIAN");
        when(providerRepository.findByUserId(1L)).thenReturn(Optional.of(otherProvider));

        ServiceListing listing = buildListing();
        when(categoryRepository.existsById("ELECTRICIAN")).thenReturn(true);
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));

        assertThatThrownBy(() -> listingService.update(1L, 100L, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("NOT_OWNER"));
    }

    @Test
    void deactivateListing_noBookings_hardDeletes() {
        ServiceListing listing = buildListing();
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));
        when(bookingRepository.existsByListingId(100L)).thenReturn(false);

        listingService.deactivate(1L, 100L);

        verify(listingRepository).delete(listing);
    }

    @Test
    void deactivateListing_hasBookings_softDeletes() {
        ServiceListing listing = buildListing();
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));
        when(bookingRepository.existsByListingId(100L)).thenReturn(true);
        when(listingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        listingService.deactivate(1L, 100L);

        verify(listing).setActive(false);
        verify(listingRepository).save(listing);
    }

    @Test
    void listByProvider_returnsPage() {
        ServiceListing listing = buildListing();
        Page<ServiceListing> page = new PageImpl<>(List.of(listing));
        when(listingRepository.findByProviderId(10L, PageRequest.of(0, 20,
                Sort.by(Sort.Direction.DESC, "createdAt"))))
                .thenReturn(page);

        ServiceCategory cat = mock(ServiceCategory.class);
        when(cat.getDisplayName()).thenReturn("Electrician");
        when(categoryRepository.findById("ELECTRICIAN")).thenReturn(Optional.of(cat));

        var result = listingService.listByProvider(1L, 0, 20);

        assertThat(result.items()).hasSize(1);
    }
}
