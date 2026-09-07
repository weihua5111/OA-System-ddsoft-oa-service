package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件分享用户聚合根
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件分享用户领域模型
 */
@Data
@Builder
public class FileShareUser {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 分享ID
     */
    private Long shareId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 阅读标记（0-未读，1-已读）
     */
    private Integer readFlag;

    /**
     * 租户编码
     */
    private String tenantCode;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标记（0-正常，1-删除）
     */
    private String delFlag;
}
