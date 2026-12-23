package com.ecochallenge.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public class SeasonRequest {
    @NotBlank @Size(max = 60)
    private String code;
    @NotBlank @Size(max = 120)
    private String name;
    @Size(max = 500)
    private String description;
    @NotNull
    private LocalDate startDate;
    @NotNull
    private LocalDate endDate;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
