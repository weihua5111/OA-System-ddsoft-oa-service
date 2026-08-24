package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 文件DTO
 *
 * @author 陈伟华
 */
public class FileDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String fileName;
    private String filePath;

    public FileDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FileDTO that = (FileDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "FileDTO{id='" + id + "', fileName='" + fileName + "'}"; }
}
