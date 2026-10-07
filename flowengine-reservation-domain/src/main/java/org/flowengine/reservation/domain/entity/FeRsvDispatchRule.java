package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 派单规则。
 * 20261007-chenweihua：对应 fe_rsv_dispatch_rule，一个服务可配多条，按 priority 依次尝试。
 *
 * <p><b>一条服务配多条规则而非一条</b>：现实派单往往带兜底。
 * 例如「先按技能匹配 → 技能匹配不上按负载最低 → 负载都满了转人工」，
 * 写成一条规则里的数组会导致「前面某个条件不满足时后面条件是否还继续判断」难以表达；
 * 拆成多条带 priority 的规则后，兜底关系由数据本身表达，代码只负责按序执行，
 * 新增一种派单策略不必改代码。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_dispatch_rule")
public class FeRsvDispatchRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    /** 规则名称，后台展示用，如「技能匹配-优先」 */
    private String name;

    /** 派单方式：manual 手动 / auto 自动 / pool 抢单池 */
    private String mode;

    /** 派单策略：skill_match 能力匹配 / least_load 负载最低 / round_robin 轮流 / fixed 指定 / pool_claim 抢单 */
    private String strategy;

    /**
     * 匹配标签 JSON：要求资源具备的标签（能力/区域/等级）。
     * 落 jsonb 而非关联表：标签是多维且可组合的（skill: cardiology + level: senior），
     * 标签主数据在 fe_rsv_resource_tag，本字段只声明「这条规则要哪些标签」，
     * 用 jsonb 表达一次即可，无需为每条规则插 N 行关联记录。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String matchTags;

    /** 指定资源 ID：strategy=fixed 时直接派给该资源，不再做能力/负载判断 */
    private Long fixedResourceId;

    /**
     * 规则链 JSON：多级派单的顺序与条件，如
     * {@code [{"step":1,"strategy":"skill_match"},{"step":2,"strategy":"least_load"}]}。
     * 落 jsonb 是因为链条长度不定、每步参数结构不同（有的带超时、有的带权重）。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String ruleChain;

    /** 单资源每日最多承接单数（0=不限），防把单全压给一个人 */
    private Integer maxDailyPerResource;

    /** 派单响应超时（分钟）：超时未响应则自动顺延给下一位 */
    private Integer timeoutMin;

    /** 最大顺延次数：顺延到第 N 次仍无人接则走 fallback_mode */
    private Integer deferTimes;

    // ===== 抢单池 =====

    /** 抢单池开关 */
    private String claimPoolEnabled;

    /** 抢单资格口径：service 符合服务条件即可抢 / skill 需具备指定技能 / level 需达到等级 */
    private String claimQualifyRule;

    /** 领取时限（分钟）：抢单后须在此时限内响应，超时释放给下一人 */
    private Integer claimMinutes;

    /** 每人最多抢单数（0=不限），防一个人瞬间抢光 */
    private Integer claimMaxPerPerson;

    /** 超时释放方式：expire 自动释放 / manual 需人工收回 */
    private String claimReleaseMode;

    /** 兜底方式：to_manual 转人工 / to_pool 放回池中 / to_cancel 取消订单 */
    private String fallbackMode;

    /**
     * 轮流派单的游标。
     * 落在数据库而非内存：多实例部署时内存游标会各自为政，同一个人被连派三次，
     * 而「负载均衡」正是轮流派单要解决的问题。
     */
    private Long cursorValue;

    /** 规则启用状态 */
    private String enabled;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
