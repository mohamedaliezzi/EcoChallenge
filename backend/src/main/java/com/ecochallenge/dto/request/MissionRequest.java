package com.ecochallenge.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public class MissionRequest {
    @NotBlank @Size(max = 80)
    private String code;
    @NotBlank @Size(max = 180)
    private String title;
    @NotBlank @Size(max = 500)
    private String description;
    @NotBlank
    @Pattern(regexp = "APPROVED_PARTICIPATIONS|CATEGORY_PARTICIPATIONS|POINTS_EARNED|XP_EARNED|STREAK_DAYS")
    private String missionType;
    private Long categoryId;
    @NotNull @Min(1)
    private Integer targetValue;
    @Min(0)
    private int xpReward;
    @Min(0)
    private int pointsReward;
    private Long badgeId;
    private LocalDate startDate;
    private LocalDate endDate;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMissionType() { return missionType; }
    public void setMissionType(String missionType) { this.missionType = missionType; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Integer getTargetValue() { return targetValue; }
    public void setTargetValue(Integer targetValue) { this.targetValue = targetValue; }
    public int getXpReward() { return xpReward; }
    public void setXpReward(int xpReward) { this.xpReward = xpReward; }
    public int getPointsReward() { return pointsReward; }
    public void setPointsReward(int pointsReward) { this.pointsReward = pointsReward; }
    public Long getBadgeId() { return badgeId; }
    public void setBadgeId(Long badgeId) { this.badgeId = badgeId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
