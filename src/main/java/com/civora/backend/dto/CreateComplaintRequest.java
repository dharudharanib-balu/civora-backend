package com.civora.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateComplaintRequest {

    @NotNull(message = "User ID is required.")
    private Long userId;

    @NotBlank(message = "Complaint title is required.")
    @Size(min = 5, max = 200, message = "Title must be between 5 and 200 characters.")
    private String title;

    @NotBlank(message = "Description is required.")
    @Size(min = 15, max = 2000, message = "Description must be between 15 and 2000 characters.")
    private String description;

    @NotBlank(message = "Category is required.")
    private String category;

    @NotBlank(message = "Location is required.")
    @Size(min = 4, max = 255, message = "Location must be between 4 and 255 characters.")
    private String location;
}
