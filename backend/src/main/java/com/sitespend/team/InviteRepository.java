package com.sitespend.team;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InviteRepository extends JpaRepository<Invite, Long> {

    Optional<Invite> findByTokenHash(String tokenHash);

    List<Invite> findByCompanyIdAndAcceptedAtIsNullOrderByCreatedAtDesc(Long companyId);

    Optional<Invite> findByIdAndCompanyId(Long id, Long companyId);
}
