package com.ecochallenge.dto.request;
import jakarta.validation.constraints.*;
public class CategoryRequest {
    @NotBlank @Size(max=100) private String name;
    @Size(max=500) private String description;
    @Size(max=100) private String icon;
    /** Ordre d'affichage ; absent = valeur inchangée (0 à la création). */
    @Min(0) @Max(9999) private Integer sortOrder;
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public Integer getSortOrder(){return sortOrder;} public void setSortOrder(Integer sortOrder){this.sortOrder=sortOrder;}
    public String getIcon(){return icon;} public void setIcon(String icon){this.icon=icon;}
}
