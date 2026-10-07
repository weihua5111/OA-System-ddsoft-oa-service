package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单优先级自动判定规则。
 * 20261007-chenweihua：对应 fe_rsv_ticket_prio_rule。
 *
 * <p><b>解决的问题</b>：报修时若让报修人自己选优先级，他一定选最高——
 * 于是所有人都是 P1，SLA 全部按最严的时限考核，指标失去区分度。
 * 规则化自动判定（影响人数多 / VIP 客户 / 生产环境→ P1）才让优先级有信息量。
 *
 * <p><b>多规则命中的处理</b>：取<b>最高优先级</b>（P 值最小者）。
 * 反过来取最低等于「只要有一条规则说不严重就不严重」，
 * 那规则就失去了兜底意义——攻击者只需避开那一条就能把 P1 降成 P3。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_ticket_prio_rule")
public class FeRsvTicketPrioRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /**
     * 所属服务；为空表示全局规则，对所有工单生效。
     * 与 SLA 策略同一套「服务级优先、全局兜底」的解析逻辑。
     */
    private Long serviceId;

    /**
     * 参与判定的表单字段编码，如 impact（影响人数）、customer_level（客户等级）、env（环境）。
     * 用字段编码而非字段名，字段改名不会让规则失效。
     */
    private String fieldCode;

    /** 比较符：gt 大于 / ge 大于等于 / eq 等于 / in 属于 / contains 包含 */
    private String operator;

    /**
     * 比较值。in 算子下为逗号分隔的多值（{@code 1,2,3}），其余算子为单值。
     * 统一存成字符串而不是分列（value_num/value_str/...），
     * 因为算子种类会随需求增加，分列就得不断加列，而比较本质都是字符串比较。
     */
    private String value;

    /**
     * 命中后赋予的优先级 P1~P4。
     * 判定逻辑取所有命中规则中 P 值最小者，字符串比较即可（位数一致）。
     */
    private String targetPrio;

    /** 执行顺序，数值小的先判定；同优先级时用于决定日志记录顺序 */
    private Integer sort;

    /** 是否启用：0 启用 / 1 停用。用enabled 而非 status，与本域其他表的 status 命名保持一致 */
    private String enabled;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}