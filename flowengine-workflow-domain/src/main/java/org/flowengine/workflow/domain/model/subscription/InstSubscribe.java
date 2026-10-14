package org.flowengine.workflow.domain.model.subscription;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例订阅领域模型 - 对应 fe_wf_inst_subscribe 表
 * <p>
 * 字段与 {@code InstSubscribePO} 逐字同名同序。
 * <p>
 * <b>与 {@link WfSubscribe} 不是同一张表</b>：{@code WfSubscribe} 落 fe_wf_subscribe
 * （按流程定义 procKey 的静态订阅，带 userName 等扩展字段）；本模型落 fe_wf_inst_subscribe
 * （按流程实例 instId 的动态订阅，含 expireTime 过期机制），二者语义不同，不可合并。
 * <p>
 * <b>JSON 契约</b>：原调用点 {@code SubscribeController.getSubscribeList} 把本列表整体塞进
 * {@code data.put("list", list)} 由 Jackson 直接序列化给前端，故字段集与顺序必须与原 PO 一致，
 * 不可增删。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstSubscribe {

    /** 主键 */
    private Long id;

    /** 实例ID */
    private String instId;

    /** 用户ID */
    private String userId;

    /** 订阅类型: all-全部动态, comment-仅评论, status-状态变更 */
    private String subscribeType;

    /** 订阅时间 */
    private LocalDateTime subscribeTime;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
