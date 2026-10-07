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
 * SLA 策略。
 * 20261007-chenweihua：对应 fe_rsv_sla_policy。ITIL 的双时钟是本表的核心——
 * 「多久内响应」和「多久内解决」是两个独立承诺，必须分别计时、分别预警。
 *
 * <p><b>为什么必须拆成两个时钟</b>：真实工单里「已经响应但还没解决」是常态
 * （工程师已到场，配件要等）。若只用一个「解决时限」，响应超时会被淹没在解决倒计时里，
 * 运维看到「还有 20 小时超时」时，用户已经等了一整天没人理，这正是工单系统最常见的投诉来源。
 *拆开后两张倒计时各自独立预警，该叫人的时候叫人。
 *
 * <p><b>时钟口径</b>（clock_type）：
 * dual 双时钟（响应与解决分别计时，响应完成后解决时钟才起算）；
 * single 单时钟（从受理起算一个总时限）；pause_on_suspend 挂起即暂停。
 *
 * <p><b>business_hour_only=1 时</b>只在工作时间计时，周末与节假日顺延——
 * 不能要求客服周末也计时，否则每逢周五下班所有工单立刻变红，预警就失效了。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_sla_policy")
public class FeRsvSlaPolicy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 策略编码，业务侧按编码引用而非按主键——主键跨环境不一致 */
    private String code;

    /**
     * 所属服务；为空表示全局策略，供所有服务兜底。
     * 有值则该服务的工单优先用自己的策略，为空才落到全局——
     * 「服务级优先、全局兜底」比反过来更符合运营直觉。
     */
    private Long serviceId;

    /** 适用优先级：为空表示适用于全部优先级；有值则只对该优先级生效 */
    private String priority;

    /**
     * 首次响应时限（分钟）。
     * 0 表示不对响应时限做要求。只配一个时钟是常见做法——
     * 自助服务类工单只管解决不管响应。
     */
    private Integer firstResponseMin;

    /** 解决时限（分钟），语义同 firstResponseMin */
    private Integer resolveMin;

    /** 时钟类型：dual 双时钟 / single 单时钟 / pause_on_suspend 挂起暂停 */
    private String clockType;

    /**
     * 是否只在工作时间计时：1 是 / 0 否。
     * 见类注释：不能要求客服周末计时，否则预警每周五下班即失效。
     */
    private String businessHourOnly;

    /**
     * 预警阈值百分比（1-99）。
     * 80 表示过了 80% 时长就预警，而不是到点才告警——
     * 到点才告警时已经来不及处置了，留出余量才有意义。
     */
    private Integer warnRatio;

    /**
     * 预警通知对象 JSON：{@code [{"type":"user","id":123},{"type":"role","id":2}]}。
     * 落jsonb 因为接收方类型不定且条数不定。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String warnTo;

    /**
     * 逐级升级链JSON：{@code [{"afterMin":60,"toType":"role","toId":2,"level":1}]}。
     * 升级链表达的是「超时后找谁」：逐级往上，直到有人接手。
     * 用有序数组而非多行记录，因为升级是严格的线性顺序，顺序本身就是语义。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String escalateTo;

    /**
     * 等待客户回复时是否暂停计时：1 暂停 / 0 不暂停。
     * 默认暂停是有业务依据的——等客户拿资料的这段时间算在SLA 里，
     * 会导致所有需要客户配合的工单必然超时，指标失去意义。
     */
    private String suspendOnWait;

    private String status;

    private String remark;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 本策略是否至少配了一个时限。
     * 20261007-chenweihua：两个时钟都为 0 的策略等于没有 SLA，
     * 却会出现在「已配置策略」的列表里，运维以为配好了实际没人管。
     * 保存时用它挡住这种无效配置。
     */
    public boolean hasAnyLimit() {
        return (firstResponseMin != null && firstResponseMin > 0)
                || (resolveMin != null && resolveMin > 0);
    }
}