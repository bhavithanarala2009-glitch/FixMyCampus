package FixMyCampus.controller;

import FixMyCampus.dto.ComplaintUpdateRequest;
import FixMyCampus.model.Complaint;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.ComplaintRepository;
import FixMyCampus.repository.UserRepository;
import FixMyCampus.service.ComplaintService;
import FixMyCampus.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/**
 * Handles all Administrator portal endpoints: analytics dashboard, complaint management,
 * assignment/status updates, student directory, and admin notifications.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final ComplaintService complaintService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final ComplaintRepository complaintRepository;

    public AdminController(ComplaintService complaintService,
                           NotificationService notificationService,
                           UserRepository userRepository,
                           ComplaintRepository complaintRepository) {
        this.complaintService = complaintService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.complaintRepository = complaintRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        Map<String, Object> stats = complaintService.getAdminDashboardStats();
        @SuppressWarnings("unchecked")
        Map<String, Long> categoryCounts = (Map<String, Long>) stats.get("categoryCounts");
        @SuppressWarnings("unchecked")
        Map<String, Long> priorityCounts = (Map<String, Long>) stats.get("priorityCounts");
        @SuppressWarnings("unchecked")
        Map<String, Long> statusCounts = (Map<String, Long>) stats.get("statusCounts");

        model.addAttribute("stats", stats);
        model.addAttribute("studentCount", userRepository.countByRole(Role.STUDENT));
        model.addAttribute("recentComplaints", complaintService.findAllRecent().stream().limit(8).toList());

        model.addAttribute("categoryLabels", new ArrayList<>(categoryCounts.keySet()));
        model.addAttribute("categoryValues", new ArrayList<>(categoryCounts.values()));
        model.addAttribute("priorityLabels", new ArrayList<>(priorityCounts.keySet()));
        model.addAttribute("priorityValues", new ArrayList<>(priorityCounts.values()));
        model.addAttribute("statusLabels", new ArrayList<>(statusCounts.keySet()));
        model.addAttribute("statusValues", new ArrayList<>(statusCounts.values()));
        return "admin/dashboard";
    }

    @GetMapping("/complaints")
    public String manageComplaints(@RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) String category,
                                   @RequestParam(required = false) String priority,
                                   @RequestParam(required = false) String status,
                                   Model model) {
        List<Complaint> complaints = complaintService.searchAll(keyword, category, priority, status);

        model.addAttribute("complaints", complaints);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedPriority", priority);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("categories", ComplaintService.CATEGORIES);
        model.addAttribute("priorities", ComplaintService.PRIORITIES);
        model.addAttribute("statuses", ComplaintService.STATUSES);
        return "admin/complaints";
    }

    @GetMapping("/complaints/{id}")
    public String complaintDetail(@PathVariable Long id, Model model) {
        Complaint complaint = complaintService.getById(id);
        if (!model.containsAttribute("updateRequest")) {
            ComplaintUpdateRequest req = new ComplaintUpdateRequest();
            req.setStatus(complaint.getStatus());
            req.setAssignedTo(complaint.getAssignedTo());
            req.setAdminRemarks(complaint.getAdminRemarks());
            model.addAttribute("updateRequest", req);
        }
        model.addAttribute("complaint", complaint);
        model.addAttribute("history", complaintService.getHistory(complaint));
        model.addAttribute("statuses", ComplaintService.STATUSES);
        return "admin/complaint-detail";
    }

    @PostMapping("/complaints/{id}/update")
    public String updateComplaint(@PathVariable Long id,
                                  @Valid @ModelAttribute("updateRequest") ComplaintUpdateRequest updateRequest,
                                  BindingResult result,
                                  Authentication authentication,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            Complaint complaint = complaintService.getById(id);
            model.addAttribute("complaint", complaint);
            model.addAttribute("history", complaintService.getHistory(complaint));
            model.addAttribute("statuses", ComplaintService.STATUSES);
            return "admin/complaint-detail";
        }

        User admin = getAuthenticatedUser(authentication);
        try {
            Complaint updated = complaintService.updateComplaintByAdmin(id, updateRequest, admin.getFullName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Complaint " + updated.getComplaintCode() + " updated to '" + updated.getStatus() + "'.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/complaints/" + id;
    }

    @PostMapping("/complaints/{id}/delete")
    public String deleteComplaint(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        complaintService.deleteComplaint(id);
        redirectAttributes.addFlashAttribute("successMessage", "Complaint removed successfully.");
        return "redirect:/admin/complaints";
    }

    @GetMapping("/students")
    public String registeredStudents(Model model) {
        List<User> students = userRepository.findByRoleOrderByCreatedAtDesc(Role.STUDENT);
        Map<Long, Long> totalCounts = new HashMap<>();
        Map<Long, Long> resolvedCounts = new HashMap<>();

        for (User s : students) {
            totalCounts.put(s.getId(), complaintRepository.countByStudent(s));
            resolvedCounts.put(s.getId(), complaintRepository.countByStudentAndStatus(s, "Resolved"));
        }

        model.addAttribute("students", students);
        model.addAttribute("totalCounts", totalCounts);
        model.addAttribute("resolvedCounts", resolvedCounts);
        return "admin/students";
    }

    @GetMapping("/notifications")
    public String notifications(Authentication authentication, Model model) {
        User admin = getAuthenticatedUser(authentication);
        model.addAttribute("notifications", notificationService.getNotificationsForUser(admin));
        return "admin/notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markRead(@PathVariable Long id, Authentication authentication) {
        User admin = getAuthenticatedUser(authentication);
        notificationService.markAsRead(id, admin);
        return "redirect:/admin/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead(Authentication authentication, RedirectAttributes redirectAttributes) {
        User admin = getAuthenticatedUser(authentication);
        notificationService.markAllAsRead(admin);
        redirectAttributes.addFlashAttribute("successMessage", "All notifications marked as read.");
        return "redirect:/admin/notifications";
    }

    private User getAuthenticatedUser(Authentication authentication) {
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Authenticated admin not found"));
    }
}
