package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文件预览缓存（domain 模型）。
 *
 * <p>仅覆盖预览服务写入与读取的字段，避免把持久化表的全部列暴露到 application 层。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilePreviewCache {

    private Long id;

    private Long fileId;

    private String sourceSuffix;

    private String cachePath;

    private String pageRange;

    private String sourceHash;

    private Integer hitCount;

    private LocalDateTime createTime;
}
