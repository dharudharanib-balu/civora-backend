package com.civora.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AssignComplaintRequest {

    @NotBlank(message = "Department is required.")
    private String department;

    @Size(max = 1000, message = "Remarks must not exceed 1000 characters.")
    private String remarks;
}
