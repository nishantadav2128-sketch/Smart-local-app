package com.smartlocalservice.user.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import com.smartlocalservice.upload.service.FileStorageService;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import com.smartlocalservice.user.dto.ProfileResponse;
import com.smartlocalservice.user.dto.UpdateProfileRequest;
import com.smartlocalservice.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ServiceProviderRepository providerRepository;
    @Mock private ServiceReceiverRepository receiverRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks private ProfileService profileService;

    private User providerUser;
    private User receiverUser;
    private ServiceProvider provider;
    private ServiceReceiver receiver;

    @BeforeEach
    void setUp() {
        providerUser = new User();
        providerUser.setId(1L);
        providerUser.setName("Provider User");
        providerUser.setEmail("provider@test.com");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setStatus(UserStatus.ACTIVE);
        providerUser.setBio("Licensed electrician");
        providerUser.setPhone("1234567890");

        receiverUser = new User();
        receiverUser.setId(2L);
        receiverUser.setName("Receiver User");
        receiverUser.setEmail("receiver@test.com");
        receiverUser.setRole(Role.RECEIVER);
        receiverUser.setStatus(UserStatus.ACTIVE);

        provider = new ServiceProvider();
        provider.setUser(providerUser);
        provider.setCategory("ELECTRICIAN");
        provider.setLatitude(12.9716);
        provider.setLongitude(77.5946);
        provider.setAddress("MG Road");
        provider.setRatingAvg(new BigDecimal("4.5"));
        provider.setRatingCount(12);
        provider.setJobCount(34);
        provider.setPhone("1234567890");

        receiver = new ServiceReceiver();
        receiver.setUser(receiverUser);
        receiver.setServicesReceivedCount(5);
        receiver.setPhone("0987654321");
    }

    @Test
    void getProfile_provider_includesProviderFields() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(providerUser));
        when(providerRepository.findByUserId(1L)).thenReturn(Optional.of(provider));

        ProfileResponse result = profileService.getProfile(1L);

        assertThat(result.name()).isEqualTo("Provider User");
        assertThat(result.email()).isEqualTo("provider@test.com");
        assertThat(result.role()).isEqualTo("PROVIDER");
        assertThat(result.category()).isEqualTo("ELECTRICIAN");
        assertThat(result.latitude()).isEqualTo(12.9716);
        assertThat(result.longitude()).isEqualTo(77.5946);
        assertThat(result.address()).isEqualTo("MG Road");
        assertThat(result.ratingAvg()).isEqualByComparingTo(new BigDecimal("4.5"));
        assertThat(result.ratingCount()).isEqualTo(12);
        assertThat(result.jobCount()).isEqualTo(34);
    }

    @Test
    void getProfile_receiver_includesReceiverFields() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiverUser));
        when(providerRepository.findByUserId(2L)).thenReturn(Optional.empty());
        when(receiverRepository.findByUserId(2L)).thenReturn(Optional.of(receiver));

        ProfileResponse result = profileService.getProfile(2L);

        assertThat(result.name()).isEqualTo("Receiver User");
        assertThat(result.role()).isEqualTo("RECEIVER");
        assertThat(result.servicesReceivedCount()).isEqualTo(5);
        assertThat(result.category()).isNull();
    }

    @Test
    void updateProfile_succeeds() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiverUser));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setName("Updated Name");
        req.setBio("New bio");

        ProfileResponse result = profileService.updateProfile(2L, req);

        assertThat(result.name()).isEqualTo("Updated Name");
        assertThat(result.bio()).isEqualTo("New bio");
    }

    @Test
    void updateProfile_providerUpdatesAddress() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(providerUser));
        when(providerRepository.findByUserId(1L)).thenReturn(Optional.of(provider));
        when(providerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setName("Provider User");
        req.setAddress("New Address");
        req.setLatitude(13.0);
        req.setLongitude(78.0);

        ProfileResponse result = profileService.updateProfile(1L, req);

        assertThat(result.address()).isEqualTo("New Address");
        assertThat(result.latitude()).isEqualTo(13.0);
        assertThat(result.longitude()).isEqualTo(78.0);
    }

    @Test
    void userNotFound_throws() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getProfile(999L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("USER_NOT_FOUND"));
    }
}
