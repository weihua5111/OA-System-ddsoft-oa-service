package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import org.flowengine.partner.domain.enums.PartnerSourceEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴主档（契约 01 卷资源 info，表 fe_partner）。
 * 伙伴是伙伴关系管理的核心主体，status 是生命周期状态机
 * （potential→registered→auditing→qualified→frozen→blacklisted→exited），
 * 流转只能经专用接口 POST /partner/info/status（必带原因、写 change_log），
 * 通用编辑不碰 status。
 *
 * <p><b>roles / tagIds / categoryIds 落 text 列而不是关联表</b>（契约 00 卷 §4：JSON 一律 text）：
 * 角色随主档整体读写，不存在独立生命周期；每个角色带自己的 grade（按角色独立评级）。
 * 对外形状是数组 —— 必须挂 {@link JsonTextSerializer}，否则前端拿到的是带引号的 JSON 文本，
 * {@code roles.map()} 直接抛「map is not a function」。
 *
 * <p><b>日期字段用 String 承接</b>：契约规定日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss，
 * 字符串承接 + Converter 显式解析，格式口径不依赖 Jackson 的全局日期配置。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>；表映射在 infrastructure 侧的 FePartnerPO + Converter。
 * 审计列（del_flag/tenant_id/create_by 等）由后端自行维护，@JsonIgnore 不进对外 DTO（附录 A.0）。
 */
@Data
@Accessors(chain = true)
public class FePartner implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴编号，服务端生成「HB」+雪花，业务唯一 */
    private String partnerNo;

    private String name;

    private String shortName;

    /** 统一社会信用代码，未删除记录内唯一 */
    private String creditCode;

    private String legalPerson;

    /** 注册资本，单位万元 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal registerCapital;

    /** 成立日期，yyyy-MM-dd */
    private String establishDate;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String address;

    private String website;

    /** partner_status 枚举：potential/registered/auditing/qualified/frozen/blacklisted/exited */
    private String status;

    /** partner_source 枚举：manual/import/invite/portal */
    private String source;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    /** 角色列表 JSON 文本 [{type, grade, status, qualifiedDate, isTemporary?, expireDate?}] */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String roles;

    /** 标签 id 数组 JSON 文本 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String tagIds;

    /** 分类 id 数组 JSON 文本 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String categoryIds;

    /** 最后跟进时间，yyyy-MM-dd HH:mm:ss；系统维护（跟进记录写入时更新），不接受客户端入参 */
    private String lastFollowTime;

    /** 年度合作金额，单位万元 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal annualAmount;

    /** 风险评分 0~100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer riskScore;

    /**
     * 银行账号（敏感字段，迁移 26 新增列）。
     * 变更只能走 sensitiveChange 双人复核 + 冷静期，通用编辑不碰；
     * 附录 A info 无此字段，DTO 附加输出、前端忽略未知字段（01 卷 §1.8）。
     */
    private String bankAccount;

    /** 乐观锁版本号：新建置 1，修改必带，不匹配报「数据已被其他会话修改，请刷新后重试」 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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

    // ==================== 领域规则（原主档应用服务私有方法，行为与文案逐字不变） ====================

    /** 状态与来源枚举校验（创建用）：先状态后来源，顺序不可换；非法值报中文业务异常 */
    public void validateStatusAndSource() {
        if (!PartnerStatusEnum.isValid(status)) {
            throw new ServiceException("状态取值非法：" + status);
        }
        if (!PartnerSourceEnum.isValid(source)) {
            throw new ServiceException("来源取值非法：" + source);
        }
    }

    /** 风险评分归一：null 取默认值（默认值也缺按 0），越界报中文业务异常 */
    public static Integer normalizeRiskScore(Integer score, Integer fallback) {
        if (score == null) {
            return fallback == null ? 0 : fallback;
        }
        if (score < 0 || score > 100) {
            throw new ServiceException("风险评分必须在 0 ~ 100 之间");
        }
        return score;
    }
}