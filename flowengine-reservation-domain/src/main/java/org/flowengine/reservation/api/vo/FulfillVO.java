package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 履约信息出参（服务记录 + 服务结果 + 附件）。
 * 20261007-chenweihua：详情页与受约人执行页共用同一份数据，
 * 因此一次返回三段而不是三个接口——执行页要在同一屏里看到「我填了什么」与「结果是什么」，
 * 分三次请求会让页面出现三段先后刷新的抖动。
 */
@Data
@Schema(description = "履约信息")
public class FulfillVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "服务记录主键")
    private String recordId;

    @Schema(description = "服务表单内容快照")
    private String serviceData;

    @Schema(description = "实际开始时间")
    private LocalDateTime actualStartTime;

    @Schema(description = "实际结束时间")
    private LocalDateTime actualEndTime;

    @Schema(description = "时长（分钟），服务端按起止时间计算")
    private Integer durationMinutes;

    @Schema(description = "服务地点")
    private String place;

    @Schema(description = "参与人")
    private String participants;

    @Schema(description = "过程记录")
    private String processNote;

    @Schema(description = "异常标记")
    private String abnormalFlag;

    @Schema(description = "异常说明")
    private String abnormalReason;

    @Schema(description = "服务记录状态 draft/submitted")
    private String recordStatus;

    @Schema(description = "结果主键")
    private String resultId;

    @Schema(description = "结果类型")
    private String resultType;

    @Schema(description = "结果摘要")
    private String resultSummary;

    @Schema(description = "结构化结果")
    private String resultDetail;

    @Schema(description = "费用金额")
    private BigDecimal costAmount;

    @Schema(description = "结果确认状态 pending/confirmed/rejected")
    private String confirmStatus;

    @Schema(description = "结果驳回原因")
    private String rejectReason;

    @Schema(description = "附件")
    private List<AttachmentVO> attachments;

    /** 附件条目 */
    @Data
    @Schema(description = "附件条目")
    public static class AttachmentVO implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "附件主键")
        private String id;

        @Schema(description = "业务类型")
        private String bizType;

        @Schema(description = "oss 主键")
        private String ossId;

        @Schema(description = "文件名")
        private String fileName;

        @Schema(description = "访问地址")
        private String fileUrl;

        @Schema(description = "文件类型")
        private String fileType;

        @Schema(description = "文件大小")
        private Long fileSize;
    }
}
