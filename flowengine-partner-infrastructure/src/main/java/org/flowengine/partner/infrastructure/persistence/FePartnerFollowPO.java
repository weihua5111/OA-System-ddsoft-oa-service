package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴跟进记录持久化对象（fe_partner_follow）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * create_time 即契约「跟进时间 createTime」；next_time 是 timestamp 列；remark 列不在对外形状，不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_follow")
public class FePartnerFollowPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String followType;

    private String content;

    private String nextPlan;

    private LocalDateTime nextTime;

    private String followerName;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    /** 契约 createTime（跟进时间）映射此列 */
    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}