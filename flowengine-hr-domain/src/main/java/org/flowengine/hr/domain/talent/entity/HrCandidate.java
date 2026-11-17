package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 候选人（表 hr_candidate，V20261117_11）。
 * 20261117-chenweihua：涉隐私仅 REC 码可见由应用层控制；blacklistHit 按手机命中 P0 hr_blacklist（CA1 边界靶）；
 * 可沉淀人才库 hr_talent（talentId 未沉淀 DTO 空串，落 null 应用层互映射）；
 * 契约 createTime 落公共列（实体公共列照 B1/B2 加 @JsonIgnore，出参由应用层组装）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_candidate")
public class HrCandidate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 候选人姓名（契约 name） */
    private String name;

    /** 手机号（契约 phone；黑名单命中比对键） */
    private String phone;

    /** 邮箱（契约 email） */
    private String email;

    /** 来源渠道（契约 channel，种子中文枚举逐字）：内推 / 猎头 / 招聘网站 / 校园招聘 */
    private String channel;

    /** 标签数组 JSON 文本（契约 tags string[]，如 ["高潜","经验丰富"]），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String tags;

    /** 简历附件地址（契约 resumeUrl；空串=未上传，原样存取不转 null） */
    private String resumeUrl;

    /** 黑名单命中标记（契约 blacklistHit:boolean；手机命中 P0 hr_blacklist 即 true，判定由应用层） */
    private Boolean blacklistHit;

    /** 沉淀人才库 hr_talent.id（契约 talentId；未沉淀 DTO 空串，落 null 应用层互映射） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long talentId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
