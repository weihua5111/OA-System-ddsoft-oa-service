package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 附件持久化对象 - 对应 fe_wf_attachment 表
 */
@Data
@TableName("fe_wf_attachment")
public class AttachmentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文件ID */
    @TableField("file_id")
    private String fileId;

    /** 实例ID */
    @TableField("inst_id")
    private String instId;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** 流程ID */
    @TableField("proc_id")
    private String procId;

    /** 项目ID */
    @TableField("item_id")
    private String itemId;

    /** 登录名 */
    @TableField("login_name")
    private String loginName;

    /** 用户名 */
    @TableField("user_name")
    private String userName;

    /** 文件名 */
    @TableField("file_name")
    private String fileName;

    /** 文件URL */
    @TableField("file_url")
    private String fileUrl;

    /** 文件大小(字节) */
    @TableField("file_size")
    private Long fileSize;

    /** 上传时间 */
    @TableField("upload_time")
    private LocalDateTime uploadTime;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    public Long getId() {
        return id;
    }

    public String getFileId() {
        return fileId;
    }

    public String getInstId() {
        return instId;
    }

    public String getStepId() {
        return stepId;
    }

    public String getProcId() {
        return procId;
    }

    public String getItemId() {
        return itemId;
    }

    public String getLoginName() {
        return loginName;
    }

    public String getUserName() {
        return userName;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public LocalDateTime getUploadTime() {
        return uploadTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }
}
