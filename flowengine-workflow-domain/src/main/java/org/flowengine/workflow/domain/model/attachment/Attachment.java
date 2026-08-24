package org.flowengine.workflow.domain.model.attachment;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 附件领域模型
 * 
 * 附件是流程实例的附属资源，包含文件元素数据信息
 * 遵循 DDD 聚合根模式，提供业务方法而非直接操作属性
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Attachment {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 文件ID（UUID）
     */
    private String fileId;

    /**
     * 流程实例ID
     */
    private String instId;

    /**
     * 步骤ID
     */
    private String stepId;

    /**
     * 流程定义ID
     */
    private String procId;

    /**
     * 项目ID
     */
    private String itemId;

    /**
     * 上传人登录名
     */
    private String loginName;

    /**
     * 上传人用户名
     */
    private String userName;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件URL
     */
    private String fileUrl;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 上传时间
     */
    private LocalDateTime uploadTime;

    /**
     * 删除标志：0-正常，1-已删除
     */
    private Integer delFlag;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 删除标志常量
     */
    public static final int DEL_FLAG_NORMAL = 0;
    public static final int DEL_FLAG_DELETED = 1;

    /**
     * 检查附件是否已删除
     * 
     * @return true 表示已删除
     */
    public boolean isDeleted() {
        return delFlag != null && delFlag == DEL_FLAG_DELETED;
    }

    /**
     * 检查附件是否有效
     * 
     * @return true 表示有效
     */
    public boolean isValid() {
        return !isDeleted() && fileId != null && !fileId.isBlank();
    }

    /**
     * 检查是否为流程附件
     * 
     * @return true 表示是流程附件（有实例ID）
     */
    public boolean isProcessAttachment() {
        return instId != null && !instId.isBlank();
    }

    /**
     * 标记为已删除
     */
    public void markAsDeleted() {
        this.delFlag = DEL_FLAG_DELETED;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 恢复删除状态
     */
    public void restore() {
        this.delFlag = DEL_FLAG_NORMAL;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 获取文件大小描述
     * 
     * @return 格式化的文件大小
     */
    public String getFileSizeDescription() {
        if (fileSize == null) {
            return "0 B";
        }
        if (fileSize < 1024) {
            return fileSize + " B";
        }
        if (fileSize < 1024 * 1024) {
            return String.format("%.2f KB", fileSize / 1024.0);
        }
        if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", fileSize / (1024.0 * 1024));
        }
        return String.format("%.2f GB", fileSize / (1024.0 * 1024 * 1024));
    }

    /**
     * 获取文件扩展名
     * 
     * @return 扩展名（不含点）
     */
    public String getFileExtension() {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
    }

    /**
     * 检查是否为图片文件
     * 
     * @return true 表示是图片
     */
    public boolean isImage() {
        String ext = getFileExtension();
        return "jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext) 
                || "gif".equals(ext) || "bmp".equals(ext) || "webp".equals(ext);
    }

    /**
     * 检查是否为文档文件
     * 
     * @return true 表示是文档
     */
    public boolean isDocument() {
        String ext = getFileExtension();
        return "doc".equals(ext) || "docx".equals(ext) || "xls".equals(ext) 
                || "xlsx".equals(ext) || "pdf".equals(ext) || "txt".equals(ext);
    }
}
