package FixMyCampus;

import FixMyCampus.model.Complaint;
import FixMyCampus.repository.ComplaintRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StudentPortalAndTrackingTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Test
    @WithMockUser(username = "student@fixmycampus.edu", roles = {"STUDENT"})
    void studentCanLoadDashboardSubmitComplaintFilterAndTrack() throws Exception {
        mockMvc.perform(get("/student/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/dashboard"));

        MockMultipartFile photo = new MockMultipartFile(
                "image", "broken-fan.jpg", "image/jpeg", new byte[]{10, 20, 30});

        mockMvc.perform(multipart("/student/complaints/new")
                        .file(photo)
                        .with(csrf())
                        .param("title", "Ceiling Fan Not Working")
                        .param("category", "Electrical")
                        .param("priority", "High")
                        .param("location", "Hostel B - 204")
                        .param("description", "Ceiling fan regulator sparks and fan does not rotate."))
                .andExpect(status().is3xxRedirection());

        Complaint saved = complaintRepository.findAllByOrderByCreatedAtDescIdDesc().get(0);
        assertThat(saved.getTitle()).isEqualTo("Ceiling Fan Not Working");
        assertThat(saved.getComplaintCode()).startsWith("FMC-");

        mockMvc.perform(get("/student/complaints")
                        .param("category", "Electrical")
                        .param("priority", "High")
                        .param("status", "Submitted"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/complaints"));

        mockMvc.perform(get("/student/complaints/" + saved.getComplaintCode()))
                .andExpect(status().isOk())
                .andExpect(view().name("student/complaint-detail"));

        mockMvc.perform(get("/track").param("code", saved.getComplaintCode()))
                .andExpect(status().isOk())
                .andExpect(view().name("track"))
                .andExpect(model().attributeExists("complaint"));

        mockMvc.perform(get("/student/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/profile"));

        mockMvc.perform(get("/student/notifications"))
                .andExpect(status().isOk())
                .andExpect(view().name("student/notifications"));
    }
}
