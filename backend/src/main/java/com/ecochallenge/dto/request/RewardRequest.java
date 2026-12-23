package com.ecochallenge.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RewardRequest {
    @NotBlank
    @Size(max = 150)
    private String name;
    @Size(max = 1000)
    private String description;
    @Min(0)
    private int pointsCost;
    @Min(0)
    private Integer stock;
    private String imageUrl;
    private Boolean active;
    private java.time.LocalDate availableFrom;
    private java.time.LocalDate availableUntil;
    @Size(max = 500)
    private String conditions;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getPointsCost() { return pointsCost; }
    public void setPointsCost(int pointsCost) { this.pointsCost = pointsCost; }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public java.time.LocalDate getAvailableFrom() { return availableFrom; }
    public void setAvailableFrom(java.time.LocalDate availableFrom) { this.availableFrom = availableFrom; }
    public java.time.LocalDate getAvailableUntil() { return availableUntil; }
    public void setAvailableUntil(java.time.LocalDate availableUntil) { this.availableUntil = availableUntil; }
    public String getConditions() { return conditions; }
    public void setConditions(String conditions) { this.conditions = conditions; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
