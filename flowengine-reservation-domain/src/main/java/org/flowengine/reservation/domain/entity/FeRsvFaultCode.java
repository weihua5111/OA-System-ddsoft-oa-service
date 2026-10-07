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
 * 故障分类树。
 * 20261007-chenweihua：对应 fe_rsv_fault_code。
 *
 * <p><b>为什么用树而不是一张平表加类型字段</b>：故障分类天然分层
 * （硬件故障 / 打印设备 / 卡纸），层次带来两种真实需求——
 * 一是统计要能按任一层汇总（「所有打印设备故障占比」不能靠LIKE 前缀拼），
 * 二是排班要能按类派给对口的工程师。树结构直接承载这两个语义。
 *
 * <p><b>default_sla_id 的价值</b>：不同故障的解决时限差异极大
 * （卡纸 30 分钟，主板损坏 4 小时），让每类故障绑自己的 SLA，
 * 受理时按所选故障码查一次即可确定时限，不必让受理人凭经验估。
 * 故障码缺失时落到服务级 SLA（见 FeRsvSlaPolicy 的服务级优先、全局兜底）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_fault_code")
public class FeRsvFaultCode implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 父节点；为空表示一级分类。
     * 用 parentId 而非 path：故障分类层级浅（三四级足够），自连接足够，
     * 冗余路径反而带来移动节点时的批量更新问题。
     */
    private Long parentId;

    /** 编码，唯一，如 P-CARD（打印机-卡纸） */
    private String code;

    private String name;

    /**
     * 默认 SLA 策略；为空表示沿用服务级 SLA。
     * 挂在故障码上而不是工单上，是为了让「选了这个故障」直接决定时限，
     * 受理人不需要额外判断。
     */
    private Long defaultSlaId;

    /** 报修提示，如「请附上卡纸照片」「请先重启一次再报修」，能显著降低无效工单 */
    private String hint;

    /** 同级排序 */
    private Integer sort;

    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 是否为一级分类 */
    public boolean isRoot() {
        return parentId == null;
    }
}