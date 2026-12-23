package com.ecochallenge.model;
import java.time.LocalDate;
public class Challenge {
    private Long id; private Long categoryId; private Long createdBy; private String title; private String description;
    private String instructions; private String imageUrl; private int points; private String difficulty;
    private LocalDate startDate; private LocalDate endDate; private String status;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public Long getCategoryId(){return categoryId;} public void setCategoryId(Long categoryId){this.categoryId=categoryId;}
    public Long getCreatedBy(){return createdBy;} public void setCreatedBy(Long createdBy){this.createdBy=createdBy;}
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
