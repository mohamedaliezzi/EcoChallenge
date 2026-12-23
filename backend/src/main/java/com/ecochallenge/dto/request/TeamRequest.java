package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
public class TeamRequest {
    @NotBlank @Size(max=120) private String name;
    @Size(max=500) private String description;
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
}
