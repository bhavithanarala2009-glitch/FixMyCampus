package FixMyCampus.repository;

import FixMyCampus.model.Complaint;
import FixMyCampus.model.ComplaintHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintHistoryRepository extends JpaRepository<ComplaintHistory, Long> {

    List<ComplaintHistory> findByComplaintOrderByChangedAtAscIdAsc(Complaint complaint);

    void deleteByComplaint(Complaint complaint);
}
