package com.eazybytes.eazyschool.controller;

import com.eazybytes.eazyschool.constants.EazySchoolConstants;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

import com.eazybytes.eazyschool.model.*;
import com.eazybytes.eazyschool.repository.CourseEnrollmentRequestRepository;
import com.eazybytes.eazyschool.repository.CoursesRepository;
import com.eazybytes.eazyschool.repository.EazyClassRepository;
import com.eazybytes.eazyschool.repository.PersonRepository;
import com.eazybytes.eazyschool.service.PersonService;
import jakarta.servlet.http.HttpSession;

import java.util.HashSet;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;

@Slf4j
@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private EazyClassRepository eazyClassRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private CoursesRepository coursesRepository;

    @Autowired
    private PersonService personService;

    @Autowired
    private CourseEnrollmentRequestRepository courseEnrollmentRequestRepository;

    @GetMapping("/createLecturer")
    public ModelAndView createLecturerPage() {
        ModelAndView mv = new ModelAndView("create_lecturer.html");
        mv.addObject("person", new Person());
        return mv;
    }

    @PostMapping("/createLecturer")
    public ModelAndView createLecturer(@ModelAttribute("person") Person person,
                                       RedirectAttributes redirectAttributes) {

        if (person == null || person.getEmail() == null || person.getEmail().isBlank()
                || person.getName() == null || person.getName().isBlank()
                || person.getMobileNumber() == null || person.getMobileNumber().isBlank()
                || person.getPwd() == null || person.getPwd().isBlank()) {
            redirectAttributes.addFlashAttribute("createError", "Please fill all fields.");
            return new ModelAndView("redirect:/admin/assignLecturer");
        }

        Person existing = personRepository.readByEmailIgnoreCase(person.getEmail().trim());
        if (existing != null && existing.getPersonId() > 0) {
            redirectAttributes.addFlashAttribute("createError", "Email already exists.");
            return new ModelAndView("redirect:/admin/assignLecturer");
        }

        boolean ok = personService.createNewLecturer(person);
        if (ok) {
            redirectAttributes.addFlashAttribute("createSuccess", "Lecturer created successfully.");
        } else {
            redirectAttributes.addFlashAttribute("createError", "Could not create lecturer. Please try again.");
        }

        return new ModelAndView("redirect:/admin/assignLecturer");
    }

    @GetMapping("/assignLecturer")
    public ModelAndView assignLecturerPage() {
        List<Courses> courses = coursesRepository.findAll(Sort.by("name").ascending());
        List<Person> lecturers =
                personRepository.findByRoles_RoleNameOrderByName(EazySchoolConstants.LECTURER_ROLE);

        ModelAndView mv = new ModelAndView("assign_lecturer.html");
        mv.addObject("courses", courses);
        mv.addObject("lecturers", lecturers);
        mv.addObject("person", new Person());
        return mv;
    }

    @PostMapping("/assignLecturer")
    public String assignLecturerToCourse(@RequestParam int courseId,
                                         @RequestParam(required = false) Integer lecturerId,
                                         RedirectAttributes redirectAttributes) {

        Courses course = coursesRepository.findById(courseId).orElse(null);
        if (course == null) {
            redirectAttributes.addFlashAttribute("assignError", "Course not found.");
            return "redirect:/admin/assignLecturer";
        }

        if (lecturerId == null) {
            redirectAttributes.addFlashAttribute("assignError", "Please select a lecturer.");
            return "redirect:/admin/assignLecturer";
        }

        // Unassign
        if (lecturerId == 0) {
            course.setLecturer(null);
            coursesRepository.save(course);
            redirectAttributes.addFlashAttribute("assignSuccess", "Lecturer unassigned successfully.");
            return "redirect:/admin/assignLecturer";
        }

        // Assign
        Person lecturer = personRepository.findById(lecturerId).orElse(null);
        if (lecturer == null || lecturer.getRoles() == null
                || !EazySchoolConstants.LECTURER_ROLE.equalsIgnoreCase(lecturer.getRoles().getRoleName())) {
            redirectAttributes.addFlashAttribute("assignError", "Selected person is not a lecturer.");
            return "redirect:/admin/assignLecturer";
        }

        course.setLecturer(lecturer);
        coursesRepository.save(course);
        redirectAttributes.addFlashAttribute("assignSuccess", "Lecturer assigned successfully.");
        return "redirect:/admin/assignLecturer";
    }

    @GetMapping("/displayClasses")
    public ModelAndView displayClasses(@RequestParam(required = false) String error) {
        List<EazyClass> eazyClasses = eazyClassRepository.findAll();
        ModelAndView mv = new ModelAndView("classes.html");
        mv.addObject("eazyClasses", eazyClasses);
        mv.addObject("eazyClass", new EazyClass());
        if (error != null) {
            mv.addObject("errorMessage", "Something went wrong. Please try again.");
        }
        return mv;
    }

    @GetMapping("/deleteClass")
    @Transactional
    public ModelAndView deleteClass(@RequestParam int id) {
        Optional<EazyClass> eazyClassOpt = eazyClassRepository.findById(id);
        if (eazyClassOpt.isEmpty()) {
            return new ModelAndView("redirect:/admin/displayClasses?error=true");
        }

        EazyClass eazyClass = eazyClassOpt.get();

        if (eazyClass.getPersons() != null) {
            for (Person person : eazyClass.getPersons()) {
                person.setEazyClass(null);
                personRepository.save(person);
            }
            eazyClass.getPersons().clear();
        }

        eazyClassRepository.delete(eazyClass);
        return new ModelAndView("redirect:/admin/displayClasses");
    }

    @GetMapping("/displayCourses")
    public ModelAndView displayCourses(@RequestParam(required = false) String error) {
        List<Courses> courses = coursesRepository.findAll(Sort.by("name").descending());
        ModelAndView mv = new ModelAndView("courses_secure.html");
        mv.addObject("courses", courses);
        mv.addObject("course", new Courses());
        if (error != null) {
            mv.addObject("errorMessage", "Invalid course data! Please check the fields and try again.");
        }
        return mv;
    }

    @GetMapping("/requests")
    public String displayRequests(Model model) {
        List<CourseEnrollmentRequest> requests = courseEnrollmentRequestRepository.findAllWithStudentAndCourse();
        model.addAttribute("requests", requests);
        return "requests.html";
    }

    @PostMapping("/addNewClass")
    public ModelAndView addNewClass(@ModelAttribute("eazyClass") EazyClass eazyClass) {
        if (eazyClass == null || eazyClass.getName() == null || eazyClass.getName().isBlank()) {
            return new ModelAndView("redirect:/admin/displayClasses?error=true");
        }
        eazyClassRepository.save(eazyClass);
        return new ModelAndView("redirect:/admin/displayClasses");
    }

    @GetMapping("/editCourse")
    public ModelAndView editCourse(@RequestParam int id) {
        Optional<Courses> courseOpt = coursesRepository.findById(id);
        if (courseOpt.isEmpty()) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        ModelAndView mv = new ModelAndView("edit_course.html");
        mv.addObject("course", courseOpt.get());
        return mv;
    }

    @PostMapping("/updateCourse")
    public ModelAndView updateCourse(@Valid @ModelAttribute("course") Courses formCourse,
                                     BindingResult bindingResult,
                                     @RequestParam(name = "courseImageFile", required = false) MultipartFile courseImageFile) {

        if (formCourse == null || formCourse.getCourseId() <= 0) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        if (bindingResult.hasErrors()) {
            return new ModelAndView("redirect:/admin/editCourse?id=" + formCourse.getCourseId() + "&error=true");
        }

        Courses dbCourse = coursesRepository.findById(formCourse.getCourseId()).orElse(null);
        if (dbCourse == null) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        if (formCourse.getName() == null || formCourse.getName().isBlank()) {
            return new ModelAndView("redirect:/admin/editCourse?id=" + formCourse.getCourseId() + "&error=true");
        }

        dbCourse.setName(formCourse.getName());
        dbCourse.setFees(formCourse.getFees());
        dbCourse.setDescription(formCourse.getDescription());

        if (courseImageFile != null && !courseImageFile.isEmpty()) {
            String contentType = courseImageFile.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                return new ModelAndView("redirect:/admin/editCourse?id=" + formCourse.getCourseId() + "&error=true");
            }
            try {
                dbCourse.setImage(courseImageFile.getBytes());
                dbCourse.setImageContentType(contentType);
            } catch (IOException e) {
                log.error("Failed to read uploaded course image", e);
                return new ModelAndView("redirect:/admin/editCourse?id=" + formCourse.getCourseId() + "&error=true");
            }
        }

        coursesRepository.save(dbCourse);
        return new ModelAndView("redirect:/admin/displayCourses");
    }

    @GetMapping("/viewStudents")
    public ModelAndView viewStudents(@RequestParam int id,
                                     HttpSession session,
                                     @RequestParam(required = false) String error) {

        Optional<Courses> coursesOpt = coursesRepository.findById(id);
        if (coursesOpt.isEmpty()) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        Courses courses = coursesOpt.get();

        ModelAndView mv = new ModelAndView("course_students.html");
        mv.addObject("courses", courses);
        mv.addObject("students", courses.getPersons());
        mv.addObject("person", new Person());
        session.setAttribute("courses", courses);

        if (error != null) {
            mv.addObject("errorMessage", "Invalid Email entered!!");
        }

        return mv;
    }

    @PostMapping("/addStudentToCourse")
    public ModelAndView addStudentToCourse(@ModelAttribute("person") Person person,
                                           HttpSession session) {

        Object sessionCourseObj = session.getAttribute("courses");
        if (!(sessionCourseObj instanceof Courses courses)) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        if (person == null || person.getEmail() == null || person.getEmail().isBlank()) {
            return new ModelAndView("redirect:/admin/viewStudents?id=" + courses.getCourseId() + "&error=true");
        }

        Person personEntity = personRepository.readByEmailIgnoreCase(person.getEmail());
        if (personEntity == null || personEntity.getPersonId() <= 0) {
            return new ModelAndView("redirect:/admin/viewStudents?id=" + courses.getCourseId() + "&error=true");
        }

        // Ensure collections are non-null
        if (personEntity.getCourses() == null) {
            personEntity.setCourses(new HashSet<>());
        }
        if (courses.getPersons() == null) {
            courses.setPersons(new HashSet<>());
        }

        // Add enrollment both sides
        personEntity.getCourses().add(courses);
        courses.getPersons().add(personEntity);

        personRepository.save(personEntity);
        session.setAttribute("courses", courses);

        return new ModelAndView("redirect:/admin/viewStudents?id=" + courses.getCourseId());
    }

    @GetMapping("/deleteStudentFromCourse")
    public ModelAndView deleteStudentFromCourse(@RequestParam int personId,
                                                HttpSession session) {

        Object sessionCourseObj = session.getAttribute("courses");
        if (!(sessionCourseObj instanceof Courses courses)) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        Optional<Person> personOpt = personRepository.findById(personId);
        if (personOpt.isEmpty()) {
            return new ModelAndView("redirect:/admin/viewStudents?id=" + courses.getCourseId() + "&error=true");
        }

        Person person = personOpt.get();

        // Remove link from both sides
        if (person.getCourses() != null) {
            person.getCourses().removeIf(c -> c.getCourseId() == courses.getCourseId());
        }
        if (courses.getPersons() != null) {
            courses.getPersons().removeIf(p -> p.getPersonId() == person.getPersonId());
        }

        personRepository.save(person);

        return new ModelAndView("redirect:/admin/viewStudents?id=" + courses.getCourseId());
    }

    @PostMapping("/requests/{requestId}/approve")
    @Transactional
    public String approveRequest(@PathVariable int requestId) {
        CourseEnrollmentRequest req = courseEnrollmentRequestRepository.findById(requestId).orElse(null);
        if (req == null || req.getRequestStatus() != CourseEnrollmentRequest.RequestStatus.PENDING) {
            return "redirect:/admin/requests";
        }

        // Because your entity uses LAZY, fetch ids safely
        Integer studentId = (req.getStudent() != null) ? req.getStudent().getPersonId() : null;
        Integer courseId = (req.getCourse() != null) ? req.getCourse().getCourseId() : null;
        if (studentId == null || courseId == null) {
            return "redirect:/admin/requests";
        }

        Person student = personRepository.findById(studentId).orElse(null);
        Courses course = coursesRepository.findById(courseId).orElse(null);
        if (student == null || course == null) {
            return "redirect:/admin/requests";
        }

        // Ensure collections exist
        if (student.getCourses() == null) {
            student.setCourses(new java.util.HashSet<>());
        }
        if (course.getPersons() == null) {
            course.setPersons(new java.util.HashSet<>());
        }

        if (req.getRequestType() == CourseEnrollmentRequest.RequestType.ENROLL) {
            student.getCourses().add(course);
            course.getPersons().add(student);
        } else if (req.getRequestType() == CourseEnrollmentRequest.RequestType.UNENROLL) {
            student.getCourses().removeIf(c -> c.getCourseId() == course.getCourseId());
            course.getPersons().removeIf(p -> p.getPersonId() == student.getPersonId());
        }

        personRepository.save(student);
        coursesRepository.save(course);

        req.setRequestStatus(CourseEnrollmentRequest.RequestStatus.APPROVED);
        courseEnrollmentRequestRepository.save(req);

        return "redirect:/admin/requests";
    }

    @PostMapping("/requests/{requestId}/reject")
    public String rejectRequest(@PathVariable int requestId) {
        CourseEnrollmentRequest req = courseEnrollmentRequestRepository.findById(requestId).orElse(null);
        if (req == null || req.getRequestStatus() != CourseEnrollmentRequest.RequestStatus.PENDING) {
            return "redirect:/admin/requests";
        }

        req.setRequestStatus(CourseEnrollmentRequest.RequestStatus.REJECTED);
        courseEnrollmentRequestRepository.save(req);

        return "redirect:/admin/requests";
    }

    @PostMapping("/deleteLecturer")
    @jakarta.transaction.Transactional
    public ModelAndView deleteLecturer(@RequestParam int lecturerId,
                                       RedirectAttributes redirectAttributes) {

        Person lecturer = personRepository.findById(lecturerId).orElse(null);
        if (lecturer == null || lecturer.getRoles() == null
                || !EazySchoolConstants.LECTURER_ROLE.equalsIgnoreCase(lecturer.getRoles().getRoleName())) {
            redirectAttributes.addFlashAttribute("assignError", "Selected person is not a lecturer.");
            return new ModelAndView("redirect:/admin/assignLecturer");
        }

        // Unassign lecturer from all courses first (so FK doesn't block delete)
        List<Courses> assigned = coursesRepository.findByLecturer_PersonIdOrderByName(lecturerId);
        for (Courses c : assigned) {
            c.setLecturer(null);
        }
        coursesRepository.saveAll(assigned);

        // Now delete lecturer user
        personRepository.delete(lecturer);

        redirectAttributes.addFlashAttribute("assignSuccess", "Lecturer deleted successfully.");
        return new ModelAndView("redirect:/admin/assignLecturer");
    }

    @PostMapping("/addNewCourse")
    public ModelAndView addNewCourse(@Valid @ModelAttribute("course") Courses course,
                                     BindingResult bindingResult,
                                     @RequestParam(name = "courseImageFile", required = false) MultipartFile courseImageFile) {

        if (bindingResult.hasErrors()) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        if (course.getName() == null || course.getName().isBlank()) {
            return new ModelAndView("redirect:/admin/displayCourses?error=true");
        }

        if (courseImageFile != null && !courseImageFile.isEmpty()) {
            String contentType = courseImageFile.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                return new ModelAndView("redirect:/admin/displayCourses?error=true");
            }
            try {
                course.setImage(courseImageFile.getBytes());
                course.setImageContentType(contentType);
            } catch (IOException e) {
                log.error("Failed to read uploaded course image", e);
                return new ModelAndView("redirect:/admin/displayCourses?error=true");
            }
        }

        coursesRepository.save(course);
        return new ModelAndView("redirect:/admin/displayCourses");
    }
}
