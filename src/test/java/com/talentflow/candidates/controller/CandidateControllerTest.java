package com.talentflow.candidates.controller;

import com.talentflow.candidates.config.RequestCorrelationFilter;
import com.talentflow.candidates.domain.CandidateSource;
import com.talentflow.candidates.domain.CandidateStatus;
import com.talentflow.candidates.dto.CandidateResponse;
import com.talentflow.candidates.dto.PagedResponse;
import com.talentflow.candidates.exception.DuplicateResourceException;
import com.talentflow.candidates.exception.GlobalExceptionHandler;
import com.talentflow.candidates.exception.ResourceNotFoundException;
import com.talentflow.candidates.service.CandidateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CandidateController.class)
@Import({GlobalExceptionHandler.class, RequestCorrelationFilter.class})
class CandidateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CandidateService candidateService;

    @Test
    void createCandidateReturns201WithLocationHeader() throws Exception {
        UUID id = UUID.randomUUID();
        CandidateResponse response = sampleResponse(id);
        when(candidateService.createCandidate(any())).thenReturn(response);

        String body = """
                {
                  "fullName": "Aarav Sharma",
                  "email": "aarav.sharma@example.com",
                  "location": "Bengaluru",
                  "currentTitle": "Senior Backend Engineer",
                  "yearsOfExperience": 7,
                  "status": "INTERVIEW",
                  "source": "LINKEDIN",
                  "expectedSalary": 145000.00,
                  "currency": "USD",
                  "skills": ["Java", "Spring Boot"]
                }
                """;

        mockMvc.perform(post("/api/v1/candidates")
                        .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-test-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/candidates/" + id)))
                .andExpect(header().string(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-test-123"))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.skills", hasSize(2)));
    }

    @Test
    void createCandidateReturns400ForInvalidPayload() throws Exception {
        String invalidBody = """
                {
                  "fullName": "",
                  "email": "not-an-email",
                  "location": "Bengaluru",
                  "currentTitle": "Engineer",
                  "yearsOfExperience": -2,
                  "resumeUrl": "javascript:alert(1)"
                }
                """;

        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void createCandidateReturns409OnDuplicateEmail() throws Exception {
        when(candidateService.createCandidate(any()))
                .thenThrow(new DuplicateResourceException("An active candidate with this email already exists"));

        String body = """
                {
                  "fullName": "Aarav Sharma",
                  "email": "aarav.sharma@example.com",
                  "location": "Bengaluru",
                  "currentTitle": "Senior Backend Engineer",
                  "yearsOfExperience": 7
                }
                """;

        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void getCandidateReturns404WhenMissing() throws Exception {
        UUID id = UUID.randomUUID();
        when(candidateService.getCandidateById(id))
                .thenThrow(new ResourceNotFoundException("Candidate not found: " + id));

        mockMvc.perform(get("/api/v1/candidates/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getCandidateReturns400OnMalformedUuid() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'id'"));
    }

    @Test
    void patchCandidateReturns200() throws Exception {
        UUID id = UUID.randomUUID();
        when(candidateService.patchCandidate(eq(id), any())).thenReturn(sampleResponse(id));

        mockMvc.perform(patch("/api/v1/candidates/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "OFFER", "version": 0 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void deleteCandidateReturns204() throws Exception {
        UUID id = UUID.randomUUID();
        doNothing().when(candidateService).deleteCandidate(id);

        mockMvc.perform(delete("/api/v1/candidates/{id}", id))
                .andExpect(status().isNoContent());
    }

    @Test
    void searchCandidatesReturnsPagedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        PagedResponse<CandidateResponse> paged = new PagedResponse<>(
                List.of(sampleResponse(id)), 0, 20, 1, 1, false, false
        );
        when(candidateService.searchCandidates(any(), eq(0), eq(20), eq("createdAt"), eq("desc")))
                .thenReturn(paged);

        mockMvc.perform(get("/api/v1/candidates")
                        .param("q", "aarav")
                        .param("status", "INTERVIEW")
                        .param("skill", "java", "spring boot")
                        .param("minExperience", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void sanitizesInvalidRequestIdHeader() throws Exception {
        when(candidateService.listAvailableSkills()).thenReturn(List.of("Java"));

        mockMvc.perform(get("/api/v1/candidates/skills")
                        .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "bad header with spaces!"))
                .andExpect(status().isOk())
                .andExpect(header().string(RequestCorrelationFilter.REQUEST_ID_HEADER, not("bad header with spaces!")));
    }

    @Test
    void returns400OnMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/candidates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request body"));
    }

    private CandidateResponse sampleResponse(UUID id) {
        return new CandidateResponse(
                id,
                "Aarav Sharma",
                "aarav.sharma@example.com",
                "+91-9876543210",
                "Bengaluru",
                "Senior Backend Engineer",
                7,
                CandidateStatus.INTERVIEW,
                CandidateSource.LINKEDIN,
                new BigDecimal("145000.00"),
                "USD",
                30,
                "https://example.com/resumes/aarav-sharma.pdf",
                "Strong distributed systems background",
                List.of("Java", "Spring Boot"),
                0L,
                Instant.now(),
                Instant.now()
        );
    }
}
