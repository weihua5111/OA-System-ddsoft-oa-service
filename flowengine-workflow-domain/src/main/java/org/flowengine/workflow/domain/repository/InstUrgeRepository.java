package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstUrge;

/**
 * 流程催办仓储接口（domain 端口，对应 fe_wf_inst_urge 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 SendMsgApplicationService 对 infrastructure
 * InstUrgeMapper/InstUrgePO 的依赖收敛为领域语义，
 * 入参用领域模型 {@link InstUrge}。只放当前真正被调用的方法。
 *
 * <p>本表带 {@code @TableLogic} 逻辑删除，逻辑删除语义由 infrastructure 侧适配器决定。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface InstUrgeRepository {

    /**
     * 新增一条催办记录。
     * <p>等价替换原 {@code InstUrgeMapper.insert}：MyBatis-Plus BaseMapper 语义原样转发
     * （id 由 ASSIGN_ID 生成、仅插入非 null 字段），不追加任何默认值加工。
     *
     * @param urge 待写入的催办记录（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstUrge urge);
}
