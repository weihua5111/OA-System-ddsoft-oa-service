package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_avue_freeflow_inst 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_inst")
public class FreeFlowInstPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 来源 Avue 表格配置 id */
    private Long configId;

    /** 业务物理表名（apply 时由请求携带） */
    private String bizTable;

    /** 业务行 id（对应渲染页 rowId） */
    private String bizId;

    private String title;

    /** 发起人用户 id（权限判定与退回语义的锚点） */
    private String starter;

    private String starterName;

    /** open=流转中 done=全部棒次完成 cancel=已拒绝 recalled=发起人撤回 */
    private String status;

    /** 当前待处理任务 id；handle 的 CAS 校验锚（防并发双处理） */
    private Long currentTaskId;

    /** 已分配棒次水位线（下一条新注入棒次的 seq = 该值 + 1） */
    private Integer seq;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;

    private Integer delFlag;
}
