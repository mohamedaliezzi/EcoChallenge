package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
public class ReviewRequest {
    @Size(max=1000) private String comment;
    public String getComment(){return comment;} public void setComment(String comment){this.comment=comment;}
}
