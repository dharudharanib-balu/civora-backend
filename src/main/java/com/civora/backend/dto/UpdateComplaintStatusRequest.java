package com.civora.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateComplaintStatusRequest {

    @NotBlank(message = "Status is required (In Progress or Resolved).")
    private String status;

    @Size(max = 1000, message = "Remarks must not exceed 1000 characters.")
    private String remarks;
}
