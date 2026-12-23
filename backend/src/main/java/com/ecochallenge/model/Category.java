package com.ecochallenge.model;
public class Category {
    private Long id; private String name; private String description; private String icon; private int sortOrder;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public int getSortOrder(){return sortOrder;} public void setSortOrder(int sortOrder){this.sortOrder=sortOrder;}
    public String getIcon(){return icon;} public void setIcon(String icon){this.icon=icon;}
}
