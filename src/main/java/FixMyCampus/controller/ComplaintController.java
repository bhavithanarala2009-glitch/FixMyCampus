package FixMyCampus.controller;

import FixMyCampus.model.Complaint;
import FixMyCampus.model.User;
import FixMyCampus.repository.UserRepository;
import FixMyCampus.service.ComplaintService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Preserves the public landing page and legacy complaint endpoints while delegating
 * to the upgraded ComplaintService.
 */
@Controller
public class ComplaintController {

    private final ComplaintService complaintService;
    private final UserRepository userRepository;

    public ComplaintController(ComplaintService complaintService, UserRepository userRepository) {
        this.complaintService = complaintService;
        this.userRepository = userRepository;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("complaints", complaintService.findAllRecent());
        model.addAttribute("complaint", new Complaint());
        model.addAttribute("stats", complaintService.getAdminDashboardStats());
        model.addAttribute("categories", ComplaintService.CATEGORIES);
        model.addAttribute("priorities", ComplaintService.PRIORITIES);
        return "index";
    }

    @PostMapping("/submit")
    public String submitComplaint(@ModelAttribute Complaint complaint,
                                  Authentication authentication,
                                  RedirectAttributes redirectAttributes) {
        User currentUser = null;
        if (authentication != null && authentication.isAuthenticated()) {
            currentUser = userRepository.findByEmailIgnoreCase(authentication.getName()).orElse(null);
        }
        Complaint saved = complaintService.createLegacyComplaint(complaint, currentUser);
        redirectAttributes.addFlashAttribute("successMessage",
                "Complaint submitted! Your tracking ID is " + saved.getComplaintCode());
        return "redirect:/";
    }

    @GetMapping("/delete/{id}")
    public String deleteComplaint(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        complaintService.deleteComplaint(id);
        redirectAttributes.addFlashAttribute("successMessage", "Complaint deleted successfully.");
        return "redirect:/";
    }

    @GetMapping("/update/{id}")
    public String updateStatus(@PathVariable Long id,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        String adminName = authentication != null ? authentication.getName() : "Admin";
        complaintService.quickResolveLegacy(id, adminName);
        redirectAttributes.addFlashAttribute("successMessage", "Complaint marked as Resolved.");
        return "redirect:/";
    }
}
