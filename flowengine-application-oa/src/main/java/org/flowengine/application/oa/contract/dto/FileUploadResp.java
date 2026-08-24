package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 文件上传响应DTO
 */
public class FileUploadResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文件名 */
    private String fileName;

    /** 文件路径 */
    private String filePath;

    public FileUploadResp() {}

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FileUploadResp that = (FileUploadResp) o;
        return Objects.equals(fileName, that.fileName) &&
                Objects.equals(filePath, that.filePath);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fileName, filePath);
    }

    @Override
    public String toString() {
        return "FileUploadResp{" +
                "fileName='" + fileName + '\'' +
                ", filePath='" + filePath + '\'' +
                '}';
    }
}
