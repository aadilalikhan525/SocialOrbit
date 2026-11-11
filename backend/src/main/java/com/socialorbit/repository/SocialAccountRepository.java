package com.socialorbit.repository;

import com.socialorbit.entity.SocialAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {
    List<SocialAccount> findByUserId(Long userId);
    Optional<SocialAccount> findByUserIdAndPlatformAndPlatformUserId(Long userId, String platform, String platformUserId);
    Optional<SocialAccount> findByIdAndUserId(Long id, Long userId);
    Optional<SocialAccount> findByUserIdAndZernioAccountId(Long userId, String zernioAccountId);
    long countByUserId(Long userId);
}
