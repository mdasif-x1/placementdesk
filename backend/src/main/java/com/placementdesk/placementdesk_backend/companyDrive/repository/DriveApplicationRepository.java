package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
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

    Optional<DriveApplication> findByIdAndStudent_Id(
        Long applicationId,
        Long studentId
    );

    @EntityGraph(attributePaths = {"drive", "drive.company"})
    List<DriveApplication> findByStudent_IdOrderByAppliedAtDesc(
        Long studentId
    );

    @EntityGraph(attributePaths = {"student", "drive", "drive.company"})
    @Query("""
        select a from DriveApplication a
        where a.drive.id = :driveId
          and (:status is null or a.status = :status)
          and (:branch is null or a.student.id in (
              select sp.user.id from StudentProfile sp
              where sp.branch = :branch
          ))
          and (:search is null or a.student.id in (
              select sp2.user.id from StudentProfile sp2
              where lower(sp2.fullName) like lower(concat('%', :search, '%'))
                 or lower(sp2.rollNumber) like lower(concat('%', :search, '%'))
                 or lower(sp2.user.email) like lower(concat('%', :search, '%'))
          ))
        order by a.appliedAt desc, a.id desc
        """)
    Page<DriveApplication> findDriveApplicants(
        @Param("driveId") Long driveId,
        @Param("status") String status,
        @Param("branch") String branch,
        @Param("search") String search,
        Pageable pageable
    );

    @EntityGraph(attributePaths = {"student", "drive", "drive.company"})
    @Query("""
        select a from DriveApplication a
        where a.drive.id = :driveId
          and (:status is null or a.status = :status)
          and (:branch is null or a.student.id in (
              select sp.user.id from StudentProfile sp
              where sp.branch = :branch
          ))
          and (:search is null or a.student.id in (
              select sp2.user.id from StudentProfile sp2
              where lower(sp2.fullName) like lower(concat('%', :search, '%'))
                 or lower(sp2.rollNumber) like lower(concat('%', :search, '%'))
                 or lower(sp2.user.email) like lower(concat('%', :search, '%'))
          ))
        order by a.appliedAt desc, a.id desc
        """)
    List<DriveApplication> findAllDriveApplicants(
        @Param("driveId") Long driveId,
        @Param("status") String status,
        @Param("branch") String branch,
        @Param("search") String search
    );
}
