package com.eazybytes.eazyschool.controller;

import com.eazybytes.eazyschool.model.CourseMaterial;
import com.eazybytes.eazyschool.model.Courses;
import com.eazybytes.eazyschool.model.Person;
import com.eazybytes.eazyschool.repository.CourseMaterialRepository;
import com.eazybytes.eazyschool.repository.CoursesRepository;
import com.eazybytes.eazyschool.repository.PersonRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.nio.charset.StandardCharsets;

import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Slf4j
@Controller
@RequestMapping("/lecturer")
public class LecturerController {

    private static final long MAX_PDF_BYTES = 10L * 1024 * 1024; // 10MB
    private static final long MAX_DOCS_PER_COURSE = 8;

    private final CoursesRepository coursesRepository;
    private final PersonRepository personRepository;
    private final CourseMaterialRepository courseMaterialRepository;

    public LecturerController(CoursesRepository coursesRepository,
                              PersonRepository personRepository,
                              CourseMaterialRepository courseMaterialRepository) {
        this.coursesRepository = coursesRepository;
        this.personRepository = personRepository;
        this.courseMaterialRepository = courseMaterialRepository;
    }

    @GetMapping("/dashboard")
    public ModelAndView dashboard(Authentication authentication) {
        Person lecturer = personRepository.readByEmail(authentication.getName());
        if (lecturer == null) {
            return new ModelAndView("redirect:/login");
        }

        List<Courses> courses = coursesRepository.findByLecturer_PersonIdOrderByName(lecturer.getPersonId());

        ModelAndView mv = new ModelAndView("lecturer_dashboard.html");
        mv.addObject("courses", courses);
        return mv;
    }

    @GetMapping("/course/{courseId}/details")
    public ModelAndView courseDetails(@PathVariable int courseId, Authentication authentication) {
        Courses c = requireOwnCourse(courseId, authentication);

        ModelAndView mv = new ModelAndView("lecturer_course_details.html");
        mv.addObject("course", c);
        return mv;
    }

    @GetMapping("/course/{courseId}")
    public ModelAndView course(@PathVariable int courseId, Authentication authentication) {
        Courses c = requireOwnCourse(courseId, authentication);

        List<CourseMaterial> materials =
                courseMaterialRepository.findByCourse_CourseIdOrderByMaterialIdDesc(courseId);

        ModelAndView mv = new ModelAndView("lecturer_course.html");
        mv.addObject("course", c);
        mv.addObject("materials", materials);
        mv.addObject("materialsCount", materials.size());
        return mv;
    }

    @PostMapping("/course/{courseId}/materials/upload")
    public String uploadMaterial(@PathVariable int courseId,
                                 @RequestParam("file") MultipartFile file,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        Courses c = requireOwnCourse(courseId, authentication);

        if (file == null || file.isEmpty()) {
            redirectAttributes.addFlashAttribute("uploadError", "Ju lutem zgjidhni nje dokument.");
            return "redirect:/lecturer/course/" + courseId;
        }

        if (file.getSize() > MAX_PDF_BYTES) {
            redirectAttributes.addFlashAttribute("uploadError", "Dokumenti eshte me i madh se 10MB.");
            return "redirect:/lecturer/course/" + courseId;
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.equalsIgnoreCase("application/pdf")) {
            redirectAttributes.addFlashAttribute("uploadError", "Lejohen vetem dokumenta PDF.");
            return "redirect:/lecturer/course/" + courseId;
        }

        long count = courseMaterialRepository.countByCourse_CourseId(courseId);
        if (count >= MAX_DOCS_PER_COURSE) {
            redirectAttributes.addFlashAttribute("uploadError", "Maksimumi i dokumenteve per kurs eshte 8.");
            return "redirect:/lecturer/course/" + courseId;
        }

        try {
            CourseMaterial m = new CourseMaterial();
            m.setCourse(c);
            m.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "material.pdf");
            m.setContentType(contentType);
            m.setFileData(file.getBytes());

            courseMaterialRepository.save(m);

            redirectAttributes.addFlashAttribute("uploadSuccess", "Dokumenti u ngarkua me sukses.");
            return "redirect:/lecturer/course/" + courseId;
        } catch (IOException e) {
            log.error("Failed to read uploaded PDF", e);
            redirectAttributes.addFlashAttribute("uploadError", "Gabim gjate leximit te dokumentit.");
            return "redirect:/lecturer/course/" + courseId;
        }
    }

    @PostMapping("/course/{courseId}/materials/{materialId}/delete")
    public String deleteMaterial(@PathVariable int courseId,
                                 @PathVariable int materialId,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        requireOwnCourse(courseId, authentication);

        CourseMaterial m = courseMaterialRepository.findById(materialId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (m.getCourse() == null || m.getCourse().getCourseId() != courseId) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        courseMaterialRepository.delete(m);
        redirectAttributes.addFlashAttribute("uploadSuccess", "Dokumenti u fshi.");
        return "redirect:/lecturer/course/" + courseId;
    }

    @GetMapping("/course/{courseId}/materials/{materialId}/download")
    public ResponseEntity<byte[]> downloadMaterial(@PathVariable int courseId,
                                                   @PathVariable int materialId,
                                                   Authentication authentication) {
        // Ensure lecturer owns the course
        requireOwnCourse(courseId, authentication);

        CourseMaterial m = courseMaterialRepository.findById(materialId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (m.getCourse() == null || m.getCourse().getCourseId() != courseId) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        String fileName = (m.getFileName() != null && !m.getFileName().isBlank())
                ? m.getFileName()
                : "material.pdf";

        String contentType = (m.getContentType() != null && !m.getContentType().isBlank())
                ? m.getContentType()
                : MediaType.APPLICATION_PDF_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + fileName.replace("\"", "") + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate, max-age=0")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(m.getFileData());
    }

    @GetMapping("/course/{courseId}/students")
    public ModelAndView students(@PathVariable int courseId, Authentication authentication) {
        Courses c = requireOwnCourse(courseId, authentication);

        ModelAndView mv = new ModelAndView("course_students.html");
        mv.addObject("courses", c);
        mv.addObject("students", c.getPersons());
        return mv;
    }

    private Courses requireOwnCourse(int courseId, Authentication authentication) {
        Person lecturer = personRepository.readByEmail(authentication.getName());
        if (lecturer == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        Courses c = coursesRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (c.getLecturer() == null || c.getLecturer().getPersonId() != lecturer.getPersonId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return c;
    }
}
