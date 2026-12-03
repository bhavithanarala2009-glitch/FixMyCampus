package FixMyCampus.repository;

import FixMyCampus.model.Notification;
import FixMyCampus.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByRecipientOrderByCreatedAtDescIdDesc(User recipient);

    List<Notification> findTop5ByRecipientOrderByCreatedAtDescIdDesc(User recipient);

    long countByRecipientAndIsReadFalse(User recipient);

    void deleteByComplaintId(Long complaintId);
}
