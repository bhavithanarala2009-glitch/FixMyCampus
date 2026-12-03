package FixMyCampus.service;

import FixMyCampus.dto.ComplaintRequest;
import FixMyCampus.dto.ComplaintUpdateRequest;
import FixMyCampus.dto.FeedbackRequest;
import FixMyCampus.model.Complaint;
import FixMyCampus.model.ComplaintHistory;
import FixMyCampus.model.User;
import FixMyCampus.repository.ComplaintHistoryRepository;
import FixMyCampus.repository.ComplaintRepository;
import FixMyCampus.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;

/**
 * Core business logic for complaint registration, unique ID generation, tracking,
 * status transitions, feedback, filtering, and analytics.
 */
@Service
public class ComplaintService {

    public static final List<String> CATEGORIES = List.of(
            "Classroom", "Hostel", "Library", "Canteen",
            "Electrical", "Water", "IT & Wi-Fi", "Sanitation", "Security", "Other"
    );

    public static final List<String> PRIORITIES = List.of("Low", "Medium", "High", "Urgent");

    public static final List<String> STATUSES = List.of("Submitted", "In Progress", "Resolved");

    private static final Set<String> VALID_STATUSES = Set.copyOf(STATUSES);

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final NotificationRepository notificationRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    public ComplaintService(ComplaintRepository complaintRepository,
                            ComplaintHistoryRepository historyRepository,
                            NotificationRepository notificationRepository,
                            FileStorageService fileStorageService,
                            NotificationService notificationService) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.notificationRepository = notificationRepository;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
    }

    public synchronized String generateUniqueComplaintCode() {
        int year = Year.now().getValue();
        long sequence = complaintRepository.count() + 1;
        String candidate;
        do {
            candidate = String.format("FMC-%d-%04d", year, sequence++);
        } while (complaintRepository.existsByComplaintCodeIgnoreCase(candidate));
        return candidate;
    }

    @Transactional
    public Complaint createStudentComplaint(User student, ComplaintRequest request, MultipartFile imageFile) {
        String storedImage = fileStorageService.storeImage(imageFile);

        Complaint complaint = new Complaint();
        complaint.setComplaintCode(generateUniqueComplaintCode());
        complaint.setTitle(request.getTitle().trim());
        complaint.setCategory(request.getCategory().trim());
        complaint.setPriority(request.getPriority().trim());
        complaint.setLocation(request.getLocation() != null ? request.getLocation().trim() : "");
        complaint.setDescription(request.getDescription().trim());
        complaint.setStatus("Submitted");
        complaint.setImagePath(storedImage);
        complaint.setStudent(student);
        complaint.setStudentName(student.getFullName());
        complaint.setRollNumber(student.getRollNumber());

        Complaint saved = complaintRepository.save(complaint);
        historyRepository.save(new ComplaintHistory(
                saved, null, "Submitted", "Complaint submitted by student", student.getFullName()));
        notificationService.notifyNewComplaintToAdmins(saved);
        return saved;
    }

    @Transactional
    public Complaint createLegacyComplaint(Complaint complaint, User authenticatedUser) {
        complaint.setComplaintCode(generateUniqueComplaintCode());
        if (complaint.getTitle() == null || complaint.getTitle().isBlank()) {
            String cat = (complaint.getCategory() != null && !complaint.getCategory().isBlank())
                    ? complaint.getCategory()
                    : "Campus";
            complaint.setTitle(cat + " Issue");
        }
        if (complaint.getPriority() == null || complaint.getPriority().isBlank()) {
            complaint.setPriority("Medium");
        }
        complaint.setStatus("Submitted");
        if (authenticatedUser != null) {
            complaint.setStudent(authenticatedUser);
            if (complaint.getStudentName() == null || complaint.getStudentName().isBlank()) {
                complaint.setStudentName(authenticatedUser.getFullName());
            }
            if (complaint.getRollNumber() == null || complaint.getRollNumber().isBlank()) {
                complaint.setRollNumber(authenticatedUser.getRollNumber());
            }
        }

        Complaint saved = complaintRepository.save(complaint);
        String author = saved.getStudentName() != null && !saved.getStudentName().isBlank()
                ? saved.getStudentName()
                : "Portal User";
        historyRepository.save(new ComplaintHistory(
                saved, null, "Submitted", "Complaint submitted via quick form", author));
        notificationService.notifyNewComplaintToAdmins(saved);
        return saved;
    }

    @Transactional
    public Complaint updateComplaintByAdmin(Long complaintId, ComplaintUpdateRequest request, String adminName) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found"));

        String newStatus = request.getStatus() != null ? request.getStatus().trim() : "";
        if (!VALID_STATUSES.contains(newStatus)) {
            throw new IllegalArgumentException("Invalid complaint status: " + newStatus);
        }

        String oldStatus = complaint.getStatus();
        String assignedTo = request.getAssignedTo() != null ? request.getAssignedTo().trim() : "";
        String remarks = request.getAdminRemarks() != null ? request.getAdminRemarks().trim() : "";

        complaint.setStatus(newStatus);
        complaint.setAssignedTo(assignedTo);
        complaint.setAdminRemarks(remarks);

        if ("Resolved".equalsIgnoreCase(newStatus)) {
            if (complaint.getResolvedAt() == null || !"Resolved".equalsIgnoreCase(oldStatus)) {
                complaint.setResolvedAt(LocalDateTime.now());
            }
        } else {
            complaint.setResolvedAt(null);
        }

        Complaint saved = complaintRepository.save(complaint);

        String historyRemark = !remarks.isBlank()
                ? remarks
                : (!assignedTo.isBlank() ? "Assigned to " + assignedTo : "Status updated by administrator");
        historyRepository.save(new ComplaintHistory(saved, oldStatus, newStatus, historyRemark, adminName));

        notificationService.notifyStatusChange(saved, oldStatus, newStatus, remarks);
        return saved;
    }

    @Transactional
    public Complaint quickResolveLegacy(Long complaintId, String adminName) {
        ComplaintUpdateRequest req = new ComplaintUpdateRequest();
        req.setStatus("Resolved");
        req.setAdminRemarks("Marked as resolved by administrator.");
        return updateComplaintByAdmin(complaintId, req, adminName);
    }

    @Transactional
    public Complaint submitFeedback(String complaintCode, User student, FeedbackRequest request) {
        Complaint complaint = complaintRepository.findByComplaintCodeIgnoreCase(complaintCode)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found"));

        if (complaint.getStudent() == null || !complaint.getStudent().getId().equals(student.getId())) {
            throw new SecurityException("You can only submit feedback for your own complaints.");
        }

        if (!"Resolved".equalsIgnoreCase(complaint.getStatus())) {
            throw new IllegalStateException("Feedback can only be submitted after the complaint is resolved.");
        }

        complaint.setRating(request.getRating());
        complaint.setFeedbackComment(request.getFeedbackComment() != null ? request.getFeedbackComment().trim() : "");
        complaint.setFeedbackSubmittedAt(LocalDateTime.now());
        return complaintRepository.save(complaint);
    }

    @Transactional
    public void deleteComplaint(Long id) {
        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found"));
        notificationRepository.deleteByComplaintId(id);
        historyRepository.deleteByComplaint(complaint);
        fileStorageService.deleteImage(complaint.getImagePath());
        complaintRepository.delete(complaint);
    }

    public Optional<Complaint> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return complaintRepository.findByComplaintCodeIgnoreCase(code.trim());
    }

    public Complaint getById(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found"));
    }

    public List<Complaint> findAllRecent() {
        return complaintRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    public List<Complaint> searchAll(String keyword, String category, String priority, String status) {
        return complaintRepository.searchAll(
                normalizeFilter(keyword),
                normalizeFilter(category),
                normalizeFilter(priority),
                normalizeFilter(status));
    }

    public List<Complaint> searchByStudent(User student, String keyword, String category, String priority, String status) {
        return complaintRepository.searchByStudent(
                student,
                normalizeFilter(keyword),
                normalizeFilter(category),
                normalizeFilter(priority),
                normalizeFilter(status));
    }

    public List<ComplaintHistory> getHistory(Complaint complaint) {
        return historyRepository.findByComplaintOrderByChangedAtAscIdAsc(complaint);
    }

    public Map<String, Object> getStudentStats(User student) {
        long total = complaintRepository.countByStudent(student);
        long submitted = complaintRepository.countByStudentAndStatus(student, "Submitted");
        long inProgress = complaintRepository.countByStudentAndStatus(student, "In Progress");
        long resolved = complaintRepository.countByStudentAndStatus(student, "Resolved");

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", total);
        stats.put("submitted", submitted);
        stats.put("inProgress", inProgress);
        stats.put("resolved", resolved);
        return stats;
    }

    public Map<String, Object> getAdminDashboardStats() {
        long total = complaintRepository.count();
        long submitted = complaintRepository.countByStatus("Submitted");
        long inProgress = complaintRepository.countByStatus("In Progress");
        long resolved = complaintRepository.countByStatus("Resolved");
        Double avgRatingRaw = complaintRepository.findAverageRating();
        double avgRating = avgRatingRaw != null ? Math.round(avgRatingRaw * 10.0) / 10.0 : 0.0;
        long ratedCount = complaintRepository.countByRatingIsNotNull();

        Map<String, Long> categoryCounts = toLinkedCountMap(complaintRepository.countGroupedByCategory());
        Map<String, Long> priorityCounts = orderedCountMap(complaintRepository.countGroupedByPriority(), PRIORITIES);
        Map<String, Long> statusCounts = orderedCountMap(complaintRepository.countGroupedByStatus(), STATUSES);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", total);
        stats.put("submitted", submitted);
        stats.put("inProgress", inProgress);
        stats.put("resolved", resolved);
        stats.put("avgRating", avgRating);
        stats.put("ratedCount", ratedCount);
        stats.put("categoryCounts", categoryCounts);
        stats.put("priorityCounts", priorityCounts);
        stats.put("statusCounts", statusCounts);
        return stats;
    }

    private String normalizeFilter(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private Map<String, Long> toLinkedCountMap(List<Object[]> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            String key = row[0] != null ? row[0].toString() : "Other";
            Long count = ((Number) row[1]).longValue();
            map.put(key, count);
        }
        return map;
    }

    private Map<String, Long> orderedCountMap(List<Object[]> rows, List<String> order) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (String key : order) {
            map.put(key, 0L);
        }
        for (Object[] row : rows) {
            String key = row[0] != null ? row[0].toString() : "";
            Long count = ((Number) row[1]).longValue();
            if (!key.isBlank()) {
                map.put(key, count);
            }
        }
        return map;
    }
}
