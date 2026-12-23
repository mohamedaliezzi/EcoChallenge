package com.ecochallenge.model;
public class Reward {
    private Long id; private String name; private String description; private int pointsCost; private Integer stock; private String imageUrl; private boolean active;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getName(){return name;} public void setName(String name){this.name=name;}
    public String getDescription(){return description;} public void setDescription(String description){this.description=description;}
    public int getPointsCost(){return pointsCost;} public void setPointsCost(int pointsCost){this.pointsCost=pointsCost;}
    public Integer getStock(){return stock;} public void setStock(Integer stock){this.stock=stock;}
    public String getImageUrl(){return imageUrl;} public void setImageUrl(String imageUrl){this.imageUrl=imageUrl;}
    public boolean isActive(){return active;} public void setActive(boolean active){this.active=active;}
}
