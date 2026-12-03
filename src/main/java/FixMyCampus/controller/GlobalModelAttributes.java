package FixMyCampus.controller;

import FixMyCampus.model.Notification;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.NotificationRepository;
import FixMyCampus.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.List;

/**
 * Exposes authenticated user details and unread notification counts to all Thymeleaf views.
 */
@ControllerAdvice
public class GlobalModelAttributes {

    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;

    public GlobalModelAttributes(UserRepository userRepository,
                                 NotificationRepository notificationRepository) {
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
    }

    @ModelAttribute
    public void populateGlobalAttributes(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            model.addAttribute("currentUser", null);
            model.addAttribute("isAdmin", false);
            model.addAttribute("isStudent", false);
            model.addAttribute("unreadNotificationCount", 0L);
            model.addAttribute("recentNotifications", Collections.emptyList());
            return;
        }

        User user = userRepository.findByEmailIgnoreCase(auth.getName()).orElse(null);
        if (user == null) {
            model.addAttribute("currentUser", null);
            model.addAttribute("isAdmin", false);
            model.addAttribute("isStudent", false);
            model.addAttribute("unreadNotificationCount", 0L);
            model.addAttribute("recentNotifications", Collections.emptyList());
            return;
        }

        boolean isAdmin = user.getRole() == Role.ADMIN;
        boolean isStudent = user.getRole() == Role.STUDENT;
        long unreadCount = notificationRepository.countByRecipientAndIsReadFalse(user);
        List<Notification> recent = notificationRepository.findTop5ByRecipientOrderByCreatedAtDescIdDesc(user);

        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("isStudent", isStudent);
        model.addAttribute("unreadNotificationCount", unreadCount);
        model.addAttribute("recentNotifications", recent);
    }
}
