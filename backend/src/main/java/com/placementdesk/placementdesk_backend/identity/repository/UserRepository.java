package com.placementdesk.placementdesk_backend.identity.repository;

import com.placementdesk.placementdesk_backend.identity.dto.StudentAccountSummary;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u join fetch u.role where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    boolean existsByEmail(String email);

    @Query("""
        select new com.placementdesk.placementdesk_backend.identity.dto.StudentAccountSummary(
            u.id,
            u.email,
            p.fullName,
            p.rollNumber,
            p.branch,
            p.batch,
            u.accountState,
            u.createdAt
        )
        from User u
        join StudentProfile p on p.user = u
        where u.role.name = :roleName
          and (:accountState is null or u.accountState = :accountState)
        order by u.createdAt desc, u.id desc
        """)
    Page<StudentAccountSummary> findStudentSummaries(
        @Param("roleName") String roleName,
        @Param("accountState") String accountState,
        Pageable pageable
    );

    @Query("""
        select new com.placementdesk.placementdesk_backend.identity.dto.StudentAccountSummary(
            u.id,
            u.email,
            p.fullName,
            p.rollNumber,
            p.branch,
            p.batch,
            u.accountState,
            u.createdAt
        )
        from User u
        join StudentProfile p on p.user = u
        where u.id = :studentId
          and u.role.name = :roleName
        """)
    Optional<StudentAccountSummary> findStudentSummaryById(
        @Param("studentId") Long studentId,
        @Param("roleName") String roleName
    );

    long countByRole_NameAndAccountState(String roleName, String accountState);
}
