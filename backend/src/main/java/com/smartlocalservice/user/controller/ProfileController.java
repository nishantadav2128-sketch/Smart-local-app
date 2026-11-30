package com.smartlocalservice.user.controller;

import com.smartlocalservice.common.security.CurrentUser;
import com.smartlocalservice.common.security.UserPrincipal;
import com.smartlocalservice.upload.dto.UploadResultDto;
import com.smartlocalservice.user.dto.ProfileResponse;
import com.smartlocalservice.user.dto.UpdateProfileRequest;
import com.smartlocalservice.user.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** lld.md §3.3 — profile endpoints (any authenticated user). */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(profileService.getProfile(principal.id()));
    }

    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(@CurrentUser UserPrincipal principal,
                                                         @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(profileService.updateProfile(principal.id(), request));
    }

    @PostMapping("/photo")
    public ResponseEntity<UploadResultDto> uploadPhoto(@CurrentUser UserPrincipal principal,
                                                       @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(profileService.updatePhoto(principal.id(), file));
    }
}
