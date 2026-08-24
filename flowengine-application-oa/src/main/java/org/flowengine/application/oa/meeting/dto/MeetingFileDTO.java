package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议文件DTO
 *
 * @author 陈伟华
 */
public class MeetingFileDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String fileName;
    private String filePath;

    public MeetingFileDTO() {}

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
        MeetingFileDTO that = (MeetingFileDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "MeetingFileDTO{id='" + id + "', fileName='" + fileName + "'}"; }
}
