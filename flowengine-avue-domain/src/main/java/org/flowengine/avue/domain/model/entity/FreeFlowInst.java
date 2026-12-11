package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 自由流实例实体（表 fe_avue_freeflow_inst）
 * Avue 自由流"邮件式人传人"的实例根，串行棒次由 seq 与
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

    // ==================== 纯规则（20261212 自应用层收进，文案与顺序逐字保持） ====================

    /** 去空白、去重（保持选择顺序——串行棒次顺序即用户勾选顺序） */
    public static List<String> normalizeUsers(List<String> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }
        return users.stream()
            .filter(s -> s != null && !s.isBlank())
            .map(String::trim)
            .distinct()
            .toList();
    }

    /**
     * 发起校验与创建缺省：校验顺序 登录用户→配置ID→业务定位→收件人，
     * 收件人须先经 normalizeUsers 归一化；status=open、seq 水位线=收件人数。
     * starterName 由应用层从登录上下文回填（实体不碰登录态）。
     */
    public static FreeFlowInst initForCreate(Long configId, String bizTable, String bizId,
                                             String title, String starter, List<String> receivers) {
        if (starter == null || starter.isBlank()) {
            throw new ServiceException("无法获取当前登录用户");
        }
        if (configId == null) {
            throw new ServiceException("配置ID不能为空");
        }
        if (bizTable == null || bizTable.isBlank() || bizId == null || bizId.isBlank()) {
            throw new ServiceException("业务数据定位信息缺失");
        }
        if (receivers == null || receivers.isEmpty()) {
            throw new ServiceException("收件人至少选择 1 人");
        }
        return new FreeFlowInst()
            .setConfigId(configId).setBizTable(bizTable).setBizId(bizId).setTitle(title)
            .setStarter(starter).setStatus("open").setSeq(receivers.size());
    }

    public boolean isOpen() {
        return "open".equals(status);
    }

    /** 与调用方原式 me.equals(starter) 同向：userId 为 null 时同样抛 NPE，不改既有边界语义 */
    public boolean isStarter(String userId) {
        return userId.equals(starter);
    }

    /** 只有被实例指针指向的棒次可办（未来棒次拒绝提前处理） */
    public void requireCurrentTask(Long taskId) {
        if (!taskId.equals(currentTaskId)) {
            throw new ServiceException("尚未轮到您处理");
        }
    }

    /**
     * 撤回守卫：发起人→实例 open→指针非空，顺序与文案逐字。
     * open 实例必有指针，指针为空说明数据异常，防御性拒绝避免误撤。
     */
    public void requireRecallable(String userId) {
        if (!isStarter(userId)) {
            throw new ServiceException("只有发起人可以撤回该流程");
        }
        if (!isOpen()) {
            throw new ServiceException("流程已结束，无法撤回");
        }
        if (currentTaskId == null) {
            throw new ServiceException("流程已结束，无法撤回");
        }
    }

    /**
     * 转交/退回接班人解析：returned 恒为发起人（不走归一化），
     * transferred 取归一化后的入参收件人；空则拒绝。
     */
    public List<String> resolveSuccessors(String nextAction, List<String> nextTargetUsers) {
        List<String> successors = "returned".equals(nextAction)
            ? List.of(starter)
            : normalizeUsers(nextTargetUsers);
        if (successors.isEmpty()) {
            throw new ServiceException("转交必须指定接棒人");
        }
        return successors;
    }
}
