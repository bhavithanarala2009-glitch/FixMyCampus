package FixMyCampus;

import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void studentRegistrationPersistsUserAndRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "Neha Verma")
                        .param("rollNumber", "23CS202")
                        .param("email", "neha@college.edu")
                        .param("phone", "9876501234")
                        .param("department", "Computer Science")
                        .param("hostelOrBlock", "Block C - 101")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered=true"));

        User saved = userRepository.findByEmailIgnoreCase("neha@college.edu").orElse(null);
        assertThat(saved).isNotNull();
        assertThat(saved.getRole()).isEqualTo(Role.STUDENT);
        assertThat(saved.getRollNumber()).isEqualTo("23CS202");
        assertThat(saved.getPassword()).isNotEqualTo("secret123");
    }

    @Test
    void studentCanLoginWithRollNumberAndAdminRedirectsToAdminDashboard() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginType", "student")
                        .param("username", "22CS101")
                        .param("password", "student123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginType", "admin")
                        .param("username", "admin@fixmycampus.edu")
                        .param("password", "admin123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"));
    }

    @Test
    void studentRejectedOnAdminLoginAndAdminRoutesProtected() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginType", "admin")
                        .param("username", "student@fixmycampus.edu")
                        .param("password", "student123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login?error=unauthorized"));

        mockMvc.perform(get("/student/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/admin/dashboard").with(user("student@fixmycampus.edu").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }
}
