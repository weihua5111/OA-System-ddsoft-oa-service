package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 外部集成持久化对象（fe_partner_integration，迁移 51）。
 * 雪花主键；附录 A.100.19 未列 version、无 partner_id ⇒ 无 @Version，update 不做乐观锁。零 XML、零裸 SQL。
 * last_sync_at 是 timestamp 列（demo 时间粒度 yyyy-MM-dd HH:mm），用 LocalDateTime 落库；
 * status 列存种子 nominal 值留痕，输出经 judgeStatus 派生；sync_count/fail_count bigint。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_integration")
public class FePartnerIntegrationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String kind;

    private String name;

    private String direction;

    private String status;

    private String frequency;

    private LocalDateTime lastSyncAt;

    private Long syncCount;

    private Long failCount;

    private String endpoint;

    private Boolean enabled;

    private String owner;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}