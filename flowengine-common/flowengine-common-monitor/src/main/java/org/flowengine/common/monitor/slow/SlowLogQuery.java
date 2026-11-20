package org.flowengine.common.monitor.slow;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 慢日志查询条件（GET/POST 共用，Spring 按表单/查询参数绑定）。
 *
 * <p>20261117-chenweihua：默认按 {@code totalMs} 倒序，前端"按顺序排序慢的记录"即默认视图，
 * 无需在页面上再点一次排序。
 */
@Data
public class SlowLogQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** REQUEST / SQL，空表示全部 */
    private String logType;

    /** 最小耗时（ms），空表示不限 */
    private Long minMs;

    /**
     * 请求内 SQL 条数精确过滤，空表示不限。
     *
     * <p>20261118：用于汇总卡片下钻——"零 SQL 慢接口"传 0 即可直接查到
     * log_type=REQUEST 且 sql_count=0 的记录，不需要前端把全量数据拉回来再过滤。</p>
     */
    private Integer sqlCount;

    /** 接口/URI 关键字（模糊匹配 uri 与 handler） */
    private String keyword;

    /** 用户关键字（账号或显示名） */
    private String username;

    /** traceId 精确匹配 */
    private String traceId;

    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private int pageNum = 1;

    private int pageSize = 10;

    /** 分页结果封装 */
    @Data
    public static class Page implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private List<SlowLogRecord> rows;

        private long total;

        private int pageNum;

        private int pageSize;
    }
}
