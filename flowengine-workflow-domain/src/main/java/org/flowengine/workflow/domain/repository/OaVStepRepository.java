package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.step.OaVStep;

import java.util.List;

/**
 * OA 虚拟步骤仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_oa_vstep 表的读写，应用层通过此接口管理虚拟步骤（条件分支 / 结束节点）定义，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@link OaStepRepository} 的拆分理由同 ProcessDefinitionQueryRepository：两张表语义不同。
 *
 */
public interface OaVStepRepository {

    /**
     * 按模型ID查询 OA 虚拟步骤列表。
     * <p>
     * 2 第 6 批：等价转发 {@code OaVStepMapper.selectByModelId}（XML 自定义 SQL）。
     *
     * @param modelid 模型ID
     * @return 虚拟步骤列表；未命中返回空列表
     */
    List<OaVStep> selectByModelId(String modelid);

    /**
     * 按主键查询 OA 虚拟步骤。
     * <p>
     * 2 第 6 批：等价转发 MyBatis-Plus BaseMapper.selectById。
     *
     * @param id 主键
     * @return 虚拟步骤；无记录返回 null
     */
    OaVStep selectById(Long id);

    /**
     * 新增 OA 虚拟步骤。
     * <p>
     * 2 第 6 批：等价转发 {@code OaVStepMapper.insertOaVStep} 自定义 SQL，
     * 列与参数逐字保留。
     *
     * @param modelid       模型ID
     * @param stepid        步骤ID
     * @param vstepid       虚拟步骤ID
     * @param vstepname     虚拟步骤名称
     * @param type          类型
     * @param conditionExpr 条件表达式
     * @param assignType    分配类型
     * @param assignValue   分配值
     * @param stepConfig    步骤配置JSON
     * @return 受影响行数
     */
    int insertOaVStep(String modelid, String stepid, Integer vstepid, String vstepname, String type,
                      String conditionExpr, String assignType, String assignValue, String stepConfig);

    /**
     * 更新 OA 虚拟步骤（不含 modelid / stepid / vstepid 三个定位字段，与原 Mapper 签名一致）。
     * <p>
     * 2 第 6 批：等价转发 {@code OaVStepMapper.updateOaVStep} 自定义 SQL，
     * 列与参数逐字保留。
     *
     * @param id            主键
     * @param vstepname     虚拟步骤名称
     * @param type          类型
     * @param conditionExpr 条件表达式
     * @param assignType    分配类型
     * @param assignValue   分配值
     * @param stepConfig    步骤配置JSON
     * @return 受影响行数
     */
    int updateOaVStep(Long id, String vstepname, String type, String conditionExpr,
                      String assignType, String assignValue, String stepConfig);

    /**
     * 按主键整条更新 OA 虚拟步骤（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>
     * 2 第 6 批：等价替换原 OaStepApplicationService.deleteOavStep 里的
     * {@code step.setDelFlag(1); step.setUpdateTime(now); oaVStepMapper.updateById(step);}。
     *
     * @param step 待更新的虚拟步骤（id 必须非空）
     * @return 受影响行数
     */
    int updateById(OaVStep step);

    /**
     * 按虚拟步骤ID删除。
     * <p>
     * 2 第 6 批：等价转发 {@code OaVStepMapper.deleteByVStepId}（XML 自定义 SQL）。
     *
     * @param vstepid 虚拟步骤ID
     * @return 受影响行数
     */
    int deleteByVStepId(Integer vstepid);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按模型 ID 删除 OA 虚拟步骤（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code oaVStepMapper.deleteByModelId} 直连。
     */
    int deleteByModelId(String modelId);

    // ==================== AD-002 第九批新增（StepConfig 注入端口化，薄委托） ====================

    /**
     * 按主键删除 OA 虚拟步骤（XML 自定义 SQL 原样转发）。
     * <p>第九批：等价替换 StepConfigApplicationService.deleteOaVStep 的
     * {@code oaVStepMapper.deleteById} 直连。与 {@link #deleteByVStepId(Integer)}
     * （按虚拟步骤ID删）定位列不同，不可互换。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
}
