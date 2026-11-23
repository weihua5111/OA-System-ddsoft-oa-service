package org.flowengine.common.monitor.slow;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 慢请求 / 慢 SQL 记录（落库 + 查询 + 导出共用）。
 *
 * <p>20261117-chenweihua：字段设计的取舍是"让排查能一步走到根因"——
 * <ul>
 *   <li>{@code totalMs / sqlMs / otherMs} 三段耗时，直接看出时间花在 SQL 还是别处；</li>
 *   <li>{@code sqlCount} + {@code slowestMapper} + {@code slowestSql}，指向具体哪条语句；</li>
 *   <li>{@code sqlDetail} 明细（涵盖全部超阈值 SQL），支持"一条接口里 5 条 SQL 各多久"；</li>
 *   <li>{@code rootCause} 后端自动给出的推定结论，前端不用自己算；</li>
 *   <li>{@code traceId} 与日志系统同源，可反查完整链路。</li>
 * </ul>
 *
 * <p>注意：{@code sqlDetail} 落库为文本行（ms\trows\tmapper\tsql），不引入 JSON 依赖——
 * 监控表是纯旁路数据，不该为了嵌套结构把序列化框架耦合进来。
 */
@Data
@Accessors(chain = true)
public class SlowLogRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录类型：REQUEST 接口整体 / SQL 单条 SQL（无 HTTP 上下文） / CLIENT_TIMEOUT 浏览器超时 */
    public static final String TYPE_REQUEST = "REQUEST";
    public static final String TYPE_SQL = "SQL";
    public static final String TYPE_CLIENT_TIMEOUT = "CLIENT_TIMEOUT";

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String logType;

    private String traceId;

    private String uri;

    private String httpMethod;

    private Integer statusCode;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String username;

    private String clientIp;

    /** 命中方法：Controller 类名.方法名 */
    private String handler;

    private long totalMs;

    private long sqlMs;

    private long otherMs;

    private int sqlCount;

    private long slowestSqlMs;

    private String slowestMapper;

    private String slowestSql;

    private String rootCause;

    /** SQL 明细原始文本（每行：耗时ms\t行数\tmapper\tSQL），前端/导出解析展示 */
    private String sqlDetail;

    private LocalDateTime createTime;

    /** 解析后的明细（仅内存态，不落库、不参与 CSV 原始导出） */
    private transient List<SlowSqlDetail> details = new ArrayList<>();

    /** 单条慢 SQL 明细 */
    @Data
    @Accessors(chain = true)
    public static class SlowSqlDetail implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private long durationMs;

        private long rows;

        private String mapper;

        private String sql;

        private boolean failed;
    }
}
