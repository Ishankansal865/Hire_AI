package com.hireai.dto;

import com.hireai.entity.Job;
import com.hireai.entity.enums.EmploymentType;
import com.hireai.entity.enums.JobStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

public final class JobDtos {

    private JobDtos() {}

    public record CreateJobRequest(
            @NotBlank @Size(max = 200) String title,
            String department,
            String location,
            String salaryRange,
            EmploymentType employmentType,
            @Min(0) Integer experienceMin,
            @Min(0) Integer experienceMax,
            @NotBlank @Size(min = 20, max = 20000) String description,
            List<String> requiredSkills,
            Boolean autoPublish,
            @Min(0) @Max(100) Integer shortlistThreshold) {}

    /** Stable JSON shape for paged lists. */
    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PageResponse<T> of(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }

    public record JobResponse(
            Long id, String title, String department, String location, String salaryRange,
            EmploymentType employmentType, Integer experienceMin, Integer experienceMax, String seniority,
            String summary, String description, List<String> responsibilities,
            List<String> requiredSkills, List<String> niceToHaveSkills, List<String> screeningQuestions,
            List<String> biasFlags, JobStatus status, int shortlistThreshold, String company,
            Instant publishedAt, Instant createdAt) {
        public static JobResponse from(Job j) {
            return new JobResponse(j.getId(), j.getTitle(), j.getDepartment(), j.getLocation(), j.getSalaryRange(),
                    j.getEmploymentType(), j.getExperienceMin(), j.getExperienceMax(), j.getSeniority(),
                    j.getSummary(), j.getDescription(), j.getResponsibilities(), j.getRequiredSkills(),
                    j.getNiceToHaveSkills(), j.getScreeningQuestions(), j.getBiasFlags(), j.getStatus(),
                    j.getShortlistThreshold(), j.getRecruiter().getCompany(), j.getPublishedAt(), j.getCreatedAt());
        }
    }
}
