package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Office 转 PDF 记录（domain 模型）。
 *
 * <p>字段与 infrastructure 的 {@code FeOfficePdfConversionPO} 中由转换器写入的部分一一对应，
 * 使 application 层不再依赖 PO；其余字段（页码、文件大小、用户等）由其他写入方维护，
 * 不纳入本聚合，避免端口暴露无关结构。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfficePdfConversion {

    /** 主键，insert 后由持久化层回填 */
    private Long id;

    /** 转换任务号 */
    private String taskId;

    /** 源文件ID */
    private Long sourceFileId;

    /** 源文件地址 */
    private String sourceFileUrl;

    /** 转换后的 PDF 地址；对应表字段 target_file_url */
    private String targetPdfUrl;

    /** 转换状态：converting / completed / failed */
    private String conversionStatus;

    /** 失败原因 */
    private String errorMsg;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
