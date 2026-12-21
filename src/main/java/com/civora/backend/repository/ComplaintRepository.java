package com.civora.backend.repository;

import com.civora.backend.entity.Complaint;
import com.civora.backend.entity.ComplaintCategory;
import com.civora.backend.entity.ComplaintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    Optional<Complaint> findByComplaintCodeIgnoreCase(String complaintCode);

    boolean existsByComplaintCode(String complaintCode);

    Optional<Complaint> findTopByOrderByIdDesc();

    @Query("""
            SELECT c FROM Complaint c
            JOIN FETCH c.citizen u
            WHERE (:userId IS NULL OR u.id = :userId)
              AND (:category IS NULL OR c.category = :category)
              AND (:status IS NULL OR c.status = :status)
              AND (
                    :search IS NULL
                    OR LOWER(c.complaintCode) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(c.title) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(c.description) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(c.location) LIKE LOWER(CONCAT('%', :search, '%'))
                  )
            ORDER BY c.createdAt DESC, c.id DESC
            """)
    List<Complaint> searchComplaints(
            @Param("userId") Long userId,
            @Param("category") ComplaintCategory category,
            @Param("status") ComplaintStatus status,
            @Param("search") String search
    );
}
