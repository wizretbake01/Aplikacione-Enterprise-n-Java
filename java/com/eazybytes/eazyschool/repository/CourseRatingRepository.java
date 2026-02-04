package com.eazybytes.eazyschool.repository;

import com.eazybytes.eazyschool.model.CourseRating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CourseRatingRepository extends JpaRepository<CourseRating, Integer> {

    @Query("""
            select cr.course.courseId, avg(cr.ratingValue)
            from CourseRating cr
            group by cr.course.courseId
           """)
    List<Object[]> findAverageRatingPerCourse();

    Optional<CourseRating> findByCourse_CourseIdAndStudent_PersonId(int courseId, int personId);
}
