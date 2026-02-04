package com.eazybytes.eazyschool.repository;

import com.eazybytes.eazyschool.model.CourseMaterial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseMaterialRepository extends JpaRepository<CourseMaterial, Integer> {

    long countByCourse_CourseId(int courseId);

    List<CourseMaterial> findByCourse_CourseIdOrderByMaterialIdDesc(int courseId);
}
