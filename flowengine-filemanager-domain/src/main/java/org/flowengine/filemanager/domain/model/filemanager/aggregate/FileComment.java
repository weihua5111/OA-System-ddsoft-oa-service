package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P2-07 文件评论领域聚合。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileComment {

    private Long id;

    private Long fileId;

    private Long parentId;

    private String content;

    private String atUsers;

    private String createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantId;
}