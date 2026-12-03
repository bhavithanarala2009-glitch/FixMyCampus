package FixMyCampus.config;

import FixMyCampus.model.Complaint;
import FixMyCampus.model.ComplaintHistory;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.ComplaintHistoryRepository;
import FixMyCampus.repository.ComplaintRepository;
import FixMyCampus.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds default portal accounts (if absent) and safely backfills legacy complaint records
 * without deleting or overwriting existing H2 data.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           ComplaintRepository complaintRepository,
                           ComplaintHistoryRepository historyRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedDefaultUsers();
        backfillLegacyComplaints();
    }

    private void seedDefaultUsers() {
        if (!userRepository.existsByEmailIgnoreCase("admin@fixmycampus.edu")) {
            User admin = new User();
            admin.setFullName("Campus Administrator");
            admin.setEmail("admin@fixmycampus.edu");
            admin.setDepartment("Campus Administration");
            admin.setPhone("9000000001");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setRole(Role.ADMIN);
            admin.setActive(true);
            userRepository.save(admin);
        }

        if (!userRepository.existsByEmailIgnoreCase("student@fixmycampus.edu")
                && !userRepository.existsByRollNumberIgnoreCase("22CS101")) {
            User student = new User();
            student.setFullName("Aarav Sharma");
            student.setEmail("student@fixmycampus.edu");
            student.setRollNumber("22CS101");
            student.setDepartment("Computer Science");
            student.setPhone("9876543210");
            student.setHostelOrBlock("Block B - Room 204");
            student.setPassword(passwordEncoder.encode("student123"));
            student.setRole(Role.STUDENT);
            student.setActive(true);
            userRepository.save(student);
        }
    }

    private void backfillLegacyComplaints() {
        List<Complaint> complaints = complaintRepository.findAll();
        LocalDateTime now = LocalDateTime.now();

        for (Complaint complaint : complaints) {
            boolean modified = false;

            if (complaint.getComplaintCode() == null || complaint.getComplaintCode().isBlank()) {
                int year = complaint.getCreatedAt() != null ? complaint.getCreatedAt().getYear() : now.getYear();
                String candidate = String.format("FMC-%d-%04d", year, complaint.getId());
                while (complaintRepository.existsByComplaintCodeIgnoreCase(candidate)) {
                    candidate = String.format("FMC-%d-%04d-%d", year, complaint.getId(), System.nanoTime() % 1000);
                }
                complaint.setComplaintCode(candidate);
                modified = true;
            }

            if (complaint.getTitle() == null || complaint.getTitle().isBlank()) {
                String cat = (complaint.getCategory() != null && !complaint.getCategory().isBlank())
                        ? complaint.getCategory()
                        : "Campus";
                complaint.setTitle(cat + " Issue");
                modified = true;
            }

            if (complaint.getPriority() == null || complaint.getPriority().isBlank()) {
                complaint.setPriority("Medium");
                modified = true;
            }

            if (complaint.getStatus() == null || complaint.getStatus().isBlank()
                    || "Pending".equalsIgnoreCase(complaint.getStatus())) {
                complaint.setStatus("Submitted");
                modified = true;
            }

            if (complaint.getCreatedAt() == null) {
                complaint.setCreatedAt(now);
                modified = true;
            }

            if (complaint.getUpdatedAt() == null) {
                complaint.setUpdatedAt(now);
                modified = true;
            }

            if ("Resolved".equalsIgnoreCase(complaint.getStatus()) && complaint.getResolvedAt() == null) {
                complaint.setResolvedAt(now);
                modified = true;
            }

            if (modified) {
                complaintRepository.save(complaint);
            }

            if (historyRepository.findByComplaintOrderByChangedAtAscIdAsc(complaint).isEmpty()) {
                String author = (complaint.getStudentName() != null && !complaint.getStudentName().isBlank())
                        ? complaint.getStudentName()
                        : "System";
                ComplaintHistory initialHistory = new ComplaintHistory(
                        complaint,
                        null,
                        complaint.getStatus(),
                        "Complaint recorded in system",
                        author
                );
                initialHistory.setChangedAt(complaint.getCreatedAt());
                historyRepository.save(initialHistory);
            }
        }
    }
}
