package com.eazybytes.eazyschool.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "course_rating",
        uniqueConstraints = {
                @UniqueConstraint(name = "UK_course_rating_course_student", columnNames = {"course_id", "student_id"})
        }
)
public class CourseRating extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_id")
    private Integer ratingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", referencedColumnName = "courseId", nullable = false)
    private Courses course;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", referencedColumnName = "personId", nullable = false)
    private Person student;

    @Min(1)
    @Max(5)
    @Column(name = "rating_value", nullable = false)
    private Integer ratingValue;
}
