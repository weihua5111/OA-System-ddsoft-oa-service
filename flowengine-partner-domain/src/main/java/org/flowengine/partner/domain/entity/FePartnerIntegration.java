package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 外部集成接口（契约 05 卷 §5.9 专项族 integration，表 fe_partner_integration，迁移 51）。
 * 20261116-chenweihua：种子 6 条 it01–it06（id 9231–9236），运行期手动同步累加 syncCount。
 *
 * <p>纯 POJO；对外字段以附录 A.100.19 为准
 * （id/kind/name/direction/status/frequency/lastSyncAt/syncCount/failCount/endpoint/enabled/owner）。
 * 附录未列 version、无 partnerId ⇒ 无 version 字段、PO 无 @Version、update 不做乐观锁。
 * status 输出经 PartnerIntegrationCalc.judgeStatus 派生（种子列仅留痕）；
 * lastSyncAt 时间粒度 yyyy-MM-dd HH:mm，String 承接，PO timestamp 列；syncCount/failCount Long。
 */
@Data
@Accessors(chain = true)
public class FePartnerIntegration implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** integration_kind：erp/srm/tax/bank/crm/wms */
    private String kind;

    /** 接口名称 */
    private String name;

    /** sync_direction：pull/push/both */
    private String direction;

    /** integration_status：connected/degraded/disconnected/paused（输出派生） */
    private String status;

    /** 同步频率描述 */
    private String frequency;

    /** 最近同步时间 yyyy-MM-dd HH:mm */
    private String lastSyncAt;

    /** 累计同步条数 */
    private Long syncCount;

    /** 累计失败条数 */
    private Long failCount;

    /** 外部端点 URL */
    private String endpoint;

    /** 是否启用 */
    private Boolean enabled;

    /** 负责人 */
    private String owner;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}