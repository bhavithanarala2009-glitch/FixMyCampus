package FixMyCampus.controller;

import FixMyCampus.dto.RegisterRequest;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Handles student registration, student login, admin login, and access denied pages.
 */
@Controller
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/login")
    public String studentLogin(Authentication authentication) {
        String redirect = redirectIfAuthenticated(authentication);
        if (redirect != null) {
            return redirect;
        }
        return "auth/login";
    }

    @GetMapping("/admin/login")
    public String adminLogin(Authentication authentication) {
        if (isAuthenticated(authentication)) {
            boolean isAdmin = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch("ROLE_ADMIN"::equals);
            if (isAdmin) {
                return "redirect:/admin/dashboard";
            }
        }
        return "auth/admin-login";
    }

    @GetMapping("/register")
    public String registerForm(Model model, Authentication authentication) {
        String redirect = redirectIfAuthenticated(authentication);
        if (redirect != null) {
            return redirect;
        }
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        return "auth/register";
    }

    @PostMapping("/register")
    public String registerStudent(@Valid @ModelAttribute("registerRequest") RegisterRequest request,
                                  BindingResult result,
                                  RedirectAttributes redirectAttributes) {
        String email = request.getEmail() != null ? request.getEmail().trim() : "";
        String rollNumber = request.getRollNumber() != null ? request.getRollNumber().trim().toUpperCase() : "";

        if (!email.isEmpty() && userRepository.existsByEmailIgnoreCase(email)) {
            result.rejectValue("email", "duplicate", "An account with this email already exists.");
        }

        if (!rollNumber.isEmpty() && userRepository.existsByRollNumberIgnoreCase(rollNumber)) {
            result.rejectValue("rollNumber", "duplicate", "This roll number is already registered.");
        }

        if (request.getPassword() != null && !request.getPassword().equals(request.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match.");
        }

        if (result.hasErrors()) {
            return "auth/register";
        }

        User student = new User();
        student.setFullName(request.getFullName().trim());
        student.setEmail(email);
        student.setRollNumber(rollNumber);
        student.setDepartment(request.getDepartment().trim());
        student.setPhone(request.getPhone().trim());
        student.setHostelOrBlock(request.getHostelOrBlock() != null ? request.getHostelOrBlock().trim() : "");
        student.setPassword(passwordEncoder.encode(request.getPassword()));
        student.setRole(Role.STUDENT);
        student.setActive(true);

        userRepository.save(student);
        redirectAttributes.addFlashAttribute("successMessage",
                "Registration successful! Sign in with your email or roll number.");
        return "redirect:/login?registered=true";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "error/access-denied";
    }

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private String redirectIfAuthenticated(Authentication authentication) {
        if (!isAuthenticated(authentication)) {
            return null;
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        return isAdmin ? "redirect:/admin/dashboard" : "redirect:/student/dashboard";
    }
}
