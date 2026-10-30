package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DriveApplicationRepository
    extends JpaRepository<DriveApplication, Long> {

    boolean existsByDrive_IdAndStudent_Id(
        Long driveId,
        Long studentId
    );

    Optional<DriveApplication> findByDrive_IdAndStudent_Id(
        Long driveId,
        Long studentId
    );

    Optional<DriveApplication> findByIdAndStudent_Id(
        Long applicationId,
        Long studentId
    );

    @EntityGraph(attributePaths = {"drive", "drive.company"})
    List<DriveApplication> findByStudent_IdOrderByAppliedAtDesc(
        Long studentId
    );

    @EntityGraph(attributePaths = {"drive", "drive.company"})
    List<DriveApplication> findByStudent_IdOrderByAppliedAtDesc(
        Long studentId,
        Pageable pageable
    );

    List<DriveApplication> findByDrive_Id(Long driveId);

    long countByDrive_Id(Long driveId);

    List<DriveApplication> findByDrive_IdAndStatusNot(Long driveId, String status);

    @EntityGraph(attributePaths = {"student", "drive", "drive.company"})
    @Query("""
        select a from DriveApplication a
        left join StudentProfile sp on sp.user = a.student
        left join AcademicRecord ar on ar.studentProfile = sp
        where a.drive.id = :driveId
          and (:status is null or a.status = :status)
          and (:branch is null or sp.branch = :branch)
          and (:search is null or (
              lower(sp.fullName) like lower(concat('%', :search, '%'))
              or lower(sp.rollNumber) like lower(concat('%', :search, '%'))
              or lower(a.student.email) like lower(concat('%', :search, '%'))
          ))
          and (
              :eligibilityReason is null
              or (:eligibilityReason = 'PROFILE_INCOMPLETE' and (
                  sp is null
                  or sp.fullName is null or trim(sp.fullName) = ''
                  or sp.rollNumber is null or trim(sp.rollNumber) = ''
                  or sp.branch is null or trim(sp.branch) = ''
                  or sp.batch is null or trim(sp.batch) = ''
                  or sp.phoneNumber is null or trim(sp.phoneNumber) = ''
              ))
              or (:eligibilityReason = 'ACADEMICS_UNVERIFIED' and (
                  sp is null
                  or ar is null
                  or ar.status != com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
              ))
              or (:eligibilityReason = 'CGPA_LOW' and (
                  :minCgpa is not null
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (ar.cgpa is null or ar.cgpa < :minCgpa)
              ))
              or (:eligibilityReason = 'BACKLOG_LIMIT' and (
                  :maxBacklogs is not null
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (ar.backlogCount is null or ar.backlogCount > :maxBacklogs)
              ))
              or (:eligibilityReason = 'BRANCH_NOT_ALLOWED' and (
                  :hasAllowedBranches = true
                  and (sp is null or sp.branch is null or trim(sp.branch) = '' or lower(trim(sp.branch)) not in :allowedBranches)
              ))
              or (:eligibilityReason = 'BATCH_NOT_ALLOWED' and (
                  :eligibleBatch is not null and trim(:eligibleBatch) != ''
                  and (sp is null or sp.batch is null or trim(sp.batch) = '' or lower(trim(sp.batch)) != lower(trim(:eligibleBatch)))
              ))
              or (:eligibilityReason = 'ELIGIBLE' and (
                  sp is not null
                  and sp.fullName is not null and trim(sp.fullName) != ''
                  and sp.rollNumber is not null and trim(sp.rollNumber) != ''
                  and sp.branch is not null and trim(sp.branch) != ''
                  and sp.batch is not null and trim(sp.batch) != ''
                  and sp.phoneNumber is not null and trim(sp.phoneNumber) != ''
                  and (:hasAllowedBranches = false or (sp.branch is not null and lower(trim(sp.branch)) in :allowedBranches))
                  and (:eligibleBatch is null or trim(:eligibleBatch) = '' or (sp.batch is not null and lower(trim(sp.batch)) = lower(trim(:eligibleBatch))))
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (:minCgpa is null or (ar.cgpa is not null and ar.cgpa >= :minCgpa))
                  and (:maxBacklogs is null or (ar.backlogCount is not null and ar.backlogCount <= :maxBacklogs))
              ))
          )
        order by a.appliedAt desc, a.id desc
        """)
    Page<DriveApplication> findDriveApplicants(
        @Param("driveId") Long driveId,
        @Param("status") String status,
        @Param("branch") String branch,
        @Param("search") String search,
        @Param("eligibilityReason") String eligibilityReason,
        @Param("minCgpa") java.math.BigDecimal minCgpa,
        @Param("maxBacklogs") Integer maxBacklogs,
        @Param("eligibleBatch") String eligibleBatch,
        @Param("allowedBranches") List<String> allowedBranches,
        @Param("hasAllowedBranches") boolean hasAllowedBranches,
        Pageable pageable
    );

    @EntityGraph(attributePaths = {"student", "drive", "drive.company"})
    @Query("""
        select a from DriveApplication a
        left join StudentProfile sp on sp.user = a.student
        left join AcademicRecord ar on ar.studentProfile = sp
        where a.drive.id = :driveId
          and (:status is null or a.status = :status)
          and (:branch is null or sp.branch = :branch)
          and (:search is null or (
              lower(sp.fullName) like lower(concat('%', :search, '%'))
              or lower(sp.rollNumber) like lower(concat('%', :search, '%'))
              or lower(a.student.email) like lower(concat('%', :search, '%'))
          ))
          and (
              :eligibilityReason is null
              or (:eligibilityReason = 'PROFILE_INCOMPLETE' and (
                  sp is null
                  or sp.fullName is null or trim(sp.fullName) = ''
                  or sp.rollNumber is null or trim(sp.rollNumber) = ''
                  or sp.branch is null or trim(sp.branch) = ''
                  or sp.batch is null or trim(sp.batch) = ''
                  or sp.phoneNumber is null or trim(sp.phoneNumber) = ''
              ))
              or (:eligibilityReason = 'ACADEMICS_UNVERIFIED' and (
                  sp is null
                  or ar is null
                  or ar.status != com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
              ))
              or (:eligibilityReason = 'CGPA_LOW' and (
                  :minCgpa is not null
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (ar.cgpa is null or ar.cgpa < :minCgpa)
              ))
              or (:eligibilityReason = 'BACKLOG_LIMIT' and (
                  :maxBacklogs is not null
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (ar.backlogCount is null or ar.backlogCount > :maxBacklogs)
              ))
              or (:eligibilityReason = 'BRANCH_NOT_ALLOWED' and (
                  :hasAllowedBranches = true
                  and (sp is null or sp.branch is null or trim(sp.branch) = '' or lower(trim(sp.branch)) not in :allowedBranches)
              ))
              or (:eligibilityReason = 'BATCH_NOT_ALLOWED' and (
                  :eligibleBatch is not null and trim(:eligibleBatch) != ''
                  and (sp is null or sp.batch is null or trim(sp.batch) = '' or lower(trim(sp.batch)) != lower(trim(:eligibleBatch)))
              ))
              or (:eligibilityReason = 'ELIGIBLE' and (
                  sp is not null
                  and sp.fullName is not null and trim(sp.fullName) != ''
                  and sp.rollNumber is not null and trim(sp.rollNumber) != ''
                  and sp.branch is not null and trim(sp.branch) != ''
                  and sp.batch is not null and trim(sp.batch) != ''
                  and sp.phoneNumber is not null and trim(sp.phoneNumber) != ''
                  and (:hasAllowedBranches = false or (sp.branch is not null and lower(trim(sp.branch)) in :allowedBranches))
                  and (:eligibleBatch is null or trim(:eligibleBatch) = '' or (sp.batch is not null and lower(trim(sp.batch)) = lower(trim(:eligibleBatch))))
                  and ar is not null
                  and ar.status = com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus.VERIFIED
                  and (:minCgpa is null or (ar.cgpa is not null and ar.cgpa >= :minCgpa))
                  and (:maxBacklogs is null or (ar.backlogCount is not null and ar.backlogCount <= :maxBacklogs))
              ))
          )
        order by a.appliedAt desc, a.id desc
        """)
    List<DriveApplication> findAllDriveApplicants(
        @Param("driveId") Long driveId,
        @Param("status") String status,
        @Param("branch") String branch,
        @Param("search") String search,
        @Param("eligibilityReason") String eligibilityReason,
        @Param("minCgpa") java.math.BigDecimal minCgpa,
        @Param("maxBacklogs") Integer maxBacklogs,
        @Param("eligibleBatch") String eligibleBatch,
        @Param("allowedBranches") List<String> allowedBranches,
        @Param("hasAllowedBranches") boolean hasAllowedBranches
    );
}
