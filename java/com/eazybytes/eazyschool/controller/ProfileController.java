package com.eazybytes.eazyschool.controller;

import com.eazybytes.eazyschool.model.Address;
import com.eazybytes.eazyschool.model.Person;
import com.eazybytes.eazyschool.model.Profile;
import com.eazybytes.eazyschool.repository.PersonRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StreamUtils;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import java.io.IOException;

@Slf4j
@Controller("profileControllerBean")
public class ProfileController {

    @Autowired
    PersonRepository personRepository;

    @RequestMapping("/displayProfile")
    public ModelAndView displayMessages(Model model,
                                        HttpSession session,
                                        HttpServletResponse response,
                                        Authentication authentication) {

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");

        if (authentication == null) {
            return new ModelAndView("redirect:/login");
        }

        Person person = personRepository.readByEmail(authentication.getName());
        if (person == null) {
            session.invalidate();
            return new ModelAndView("redirect:/login");
        }

        Profile profile = new Profile();
        profile.setName(person.getName());
        profile.setMobileNumber(person.getMobileNumber());
        profile.setEmail(person.getEmail());
        if (person.getAddress() != null && person.getAddress().getAddressId() > 0) {
            profile.setAddress1(person.getAddress().getAddress1());
            profile.setAddress2(person.getAddress().getAddress2());
            profile.setCity(person.getAddress().getCity());
            profile.setState(person.getAddress().getState());
            profile.setZipCode(person.getAddress().getZipCode());
        }

        session.setAttribute("loggedInPerson", person);

        ModelAndView modelAndView = new ModelAndView("profile.html");
        modelAndView.addObject("profile", profile);
        return modelAndView;
    }

    @RequestMapping("/profilePicture")
    public ResponseEntity<byte[]> profilePicture(HttpSession session, Authentication authentication) throws IOException {
        Person person = null;
        if (authentication != null) {
            person = personRepository.readByEmail(authentication.getName());
        }

        if (person != null && person.getProfilePicture() != null && person.getProfilePicture().length > 0) {
            String contentType = person.getProfilePictureContentType();
            MediaType mediaType;
            try {
                mediaType = (contentType != null && !contentType.isBlank())
                        ? MediaType.parseMediaType(contentType)
                        : MediaType.APPLICATION_OCTET_STREAM;
            } catch (Exception ex) {
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                    .header("Pragma", "no-cache")
                    .body(person.getProfilePicture());
        }

        ClassPathResource defaultAvatar = new ClassPathResource("static/assets/images/team1.png");
        byte[] bytes = StreamUtils.copyToByteArray(defaultAvatar.getInputStream());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                .header("Pragma", "no-cache")
                .body(bytes);
    }

    @PostMapping(value = "/updateProfile")
    public String updateProfile(@Valid @ModelAttribute("profile") Profile profile,
                                Errors errors,
                                HttpSession session,
                                Authentication authentication,
                                @RequestParam(name = "profilePictureFile", required = false) MultipartFile profilePictureFile) {

        if (authentication == null) {
            return "redirect:/login";
        }

        if (errors.hasErrors()) {
            return "profile.html";
        }

        Person person = personRepository.readByEmail(authentication.getName());
        if (person == null) {
            session.invalidate();
            return "redirect:/login";
        }

        person.setName(profile.getName());
        person.setEmail(profile.getEmail());
        person.setMobileNumber(profile.getMobileNumber());

        if (person.getAddress() == null || !(person.getAddress().getAddressId() > 0)) {
            person.setAddress(new Address());
        }
        person.getAddress().setAddress1(profile.getAddress1());
        person.getAddress().setAddress2(profile.getAddress2());
        person.getAddress().setCity(profile.getCity());
        person.getAddress().setState(profile.getState());
        person.getAddress().setZipCode(profile.getZipCode());

        if (profilePictureFile != null && !profilePictureFile.isEmpty()) {
            String contentType = profilePictureFile.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                errors.reject("profile.picture.invalid", "Please upload an image file for profile picture");
                return "profile.html";
            }
            try {
                person.setProfilePicture(profilePictureFile.getBytes());
                person.setProfilePictureContentType(contentType);
            } catch (IOException e) {
                log.error("Failed to read uploaded profile picture", e);
                errors.reject("profile.picture.read", "Could not read uploaded image. Please try again.");
                return "profile.html";
            }
        }

        Person savedPerson = personRepository.save(person);
        session.setAttribute("loggedInPerson", savedPerson);

        return "redirect:/displayProfile";
    }
}
