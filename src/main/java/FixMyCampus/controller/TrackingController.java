package FixMyCampus.controller;

import FixMyCampus.model.Complaint;
import FixMyCampus.service.ComplaintService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/**
 * Public complaint tracking controller using unique Complaint IDs (e.g., FMC-2026-0001).
 */
@Controller
public class TrackingController {

    private final ComplaintService complaintService;

    public TrackingController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping("/track")
    public String trackComplaint(@RequestParam(value = "code", required = false) String code, Model model) {
        if (code != null && !code.isBlank()) {
            String trimmed = code.trim();
            model.addAttribute("searchedCode", trimmed);
            Optional<Complaint> found = complaintService.findByCode(trimmed);
            if (found.isPresent()) {
                Complaint complaint = found.get();
                model.addAttribute("complaint", complaint);
                model.addAttribute("history", complaintService.getHistory(complaint));
            } else {
                model.addAttribute("notFound", true);
            }
        }
        return "track";
    }
}
