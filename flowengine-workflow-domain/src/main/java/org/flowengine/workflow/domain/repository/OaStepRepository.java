package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.step.OaStep;

import java.util.List;

/**
 * OA 步骤仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_oa_step 表的读写，应用层通过此接口管理流程模型下的步骤排序与虚拟步骤绑定，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@link OaVStepRepository} 拆成两个端口的原因同 ProcessDefinitionQueryRepository：
 * 前者落 fe_wf_oa_vstep（虚拟步骤定义），本端口落 fe_wf_oa_step（步骤与虚拟步骤的绑定），
 * 两张表混在一个接口里会让调用方误以为同源。
 * <p>
 * 写侧方法刻意保持"参数摊平"形态，与 Mapper 上的 {@code insertOaStep / updateOaStep} 一一对应，
 * 不在端口层包装成整实体传入，以免掩盖这两个方法是自定义 SQL 而非 MP 通用写法。
 *
 */
public interface OaStepRepository {

    /**
     * 按模型ID查询 OA 步骤列表。
     * <p>
     * 2 第 6 批：等价转发 {@code OaStepMapper.selectByModelId}（XML 自定义 SQL）。
     *
     * @param modelid 模型ID
     * @return 步骤列表；未命中返回空列表
     */
    List<OaStep> selectByModelId(String modelid);

    /**
     * 按主键查询 OA 步骤。
     * <p>
     * 2 第 6 批：等价转发 MyBatis-Plus BaseMapper.selectById。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该走法不区分软删除，
     * 命中已逻辑删除的行时会把 delFlag=1 的记录交给调用方。原调用点本就如此，此处保持等价。
     *
     * @param id 主键
     * @return 步骤；无记录返回 null
     */
    OaStep selectById(Long id);

    /**
     * 新增 OA 步骤。
     * <p>
     * 2 第 6 批：等价转发 {@code OaStepMapper.insertOaStep} 自定义 SQL，
     * 列与参数逐字保留。
     *
     * @param modelid 模型ID
     * @param stepid  步骤ID
     * @param name    步骤名称
     * @param ordnum  排序号
     * @param vstepid 虚拟步骤ID
     * @return 受影响行数
     */
    int insertOaStep(String modelid, String stepid, String name, Integer ordnum, Integer vstepid);

    /**
     * 更新 OA 步骤。
     * <p>
     * 2 第 6 批：等价转发 {@code OaStepMapper.updateOaStep} 自定义 SQL，
     * 列与参数逐字保留。
     *
     * @param id      主键
     * @param modelid 模型ID
     * @param stepid  步骤ID
     * @param name    步骤名称
     * @param ordnum  排序号
     * @param vstepid 虚拟步骤ID
     * @return 受影响行数
     */
    int updateOaStep(Long id, String modelid, String stepid, String name, Integer ordnum, Integer vstepid);

    /**
     * 按主键删除 OA 步骤（软删除）。
     * <p>
     * 2 第 6 批：等价转发 {@code OaStepMapper.deleteById}（XML 自定义 SQL）。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按模型 ID 物理删除 OA 步骤（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code oaStepMapper.deletePhysicallyByModelId} 直连。
     */
    int deletePhysicallyByModelId(String modelId);
}
