package FixMyCampus.service;

import FixMyCampus.model.Complaint;
import FixMyCampus.model.Notification;
import FixMyCampus.model.Role;
import FixMyCampus.model.User;
import FixMyCampus.repository.NotificationRepository;
import FixMyCampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages in-app notifications triggered by complaint submissions and admin status updates.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notifyStatusChange(Complaint complaint, String oldStatus, String newStatus, String remarks) {
        if (complaint.getStudent() == null) {
            return;
        }

        String title = "Complaint " + complaint.getComplaintCode() + " is now " + newStatus;
        StringBuilder message = new StringBuilder();
        message.append("Your complaint \"").append(complaint.getTitle()).append("\"");
        if (oldStatus != null && !oldStatus.equalsIgnoreCase(newStatus)) {
            message.append(" moved from ").append(oldStatus).append(" to ").append(newStatus).append(".");
        } else {
            message.append(" has a new update (Status: ").append(newStatus).append(").");
        }
        if (complaint.getAssignedTo() != null && !complaint.getAssignedTo().isBlank()) {
            message.append(" Assigned to: ").append(complaint.getAssignedTo()).append(".");
        }
        if (remarks != null && !remarks.isBlank()) {
            message.append(" Remarks: ").append(remarks.trim());
        }

        notificationRepository.save(new Notification(
                complaint.getStudent(),
                complaint,
                title,
                message.toString()
        ));
    }

    @Transactional
    public void notifyNewComplaintToAdmins(Complaint complaint) {
        List<User> admins = userRepository.findByRoleOrderByCreatedAtDesc(Role.ADMIN);
        for (User admin : admins) {
            String title = "New Complaint " + complaint.getComplaintCode();
            String message = String.format("%s (%s) reported \"%s\" [%s Priority].",
                    complaint.getStudentName() != null ? complaint.getStudentName() : "Student",
                    complaint.getCategory(),
                    complaint.getTitle(),
                    complaint.getPriority());
            notificationRepository.save(new Notification(admin, complaint, title, message));
        }
    }

    public List<Notification> getNotificationsForUser(User user) {
        return notificationRepository.findByRecipientOrderByCreatedAtDescIdDesc(user);
    }

    @Transactional
    public void markAsRead(Long notificationId, User user) {
        notificationRepository.findById(notificationId).ifPresent(notification -> {
            if (notification.getRecipient().getId().equals(user.getId()) && !notification.isRead()) {
                notification.setRead(true);
                notificationRepository.save(notification);
            }
        });
    }

    @Transactional
    public void markAllAsRead(User user) {
        List<Notification> notifications = notificationRepository.findByRecipientOrderByCreatedAtDescIdDesc(user);
        boolean changed = false;
        for (Notification notification : notifications) {
            if (!notification.isRead()) {
                notification.setRead(true);
                changed = true;
            }
        }
        if (changed) {
            notificationRepository.saveAll(notifications);
        }
    }
}
