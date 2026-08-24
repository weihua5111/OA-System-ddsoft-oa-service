package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 抄送阅读时间统计DTO
 * 
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CcReadTimeDTO {
    /** 抄送总数 */
    private long total;
    /** 已读数量 */
    private long readCount;
    /** 未读数量 */
    private long unreadCount;
    /** 平均阅读时长（分钟） */
    private double avgReadDurationMinutes;
    /** 阅读记录列表 */
    private List<ReadRecord> readRecords;

    /**
     * 阅读记录
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReadRecord {
        /** 抄送ID */
        private Long ccId;
        /** 流程实例ID */
        private String instId;
        /** 标题 */
        private String title;
        /** 抄送时间 */
        private LocalDateTime ccTime;
        /** 阅读时间 */
        private LocalDateTime readTime;
        /** 阅读时长（分钟） */
        private long durationMinutes;

        /**
         * 工厂方法
         */
        public static ReadRecord of(Long ccId, String instId, String title,
                LocalDateTime ccTime, LocalDateTime readTime, long durationMinutes) {
            return new ReadRecord(ccId, instId, title, ccTime, readTime, durationMinutes);
        }
    }

    /**
     * 创建空结果
     */
    public static CcReadTimeDTO empty() {
        return of(0, 0, 0, 0, List.of());
    }

    /**
     * 工厂方法
     */
    public static CcReadTimeDTO of(
            long total, 
            long readCount, 
            long unreadCount, 
            double avgReadDurationMinutes,
            List<ReadRecord> readRecords) {
        return new CcReadTimeDTO(total, readCount, unreadCount, avgReadDurationMinutes, readRecords);
    }
}