package com.socialorbit.dto;

import com.socialorbit.entity.SocialAccount;
import java.time.Instant;

public class SocialAccountDto {

    private Long id;
    private String platform;
    private String accountName;
    private String profilePictureUrl;
    private String status;
    private Instant createdAt;

    public SocialAccountDto() {
    }

    public SocialAccountDto(Long id, String platform, String accountName, String profilePictureUrl, String status, Instant createdAt) {
        this.id = id;
        this.platform = platform;
        this.accountName = accountName;
        this.profilePictureUrl = profilePictureUrl;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static SocialAccountDto fromEntity(SocialAccount account) {
        if (account == null) {
            return null;
        }
        return new SocialAccountDto(
            account.getId(),
            account.getPlatform(),
            account.getAccountName(),
            account.getProfilePictureUrl(),
            account.getStatus(),
            account.getCreatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = platform;
    }

    public String getAccountName() {
        return accountName;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    public String getProfilePictureUrl() {
        return profilePictureUrl;
    }

    public void setProfilePictureUrl(String profilePictureUrl) {
        this.profilePictureUrl = profilePictureUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
