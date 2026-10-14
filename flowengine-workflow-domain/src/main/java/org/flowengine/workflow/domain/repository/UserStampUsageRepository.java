package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.UserStampUsage;

import java.util.List;
import java.util.Map;

/**
 * 用户印章使用记录仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_stamp_usage 表的读写，应用层通过此接口记录/回查「哪个印章被哪个业务单据引用过」，
 * 不直接依赖 Mapper/PO。
 * <p>
 * <b>为什么不并入 {@link WorkflowStampUsageRepository}</b>：后者落 fe_workflow_stamp_usage
 * （按流程实例 + 步骤 + 坐标记录盖章位置），本端口落 fe_wf_stamp_usage（按业务类型 + 业务ID 记录引用关系），
 * 两张表的列结构与查询维度都不同。
 * <p>
 * 四个查询方法的出参在 Mapper 侧本就是 {@code List<Map<String, Object>>}（自定义 SQL 的行映射），
 * 不是持久化对象，故端口原样保留 Map 形态，不额外包领域模型。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface UserStampUsageRepository {

    /**
     * 记录一次印章使用。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.insert}（MyBatis-Plus BaseMapper 语义）。
     *
     * @param usage 使用记录领域模型（id 允许为 null，由存储端生成）
     * @return 受影响行数
     */
    int insert(UserStampUsage usage);

    /**
     * 分页查询用户的印章使用记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.selectUsageListByUserId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param userId       用户ID
     * @param businessType 业务类型
     * @param offset       偏移量
     * @param limit        返回条数上限
     * @return 命中的行列表；未命中返回空列表
     */
    List<Map<String, Object>> selectUsageListByUserId(String userId, String businessType, int offset, int limit);

    /**
     * 按实例查询使用记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.selectByInstance}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param businessId 业务ID（= 流程实例ID）
     * @param stepId     步骤ID
     * @return 命中的行列表；未命中返回空列表
     */
    List<Map<String, Object>> selectByInstance(String businessId, String stepId);

    /**
     * 按业务查询使用记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.selectByBusiness}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param businessType 业务类型
     * @param businessId   业务ID
     * @return 命中的行列表；未命中返回空列表
     */
    List<Map<String, Object>> selectByBusiness(String businessType, String businessId);

    /**
     * 按实例 + 步骤查询使用记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.selectByInstanceAndStep}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param businessId 业务ID（= 流程实例ID）
     * @param stepId     步骤ID
     * @return 命中的行列表；未命中返回空列表
     */
    List<Map<String, Object>> selectByInstanceAndStep(String businessId, String stepId);

    /**
     * 按主键删除使用记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code UserStampUsageMapper.deleteById}
     * （MyBatis-Plus BaseMapper 语义）。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);
}
