package com.ecochallenge.model;
public class ParticipationMedia {
    private Long id; private Long participationId; private String fileName; private String filePath; private String fileType; private long fileSize;
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public Long getParticipationId(){return participationId;} public void setParticipationId(Long participationId){this.participationId=participationId;}
    public String getFileName(){return fileName;} public void setFileName(String fileName){this.fileName=fileName;}
    public String getFilePath(){return filePath;} public void setFilePath(String filePath){this.filePath=filePath;}
    public String getFileType(){return fileType;} public void setFileType(String fileType){this.fileType=fileType;}
    public long getFileSize(){return fileSize;} public void setFileSize(long fileSize){this.fileSize=fileSize;}
}
