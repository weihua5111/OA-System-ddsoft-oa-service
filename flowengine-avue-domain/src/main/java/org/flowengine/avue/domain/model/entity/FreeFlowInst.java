package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自由流实例实体（表 fe_avue_freeflow_inst）
 * 20261003-chenweihua：Avue 自由流"邮件式人传人"的实例根，串行棒次由 seq 与
 * currentTaskId 指针表达；与 Flowable 零耦合，不引用流程引擎的任何数据表。
 * id 用雪花并序列化为字符串，口径对齐同模块 AvueConfig（防 JS 精度丢失）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_freeflow_inst")
public class FreeFlowInst implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 来源 Avue 表格配置 id */
    private Long configId;

    /** 业务物理表名（apply 时由请求携带；B6 绑定端点就绪后可由服务端从绑定表解析） */
    private String bizTable;

    /** 业务行 id（对应渲染页 rowId） */
    private String bizId;

    private String title;

    /** 发起人用户 id（权限判定与退回语义的锚点） */
    private String starter;

    private String starterName;

    /** open=流转中 done=全部棒次完成 cancel=已拒绝 recalled=发起人撤回
     *  （退回是任务态，实例保持 open、current 指向发起人任务） */
    private String status;

    /** 当前待处理任务 id；handle 的 CAS 校验锚（防并发双处理） */
    private Long currentTaskId;

    /**
     * 已分配棒次水位线（下一条新注入棒次的 seq = 该值 + 1）；
     * "当前是哪一棒"由 currentTaskId 指向，不要用本字段判断当前棒次
     */
    private Integer seq;

    private LocalDateTime createTime;

    private LocalDateTime finishTime;

    private Integer delFlag;
}
