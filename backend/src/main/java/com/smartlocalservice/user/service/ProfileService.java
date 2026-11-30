package com.smartlocalservice.user.service;

import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import com.smartlocalservice.upload.dto.UploadResultDto;
import com.smartlocalservice.upload.service.FileStorageService;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.dto.ProfileResponse;
import com.smartlocalservice.user.dto.UpdateProfileRequest;
import com.smartlocalservice.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceReceiverRepository receiverRepository;
    private final FileStorageService fileStorageService;

    public ProfileService(UserRepository userRepository,
                          ServiceProviderRepository providerRepository,
                          ServiceReceiverRepository receiverRepository,
                          FileStorageService fileStorageService) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.receiverRepository = receiverRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Long userId) {
        User user = requireUser(userId);
        return toResponse(user);
    }

    @Transactional
    public ProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = requireUser(userId);
        user.setName(request.getName());
        user.setBio(request.getBio());

        if (user.getRole() == Role.PROVIDER) {
            ServiceProvider provider = providerRepository.findByUserId(userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PROVIDER_NOT_FOUND, "Provider profile missing"));
            if (request.getAddress() != null) {
                provider.setAddress(request.getAddress());
            }
            if (request.getPhone() != null) {
                provider.setPhone(request.getPhone());
            }
            if (request.getLatitude() != null) {
                provider.setLatitude(request.getLatitude());
            }
            if (request.getLongitude() != null) {
                provider.setLongitude(request.getLongitude());
            }
            providerRepository.save(provider);
        } else if (user.getRole() == Role.RECEIVER) {
            ServiceReceiver receiver = receiverRepository.findByUserId(userId).orElse(null);
            if (receiver != null && request.getPhone() != null) {
                receiver.setPhone(request.getPhone());
                receiverRepository.save(receiver);
            }
        }
        userRepository.save(user);
        return toResponse(user);
    }

    @Transactional
    public UploadResultDto updatePhoto(Long userId, MultipartFile file) {
        User user = requireUser(userId);
        String photoPath = fileStorageService.storeProfilePhoto(user, file);
        user.setPhotoPath(photoPath);
        userRepository.save(user);
        return new UploadResultDto(photoPath, "Profile photo updated");
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "User not found"));
    }

    private ProfileResponse toResponse(User user) {
        String category = null;
        Double latitude = null;
        Double longitude = null;
        String address = null;
        var ratingAvg = new java.math.BigDecimal("0.0");
        Integer ratingCount = 0;
        Integer jobCount = 0;
        Integer servicesReceivedCount = null;
        String phone = null;

        if (user.getRole() == Role.PROVIDER) {
            ServiceProvider provider = providerRepository.findByUserId(user.getId()).orElse(null);
            if (provider != null) {
                category = provider.getCategory();
                latitude = provider.getLatitude();
                longitude = provider.getLongitude();
                address = provider.getAddress();
                ratingAvg = provider.getRatingAvg();
                ratingCount = provider.getRatingCount();
                jobCount = provider.getJobCount();
                phone = provider.getPhone();
            }
        } else if (user.getRole() == Role.RECEIVER) {
            ServiceReceiver receiver = receiverRepository.findByUserId(user.getId()).orElse(null);
            if (receiver != null) {
                servicesReceivedCount = receiver.getServicesReceivedCount();
                phone = receiver.getPhone();
            }
        }

        return new ProfileResponse(user.getId(), user.getName(), user.getEmail(),
                user.getRole().name(), user.getStatus().name(), user.getBio(), user.getPhotoPath(),
                category, latitude, longitude, address, ratingAvg, ratingCount, jobCount, servicesReceivedCount, phone);
    }
}
