package com.eazybytes.eazyschool.repository;

import com.eazybytes.eazyschool.model.CourseEnrollmentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CourseEnrollmentRequestRepository extends JpaRepository<CourseEnrollmentRequest, Integer> {

    Optional<CourseEnrollmentRequest> findByCourse_CourseIdAndStudent_PersonIdAndRequestType(
            int courseId, int personId, CourseEnrollmentRequest.RequestType requestType
    );

    @Query("""
            select r
            from CourseEnrollmentRequest r
            join fetch r.student
            join fetch r.course
            order by r.requestId desc
           """)
    List<CourseEnrollmentRequest> findAllWithStudentAndCourse();
}
