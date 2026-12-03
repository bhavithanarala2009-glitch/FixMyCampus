package FixMyCampus;

import FixMyCampus.dto.ComplaintRequest;
import FixMyCampus.dto.ComplaintUpdateRequest;
import FixMyCampus.dto.FeedbackRequest;
import FixMyCampus.model.Complaint;
import FixMyCampus.model.ComplaintHistory;
import FixMyCampus.model.Notification;
import FixMyCampus.model.User;
import FixMyCampus.repository.UserRepository;
import FixMyCampus.service.ComplaintService;
import FixMyCampus.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ComplaintServiceTests {

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void createUpdateNotifyAndRateComplaintWorkflow() {
        User student = userRepository.findByEmailIgnoreCase("student@fixmycampus.edu").orElseThrow();

        ComplaintRequest request = new ComplaintRequest();
        request.setTitle("Broken Projector in Lab 3");
        request.setCategory("Classroom");
        request.setPriority("High");
        request.setLocation("Academic Block A - Lab 3");
        request.setDescription("Projector HDMI port is damaged and displays no signal.");

        MockMultipartFile image = new MockMultipartFile(
                "image", "projector.png", "image/png", new byte[]{1, 2, 3, 4});

        Complaint created = complaintService.createStudentComplaint(student, request, image);
        assertThat(created.getId()).isNotNull();
        assertThat(created.getComplaintCode()).startsWith("FMC-");
        assertThat(created.getStatus()).isEqualTo("Submitted");
        assertThat(created.getImagePath()).endsWith(".png");

        ComplaintUpdateRequest inProgress = new ComplaintUpdateRequest();
        inProgress.setStatus("In Progress");
        inProgress.setAssignedTo("AV Maintenance Team");
        inProgress.setAdminRemarks("Technician inspecting cable and HDMI port.");
        complaintService.updateComplaintByAdmin(created.getId(), inProgress, "Campus Administrator");

        List<Notification> notifications = notificationService.getNotificationsForUser(student);
        assertThat(notifications).isNotEmpty();
        assertThat(notifications.get(0).getTitle()).contains(created.getComplaintCode());

        FeedbackRequest earlyFeedback = new FeedbackRequest();
        earlyFeedback.setRating(5);
        earlyFeedback.setFeedbackComment("Great");
        assertThatThrownBy(() -> complaintService.submitFeedback(created.getComplaintCode(), student, earlyFeedback))
                .isInstanceOf(IllegalStateException.class);

        ComplaintUpdateRequest resolved = new ComplaintUpdateRequest();
        resolved.setStatus("Resolved");
        resolved.setAssignedTo("AV Maintenance Team");
        resolved.setAdminRemarks("Replaced faulty HDMI module.");
        Complaint afterResolve = complaintService.updateComplaintByAdmin(created.getId(), resolved, "Campus Administrator");
        assertThat(afterResolve.getResolvedAt()).isNotNull();

        List<ComplaintHistory> history = complaintService.getHistory(afterResolve);
        assertThat(history).hasSize(3);

        Complaint rated = complaintService.submitFeedback(created.getComplaintCode(), student, earlyFeedback);
        assertThat(rated.getRating()).isEqualTo(5);
        assertThat(rated.getFeedbackSubmittedAt()).isNotNull();
    }
}
