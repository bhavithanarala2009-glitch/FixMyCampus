package FixMyCampus.repository;

import FixMyCampus.model.Complaint;
import FixMyCampus.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    Optional<Complaint> findByComplaintCodeIgnoreCase(String complaintCode);

    boolean existsByComplaintCodeIgnoreCase(String complaintCode);

    List<Complaint> findAllByOrderByCreatedAtDescIdDesc();

    List<Complaint> findByStudentOrderByCreatedAtDescIdDesc(User student);

    long countByStudent(User student);

    long countByStudentAndStatus(User student, String status);

    long countByStatus(String status);

    @Query("SELECT c FROM Complaint c WHERE " +
            "(:keyword IS NULL OR :keyword = '' OR " +
            "LOWER(COALESCE(c.complaintCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.description, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.studentName, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.rollNumber, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:category IS NULL OR :category = '' OR c.category = :category) " +
            "AND (:priority IS NULL OR :priority = '' OR c.priority = :priority) " +
            "AND (:status IS NULL OR :status = '' OR c.status = :status) " +
            "ORDER BY c.createdAt DESC, c.id DESC")
    List<Complaint> searchAll(@Param("keyword") String keyword,
                              @Param("category") String category,
                              @Param("priority") String priority,
                              @Param("status") String status);

    @Query("SELECT c FROM Complaint c WHERE c.student = :student " +
            "AND (:keyword IS NULL OR :keyword = '' OR " +
            "LOWER(COALESCE(c.complaintCode, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(COALESCE(c.description, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:category IS NULL OR :category = '' OR c.category = :category) " +
            "AND (:priority IS NULL OR :priority = '' OR c.priority = :priority) " +
            "AND (:status IS NULL OR :status = '' OR c.status = :status) " +
            "ORDER BY c.createdAt DESC, c.id DESC")
    List<Complaint> searchByStudent(@Param("student") User student,
                                    @Param("keyword") String keyword,
                                    @Param("category") String category,
                                    @Param("priority") String priority,
                                    @Param("status") String status);

    @Query("SELECT COALESCE(c.category, 'Other'), COUNT(c) FROM Complaint c GROUP BY c.category")
    List<Object[]> countGroupedByCategory();

    @Query("SELECT COALESCE(c.priority, 'Medium'), COUNT(c) FROM Complaint c GROUP BY c.priority")
    List<Object[]> countGroupedByPriority();

    @Query("SELECT COALESCE(c.status, 'Submitted'), COUNT(c) FROM Complaint c GROUP BY c.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT AVG(c.rating) FROM Complaint c WHERE c.rating IS NOT NULL")
    Double findAverageRating();

    long countByRatingIsNotNull();
}
