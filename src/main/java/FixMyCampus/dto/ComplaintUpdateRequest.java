package FixMyCampus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Form DTO used by administrators to update complaint status, assignee, and remarks.
 */
public class ComplaintUpdateRequest {

    @NotBlank(message = "Status is required")
    private String status;

    @Size(max = 120, message = "Assignee name must be under 120 characters")
    private String assignedTo;

    @Size(max = 1000, message = "Remarks must be under 1000 characters")
    private String adminRemarks;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAssignedTo() {
        return assignedTo;
    }

    public void setAssignedTo(String assignedTo) {
        this.assignedTo = assignedTo;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }
}
