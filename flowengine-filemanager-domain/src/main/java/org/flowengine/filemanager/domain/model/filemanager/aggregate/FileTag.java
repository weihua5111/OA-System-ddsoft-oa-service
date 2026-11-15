package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua：P2-08 文件标签领域聚合。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileTag {

    private Long id;

    private String tagName;

    private String color;

    private String createBy;

    private LocalDateTime createTime;

    private String tenantId;
}