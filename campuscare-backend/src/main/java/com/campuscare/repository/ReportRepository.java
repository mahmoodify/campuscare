package com.campuscare.repository;

import com.campuscare.domain.IssueType;
import com.campuscare.domain.Report;
import com.campuscare.domain.ReportStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ReportRepository extends JpaRepository<Report, Long>, JpaSpecificationExecutor<Report> {

    /** Loads the item, owner and assignee together with the report, so the list needs one query. */
    @EntityGraph(attributePaths = {"inventoryItem", "owner", "assignedTo"})
    List<Report> findAll(Specification<Report> spec);

    @EntityGraph(attributePaths = {"inventoryItem", "owner", "assignedTo"})
    Optional<Report> findById(Long id);

    /** Duplicate detection: the same person already has an open report for this item and problem. */
    Optional<Report> findFirstByOwner_IdAndInventoryItem_IdAndIssueTypeAndStatusNot(
            Long ownerId, Long itemId, IssueType issueType, ReportStatus status);
}
