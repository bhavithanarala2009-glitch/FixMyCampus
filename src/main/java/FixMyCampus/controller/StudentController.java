package FixMyCampus.controller;

import FixMyCampus.dto.ComplaintRequest;
import FixMyCampus.dto.FeedbackRequest;
import FixMyCampus.dto.ProfileUpdateRequest;
import FixMyCampus.model.Complaint;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.UserRepository;
import FixMyCampus.service.ComplaintService;
import FixMyCampus.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles all student portal endpoints: dashboard, lodging complaints, filtering history,
 * feedback ratings, profile management, and status notifications.
 */
@Controller
@RequestMapping("/student")
public class StudentController {

    private final ComplaintService complaintService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public StudentController(ComplaintService complaintService,
                             NotificationService notificationService,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder) {
        this.complaintService = complaintService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        User student = getAuthenticatedUser(authentication);
        List<Complaint> myComplaints = complaintService.searchByStudent(student, null, null, null, null);

        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (Complaint c : myComplaints) {
            String cat = c.getCategory() != null ? c.getCategory() : "Other";
            categoryCounts.put(cat, categoryCounts.getOrDefault(cat, 0L) + 1L);
        }

        model.addAttribute("stats", complaintService.getStudentStats(student));
        model.addAttribute("recentComplaints", myComplaints.stream().limit(5).toList());
        model.addAttribute("categoryCounts", categoryCounts);
        return "student/dashboard";
    }

    @GetMapping("/complaints")
    public String listComplaints(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String category,
                                 @RequestParam(required = false) String priority,
                                 @RequestParam(required = false) String status,
                                 Authentication authentication,
                                 Model model) {
        User student = getAuthenticatedUser(authentication);
        List<Complaint> complaints = complaintService.searchByStudent(student, keyword, category, priority, status);

        model.addAttribute("complaints", complaints);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedPriority", priority);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("categories", ComplaintService.CATEGORIES);
        model.addAttribute("priorities", ComplaintService.PRIORITIES);
        model.addAttribute("statuses", ComplaintService.STATUSES);
        return "student/complaints";
    }

    @GetMapping("/complaints/new")
    public String newComplaintForm(Model model) {
        if (!model.containsAttribute("complaintRequest")) {
            model.addAttribute("complaintRequest", new ComplaintRequest());
        }
        model.addAttribute("categories", ComplaintService.CATEGORIES);
        model.addAttribute("priorities", ComplaintService.PRIORITIES);
        return "student/new-complaint";
    }

    @PostMapping("/complaints/new")
    public String submitComplaint(@Valid @ModelAttribute("complaintRequest") ComplaintRequest request,
                                  BindingResult result,
                                  @RequestParam(value = "image", required = false) MultipartFile imageFile,
                                  Authentication authentication,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("categories", ComplaintService.CATEGORIES);
            model.addAttribute("priorities", ComplaintService.PRIORITIES);
            return "student/new-complaint";
        }

        User student = getAuthenticatedUser(authentication);
        try {
            Complaint created = complaintService.createStudentComplaint(student, request, imageFile);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Complaint submitted successfully! Your unique Complaint ID is " + created.getComplaintCode());
            return "redirect:/student/complaints/" + created.getComplaintCode();
        } catch (IllegalArgumentException ex) {
            model.addAttribute("imageError", ex.getMessage());
            model.addAttribute("categories", ComplaintService.CATEGORIES);
            model.addAttribute("priorities", ComplaintService.PRIORITIES);
            return "student/new-complaint";
        }
    }

    @GetMapping("/complaints/{code}")
    public String viewComplaint(@PathVariable String code,
                                Authentication authentication,
                                Model model) {
        User currentUser = getAuthenticatedUser(authentication);
        Complaint complaint = complaintService.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found"));

        boolean isOwner = complaint.getStudent() != null
                && complaint.getStudent().getId().equals(currentUser.getId());
        if (!isOwner && currentUser.getRole() != Role.ADMIN) {
            return "redirect:/access-denied";
        }

        model.addAttribute("complaint", complaint);
        model.addAttribute("history", complaintService.getHistory(complaint));
        if (!model.containsAttribute("feedbackRequest")) {
            model.addAttribute("feedbackRequest", new FeedbackRequest());
        }
        return "student/complaint-detail";
    }

    @PostMapping("/complaints/{code}/feedback")
    public String submitFeedback(@PathVariable String code,
                                 @Valid @ModelAttribute("feedbackRequest") FeedbackRequest feedbackRequest,
                                 BindingResult result,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please choose a rating between 1 and 5 stars.");
            return "redirect:/student/complaints/" + code;
        }

        User student = getAuthenticatedUser(authentication);
        try {
            complaintService.submitFeedback(code, student, feedbackRequest);
            redirectAttributes.addFlashAttribute("successMessage", "Thank you! Your feedback and rating have been recorded.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/complaints/" + code;
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        User student = getAuthenticatedUser(authentication);
        if (!model.containsAttribute("profileRequest")) {
            ProfileUpdateRequest req = new ProfileUpdateRequest();
            req.setFullName(student.getFullName());
            req.setDepartment(student.getDepartment());
            req.setPhone(student.getPhone());
            req.setHostelOrBlock(student.getHostelOrBlock());
            model.addAttribute("profileRequest", req);
        }
        model.addAttribute("student", student);
        model.addAttribute("stats", complaintService.getStudentStats(student));
        model.addAttribute("complaints", complaintService.searchByStudent(student, null, null, null, null));
        return "student/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("profileRequest") ProfileUpdateRequest request,
                                BindingResult result,
                                Authentication authentication,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User student = getAuthenticatedUser(authentication);
        if (result.hasErrors()) {
            model.addAttribute("student", student);
            model.addAttribute("stats", complaintService.getStudentStats(student));
            model.addAttribute("complaints", complaintService.searchByStudent(student, null, null, null, null));
            return "student/profile";
        }

        student.setFullName(request.getFullName().trim());
        student.setDepartment(request.getDepartment().trim());
        student.setPhone(request.getPhone().trim());
        student.setHostelOrBlock(request.getHostelOrBlock() != null ? request.getHostelOrBlock().trim() : "");
        userRepository.save(student);

        redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully.");
        return "redirect:/student/profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(@RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        User student = getAuthenticatedUser(authentication);
        if (!passwordEncoder.matches(currentPassword, student.getPassword())) {
            redirectAttributes.addFlashAttribute("errorMessage", "Current password is incorrect.");
            return "redirect:/student/profile";
        }
        if (newPassword == null || newPassword.length() < 6) {
            redirectAttributes.addFlashAttribute("errorMessage", "New password must be at least 6 characters.");
            return "redirect:/student/profile";
        }
        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("errorMessage", "New passwords do not match.");
            return "redirect:/student/profile";
        }

        student.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(student);
        redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        return "redirect:/student/profile";
    }

    @GetMapping("/notifications")
    public String notifications(Authentication authentication, Model model) {
        User user = getAuthenticatedUser(authentication);
        model.addAttribute("notifications", notificationService.getNotificationsForUser(user));
        return "student/notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markNotificationRead(@PathVariable Long id, Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        notificationService.markAsRead(id, user);
        return "redirect:/student/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllNotificationsRead(Authentication authentication, RedirectAttributes redirectAttributes) {
        User user = getAuthenticatedUser(authentication);
        notificationService.markAllAsRead(user);
        redirectAttributes.addFlashAttribute("successMessage", "All notifications marked as read.");
        return "redirect:/student/notifications";
    }

    private User getAuthenticatedUser(Authentication authentication) {
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Authenticated user record not found"));
    }
}
