package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 日程。
 * 20261026-chenweihua：日程与任务的最大差别是「有确定的起止时间点」，
 * 因此日历视图按 start_time 定位到某一天，列表的日期区间筛选也落在 start_time 上。
 *
 * <p>本实体是纯 POJO，不带任何 MyBatis 注解；表映射在 infrastructure 侧的 PO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmSchedule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花 ID 超过 JS 安全整数，必须以字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 日程标题 */
    private String title;

    /** 日程类型（会议 / 拜访 / 培训等，取值由业务方约定） */
    private String scheduleType;

    /** 开始时间，日历定位与日期区间筛选都基于它 */
    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** not_started 未开始 / doing 执行中 / timeout 已超时 / finished 已结束 / cancelled 已取消 */
    private String status;

    private String location;

    private String content;

    /** 提醒方式 */
    private String remindType;

    private Long creatorId;

    private String creatorName;

    /** 日程归属人，列表按它收敛 */
    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
