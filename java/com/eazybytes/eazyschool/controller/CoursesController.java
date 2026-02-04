package com.eazybytes.eazyschool.controller;

import com.eazybytes.eazyschool.model.Courses;
import com.eazybytes.eazyschool.repository.CourseMaterialRepository;
import com.eazybytes.eazyschool.repository.CourseRatingRepository;
import com.eazybytes.eazyschool.repository.CoursesRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class CoursesController {

    private final CoursesRepository coursesRepository;
    private final CourseRatingRepository courseRatingRepository;
    private final CourseMaterialRepository courseMaterialRepository;

    public CoursesController(CoursesRepository coursesRepository,
                             CourseRatingRepository courseRatingRepository,
                             CourseMaterialRepository courseMaterialRepository) {
        this.coursesRepository = coursesRepository;
        this.courseRatingRepository = courseRatingRepository;
        this.courseMaterialRepository = courseMaterialRepository;
    }

    @GetMapping("/courses")
    public String courses(Model model) {
        List<Courses> courses = coursesRepository.findAll(Sort.by("name").ascending());

        Map<Integer, Double> avgRatings = new HashMap<>();
        for (Object[] row : courseRatingRepository.findAverageRatingPerCourse()) {
            Integer courseId = (Integer) row[0];
            Number avgNumber = (Number) row[1];
            Double avg = (avgNumber != null) ? avgNumber.doubleValue() : null;
            if (avg != null) {
                avgRatings.put(courseId, avg);
            }
        }

        Map<Integer, Long> lessonsCount = new HashMap<>();
        for (Courses c : courses) {
            lessonsCount.put(c.getCourseId(), courseMaterialRepository.countByCourse_CourseId(c.getCourseId()));
        }

        model.addAttribute("courses", courses);
        model.addAttribute("avgRatings", avgRatings);
        model.addAttribute("lessonsCount", lessonsCount);
        return "courses.html";
    }

    // ... existing code ...

    @GetMapping("/courses/{courseId}")
    public String courseDetailsRouter(@PathVariable int courseId,
                                      Model model,
                                      Authentication authentication) {

        Courses course = coursesRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (authentication != null) {
            boolean isStudent = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch(a -> a.equals("ROLE_STUDENT"));
            if (isStudent) {
                return "redirect:/student/courses/" + courseId;
            }
        }

        model.addAttribute("course", course);
        model.addAttribute("isEnrolled", false);
        model.addAttribute("enrollRequestSent", false);
        model.addAttribute("unenrollRequestSent", false);
        model.addAttribute("materials", List.of());
        model.addAttribute("myRating", null);

        return "course_details.html";
    }

    @GetMapping("/course-image/{courseId}")
    public ResponseEntity<byte[]> courseImage(@PathVariable int courseId) throws IOException {
        Courses course = coursesRepository.findById(courseId).orElse(null);

        if (course != null && course.getImage() != null && course.getImage().length > 0) {
            String ct = course.getImageContentType();
            MediaType mt = (ct != null && !ct.isBlank()) ? MediaType.parseMediaType(ct) : MediaType.IMAGE_JPEG;
            return ResponseEntity.ok()
                    .contentType(mt)
                    .header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                    .header("Pragma", "no-cache")
                    .body(course.getImage());
        }

        ClassPathResource fallback = new ClassPathResource("static/assets/images/c1.jpg");
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .body(StreamUtils.copyToByteArray(fallback.getInputStream()));
    }
}
