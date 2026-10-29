
package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface DriveDraftRepository
    extends JpaRepository<DriveDraft, Long> {

    @EntityGraph(attributePaths = "company")
    Optional<DriveDraft> findByIdAndStatus(Long id, String status);

    @EntityGraph(attributePaths = "company")
    @Query("""
        select d
        from DriveDraft d
        where d.status = 'DRAFT'
          and (:companyId is null or d.company.id = :companyId)
          and (
              :search is null
              or lower(d.title) like lower(concat('%', :search, '%'))
              or lower(d.role) like lower(concat('%', :search, '%'))
              or lower(d.company.name) like lower(concat('%', :search, '%'))
          )
        order by d.updatedAt desc, d.id desc
        """)
    Page<DriveDraft> findDrafts(
        @Param("companyId") Long companyId,
        @Param("search") String search,
        Pageable pageable
    );

    @EntityGraph(attributePaths = "company")
    @Query("""
        select d
        from DriveDraft d
        where d.status <> 'DRAFT'
          and (:status is null or d.status = :status)
          and (
              :search is null
              or lower(d.title) like lower(concat('%', :search, '%'))
              or lower(d.role) like lower(concat('%', :search, '%'))
              or lower(d.company.name) like lower(concat('%', :search, '%'))
          )
        order by d.updatedAt desc, d.id desc
        """)
    Page<DriveDraft> findLifecycleDrives(
        @Param("status") String status,
        @Param("search") String search,
        Pageable pageable
    );

    @EntityGraph(attributePaths = "company")
    @Query("""
        select d
        from DriveDraft d
        where d.status <> 'DRAFT'
          and (:status is null or d.status = :status)
          and (
              :search is null
              or lower(d.title) like lower(concat('%', :search, '%'))
              or lower(d.role) like lower(concat('%', :search, '%'))
              or lower(d.company.name) like lower(concat('%', :search, '%'))
          )
          and (
              :batch is null
              or d.eligibleBatch is null
              or lower(d.eligibleBatch) = lower(:batch)
          )
          and (
              :branch is null
              or d.eligibleBranches is null
              or lower(d.eligibleBranches) = lower(:branch)
              or lower(d.eligibleBranches) like lower(concat(:branch, '\n%'))
              or lower(d.eligibleBranches) like lower(concat('%\n', :branch, '\n%'))
              or lower(d.eligibleBranches) like lower(concat('%\n', :branch))
          )
        order by d.applicationDeadline asc, d.id desc
        """)
    Page<DriveDraft> findStudentVisibleDrives(
        @Param("status") String status,
        @Param("search") String search,
        @Param("branch") String branch,
        @Param("batch") String batch,
        Pageable pageable
    );

    long countByStatus(String status);

    long countByStatusAndApplicationDeadlineAfter(String status, LocalDateTime threshold);

    long countByStatusAndApplicationDeadlineBetween(String status, LocalDateTime start, LocalDateTime end);
}
