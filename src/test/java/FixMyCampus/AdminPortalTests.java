package FixMyCampus;

import FixMyCampus.dto.ComplaintRequest;
import FixMyCampus.model.Complaint;
import FixMyCampus.model.Notification;
import FixMyCampus.model.User;
import FixMyCampus.repository.ComplaintRepository;
import FixMyCampus.repository.NotificationRepository;
import FixMyCampus.repository.UserRepository;
import FixMyCampus.service.ComplaintService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminPortalTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ComplaintService complaintService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    @WithMockUser(username = "admin@fixmycampus.edu", roles = {"ADMIN"})
    void adminDashboardQueueUpdateAndDeleteFlow() throws Exception {
        User student = userRepository.findByEmailIgnoreCase("student@fixmycampus.edu").orElseThrow();

        ComplaintRequest req = new ComplaintRequest();
        req.setTitle("Wi-Fi Down in Library");
        req.setCategory("IT & Wi-Fi");
        req.setPriority("Urgent");
        req.setLocation("Central Library - 1st Floor");
        req.setDescription("Students cannot connect to campus Wi-Fi network.");
        Complaint created = complaintService.createStudentComplaint(student, req, null);

        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("stats", "categoryLabels", "statusLabels", "priorityLabels"));

        mockMvc.perform(get("/admin/complaints")
                        .param("keyword", created.getComplaintCode())
                        .param("category", "IT & Wi-Fi")
                        .param("priority", "Urgent")
                        .param("status", "Submitted"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/complaints"));

        mockMvc.perform(post("/admin/complaints/" + created.getId() + "/update")
                        .with(csrf())
                        .param("status", "In Progress")
                        .param("assignedTo", "IT & Network Support")
                        .param("adminRemarks", "Replacing access point router."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/complaints/" + created.getId()));

        Complaint updated = complaintRepository.findById(created.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo("In Progress");
        assertThat(updated.getAssignedTo()).isEqualTo("IT & Network Support");

        List<Notification> studentNotifs = notificationRepository.findByRecipientOrderByCreatedAtDescIdDesc(student);
        assertThat(studentNotifs).anyMatch(n -> n.getTitle().contains(created.getComplaintCode()));

        mockMvc.perform(get("/admin/students"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/students"));

        mockMvc.perform(get("/admin/notifications"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/notifications"));

        mockMvc.perform(post("/admin/complaints/" + created.getId() + "/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/complaints"));

        assertThat(complaintRepository.findById(created.getId())).isEmpty();
    }

    @Test
    void publicHomeAndLegacySubmitWork() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));

        mockMvc.perform(post("/submit")
                        .with(csrf())
                        .param("studentName", "Quick User")
                        .param("rollNumber", "22ME019")
                        .param("title", "Water Cooler Leak")
                        .param("category", "Water")
                        .param("priority", "Medium")
                        .param("description", "Ground floor water cooler is leaking."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }
}
