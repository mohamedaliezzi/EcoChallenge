package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public class ChallengeRequest {
    @NotNull private Long categoryId;
    @NotBlank @Size(max=180) private String title;
    @NotBlank private String description;
    private String instructions;
    private String imageUrl;
    @Min(0) private int points;
    @NotBlank private String difficulty; // EASY/MEDIUM/HARD
    @NotNull private LocalDate startDate;
    @NotNull private LocalDate endDate;
    @NotBlank private String status; // DRAFT/ACTIVE/INACTIVE/ARCHIVED
    public Long getCategoryId(){return categoryId;} public void setCategoryId(Long categoryId){this.categoryId=categoryId;}
    public String getTitle(){return title;} public void setTitle(String title){this.title=title;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public String getInstructions(){return instructions;} public void setInstructions(String instructions){this.instructions=instructions;}
    public String getImageUrl(){return imageUrl;} public void setImageUrl(String imageUrl){this.imageUrl=imageUrl;}
    public int getPoints(){return points;} public void setPoints(int points){this.points=points;}
    public String getDifficulty(){return difficulty;} public void setDifficulty(String difficulty){this.difficulty=difficulty;}
    public LocalDate getStartDate(){return startDate;} public void setStartDate(LocalDate startDate){this.startDate=startDate;}
    public LocalDate getEndDate(){return endDate;} public void setEndDate(LocalDate endDate){this.endDate=endDate;}
    public String getStatus(){return status;} public void setStatus(String status){this.status=status;}
}
