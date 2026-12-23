package com.ecochallenge.model;
import java.time.LocalDateTime;
public class Participation {
    private Long id; private Long challengeId; private Long userId; private String description; private String status;
    private int pointsAwarded; private LocalDateTime submittedAt; private LocalDateTime reviewedAt; private Long reviewedBy;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public Long getChallengeId(){return challengeId;} public void setChallengeId(Long challengeId){this.challengeId=challengeId;}
    public Long getUserId(){return userId;} public void setUserId(Long userId){this.userId=userId;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public String getStatus(){return status;} public void setStatus(String status){this.status=status;}
    public int getPointsAwarded(){return pointsAwarded;} public void setPointsAwarded(int pointsAwarded){this.pointsAwarded=pointsAwarded;}
    public LocalDateTime getSubmittedAt(){return submittedAt;} public void setSubmittedAt(LocalDateTime submittedAt){this.submittedAt=submittedAt;}
    public LocalDateTime getReviewedAt(){return reviewedAt;} public void setReviewedAt(LocalDateTime reviewedAt){this.reviewedAt=reviewedAt;}
    public Long getReviewedBy(){return reviewedBy;} public void setReviewedBy(Long reviewedBy){this.reviewedBy=reviewedBy;}
}
