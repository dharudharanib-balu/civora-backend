package com.civora.backend.service;

import com.civora.backend.dto.AssignComplaintRequest;
import com.civora.backend.dto.ComplaintResponse;
import com.civora.backend.dto.CreateComplaintRequest;
import com.civora.backend.dto.UpdateComplaintStatusRequest;
import com.civora.backend.dto.VerifyComplaintRequest;
import com.civora.backend.entity.Complaint;
import com.civora.backend.entity.ComplaintCategory;
import com.civora.backend.entity.ComplaintStatus;
import com.civora.backend.entity.Department;
import com.civora.backend.entity.Role;
import com.civora.backend.entity.User;
import com.civora.backend.repository.ComplaintRepository;
import com.civora.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FileStorageService fileStorageService;

    private ComplaintService complaintService;
    private User citizen;

    @BeforeEach
    void setUp() {
        complaintService = new ComplaintService(complaintRepository, userRepository, fileStorageService);
        citizen = User.builder()
                .id(3L)
                .fullName("Aarav Mehta")
                .email("aarav@civora.demo")
                .mobile("9876543210")
                .password("$2a$10$hashedpassword")
                .address("Ward 12, North Avenue")
                .role(Role.CITIZEN)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createComplaintAssignsSubmittedStatusCodeAndInitialTimeline() {
        CreateComplaintRequest request = new CreateComplaintRequest(
                3L,
                "Broken streetlight near North Avenue",
                "Three LED streetlights near the bus stop have been non-functional for four nights.",
                "Streetlight Failure",
                "Ward 12, North Avenue Junction"
        );
        MockMultipartFile image = new MockMultipartFile(
                "image",
                "lamp.png",
                "image/png",
                new byte[]{1, 2, 3, 4}
        );

        when(userRepository.findById(3L)).thenReturn(Optional.of(citizen));
        when(fileStorageService.storeComplaintImage(image)).thenReturn("/uploads/lamp.png");
        when(complaintRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());
        when(complaintRepository.existsByComplaintCode("CVR-2026-00001")).thenReturn(false);
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(invocation -> {
            Complaint c = invocation.getArgument(0);
            c.setId(1L);
            return c;
        });

        ComplaintResponse response = complaintService.createComplaint(request, image);

        assertEquals(1L, response.getId());
        assertEquals("CVR-2026-00001", response.getComplaintCode());
        assertEquals("Submitted", response.getStatus());
        assertEquals("Streetlight Failure", response.getCategory());
        assertEquals("/uploads/lamp.png", response.getImagePath());
        assertNull(response.getAssignedDepartment());
        assertNotNull(response.getCitizen());
        assertEquals(3L, response.getCitizen().getId());
        assertEquals(1, response.getTimeline().size());
        assertEquals("Submitted", response.getTimeline().get(0).getStatus());
    }

    @Test
    void createComplaintThrowsNotFoundWhenCitizenMissing() {
        CreateComplaintRequest request = new CreateComplaintRequest(
                99L,
                "Broken streetlight near North Avenue",
                "Three LED streetlights near the bus stop have been non-functional for four nights.",
                "Streetlight Failure",
                "Ward 12, North Avenue Junction"
        );

        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        ComplaintException ex = assertThrows(
                ComplaintException.class,
                () -> complaintService.createComplaint(request, null)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getComplaintByIdThrowsNotFoundWhenMissing() {
        when(complaintRepository.findById(404L)).thenReturn(Optional.empty());

        ComplaintException ex = assertThrows(
                ComplaintException.class,
                () -> complaintService.getComplaintById("404")
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void verifyAssignAndOfficerStatusTransitionsFollowStrictFlow() {
        Complaint complaint = Complaint.builder()
                .id(1L)
                .complaintCode("CVR-2026-00001")
                .title("Deep pothole near school crossing")
                .description("Heavy rain damaged the asphalt surface near the primary school crossing.")
                .category(ComplaintCategory.ROAD_DAMAGE)
                .location("Ward 12, 4th Cross Main Road")
                .status(ComplaintStatus.SUBMITTED)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .citizen(citizen)
                .build();
        complaint.addTimelineEntry(
                ComplaintStatus.SUBMITTED,
                "Complaint submitted and queued for verification.",
                LocalDateTime.now()
        );

        when(complaintRepository.findById(1L)).thenReturn(Optional.of(complaint));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        // Cannot assign before verify
        ComplaintException assignTooEarly = assertThrows(
                ComplaintException.class,
                () -> complaintService.assignComplaint("1", new AssignComplaintRequest("Roads", null))
        );
        assertEquals(HttpStatus.BAD_REQUEST, assignTooEarly.getStatus());

        // Verify: Submitted -> Verified
        ComplaintResponse verified = complaintService.verifyComplaint("1", new VerifyComplaintRequest("Checked"));
        assertEquals("Verified", verified.getStatus());
        assertEquals(2, verified.getTimeline().size());

        // Assign: Verified -> Assigned
        ComplaintResponse assigned = complaintService.assignComplaint(
                "1",
                new AssignComplaintRequest("Roads", "Dispatch zone B crew")
        );
        assertEquals("Assigned", assigned.getStatus());
        assertEquals("Roads", assigned.getAssignedDepartment());
        assertEquals(3, assigned.getTimeline().size());
        assertTrue(assigned.getTimeline().get(2).getMessage().contains("Roads"));

        // Cannot jump Assigned -> Resolved
        ComplaintException jumpToResolved = assertThrows(
                ComplaintException.class,
                () -> complaintService.updateComplaintStatus(
                        "1",
                        new UpdateComplaintStatusRequest("Resolved", "Done")
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, jumpToResolved.getStatus());

        // Officer: Assigned -> In Progress
        ComplaintResponse inProgress = complaintService.updateComplaintStatus(
                "1",
                new UpdateComplaintStatusRequest("In Progress", "Cold-mix crew on site")
        );
        assertEquals("In Progress", inProgress.getStatus());
        assertEquals(4, inProgress.getTimeline().size());

        // Resolve without remarks fails
        ComplaintException missingRemarks = assertThrows(
                ComplaintException.class,
                () -> complaintService.updateComplaintStatus(
                        "1",
                        new UpdateComplaintStatusRequest("Resolved", "   ")
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, missingRemarks.getStatus());

        // Officer: In Progress -> Resolved with remarks succeeds
        ComplaintResponse resolved = complaintService.updateComplaintStatus(
                "1",
                new UpdateComplaintStatusRequest("Resolved", "Pothole patched and road reopened.")
        );
        assertEquals("Resolved", resolved.getStatus());
        assertEquals("Pothole patched and road reopened.", resolved.getRemarks());
        assertEquals(5, resolved.getTimeline().size());
        assertEquals("Resolved", resolved.getTimeline().get(4).getStatus());
    }

    @Test
    void getComplaintsSupportsFilters() {
        Complaint complaint = Complaint.builder()
                .id(1L)
                .complaintCode("CVR-2026-00001")
                .title("Water leakage outside Block C")
                .description("Continuous clean water seepage from underground distribution valve.")
                .category(ComplaintCategory.WATER_LEAKAGE)
                .location("Ward 12, Maple Street")
                .status(ComplaintStatus.ASSIGNED)
                .assignedDepartment(Department.WATER_SUPPLY)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .citizen(citizen)
                .build();

        when(complaintRepository.searchComplaints(
                3L,
                ComplaintCategory.WATER_LEAKAGE,
                ComplaintStatus.ASSIGNED,
                "Block C"
        )).thenReturn(List.of(complaint));

        List<ComplaintResponse> results = complaintService.getComplaints(
                3L,
                "Block C",
                "Water Leakage",
                "Assigned"
        );

        assertEquals(1, results.size());
        assertEquals("CVR-2026-00001", results.get(0).getComplaintCode());
    }
}
