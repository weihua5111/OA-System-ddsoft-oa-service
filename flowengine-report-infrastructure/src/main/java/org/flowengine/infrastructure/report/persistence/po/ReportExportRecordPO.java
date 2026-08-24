package org.flowengine.infrastructure.report.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDateTime;

/**
 * 报表导出记录持久化对象
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("fe_report_export_record")
public class ReportExportRecordPO {

    /**
     * 导出记录ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long exportId;

    /**
     * 报表ID
     */
    private Long reportId;

    /**
     * 报表名称
     */
    private String reportName;

    /**
     * 导出格式
     */
    private String exportFormat;

    /**
     * 导出文件路径
     */
    private String filePath;

    /**
     * 导出文件名称
     */
    private String fileName;

    /**
     * 导出文件大小（字节）
     */
    private Long fileSize;

    /**
     * 导出参数
     */
    private String exportParams;

    /**
     * 导出状态
     */
    private String exportStatus;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 导出耗时（毫秒）
     */
    private Long duration;

    /**
     * 导出用户ID
     */
    private Long userId;

    /**
     * 导出用户名
     */
    private String userName;

    /**
     * IP地址
     */
    private String ipAddress;

    /**
     * 浏览器UA
     */
    private String userAgent;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 完成时间
     */
    private LocalDateTime finishTime;

    /**
     * 删除标记
     */
    @TableLogic
    private Boolean delFlag;
}