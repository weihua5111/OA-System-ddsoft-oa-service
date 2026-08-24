package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA任务附件PO
 */
@Data
@TableName("fe_oa_task_attachment")
public class OaTaskAttachmentPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("task_id")
    private String taskId;

    @TableField("file_name")
    private String fileName;

    @TableField("file_url")
    private String fileUrl;

    @TableField("file_size")
    private Long fileSize;

    @TableField("file_type")
    private String fileType;

    @TableField("upload_by")
    private String uploadBy;

    @TableField("upload_time")
    private LocalDateTime uploadTime;

    @TableField("del_flag")
    private String delFlag;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    // Controller 别名方法
    private String filePath;
    private String fileExt;
    private String attachType;
    private String thumbnailUrl;

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public String getFileExt() { return fileExt; }
    public void setFileExt(String fileExt) { this.fileExt = fileExt; }
    public String getAttachType() { return attachType; }
    public void setAttachType(String attachType) { this.attachType = attachType; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    // Controller 需要的 sort 方法
    private Integer sort;
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
