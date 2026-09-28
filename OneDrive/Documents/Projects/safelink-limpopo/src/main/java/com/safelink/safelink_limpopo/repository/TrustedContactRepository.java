package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.TrustedContact;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrustedContactRepository extends JpaRepository<TrustedContact, Long> {

    List<TrustedContact> findByUserOrderByIdAsc(User user);

    // Always look contacts up TOGETHER with the owner, so one user can never reach another's contact
    Optional<TrustedContact> findByIdAndUser(Long id, User user);

    List<TrustedContact> findByIdInAndUser(Collection<Long> ids, User user);

    long countByUser(User user);

    Optional<TrustedContact> findByRemoveTokenHash(String removeTokenHash);
}
