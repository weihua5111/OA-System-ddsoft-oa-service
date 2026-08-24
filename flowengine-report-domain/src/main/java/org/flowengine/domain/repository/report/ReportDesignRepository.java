package org.flowengine.domain.repository.report;

import org.flowengine.domain.model.report.entity.ReportDesign;
import java.util.List;
import java.util.Optional;

/**
 * 报表设计仓储接口
 * 定义报表设计相关的仓储操作
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
public interface ReportDesignRepository {

    /**
     * 根据ID查询报表
     *
     * @param reportId 报表ID
     * @return 报表实体
     */
    Optional<ReportDesign> findById(Long reportId);

    /**
     * 根据报表编码查询报表
     *
     * @param reportCode 报表编码
     * @return 报表实体
     */
    Optional<ReportDesign> findByCode(String reportCode);

    /**
     * 根据报表名称查询报表
     *
     * @param reportName 报表名称
     * @return 报表实体
     */
    Optional<ReportDesign> findByName(String reportName);

    /**
     * 根据分类ID查询报表列表
     *
     * @param categoryId 分类ID
     * @return 报表列表
     */
    List<ReportDesign> findByCategoryId(Long categoryId);

    /**
     * 查询用户创建的报表列表
     *
     * @param createBy 创建者ID
     * @return 报表列表
     */
    List<ReportDesign> findByCreateBy(Long createBy);

    /**
     * 查询所有报表列表
     *
     * @return 报表列表
     */
    List<ReportDesign> findAll();

    /**
     * 分页查询报表列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param categoryId 分类ID（可选）
     * @param keyword 关键词（可选）
     * @return 报表列表
     */
    List<ReportDesign> findByPage(int page, int pageSize, Long categoryId, String keyword);

    /**
     * 统计分类下的报表数量
     *
     * @param categoryId 分类ID
     * @return 报表数量
     */
    long countByCategoryId(Long categoryId);

    /**
     * 保存报表
     *
     * @param reportDesign 报表实体
     * @return 保存后的报表实体
     */
    ReportDesign save(ReportDesign reportDesign);

    /**
     * 批量保存报表
     *
     * @param reportDesigns 报表实体列表
     * @return 保存后的报表实体列表
     */
    List<ReportDesign> saveAll(List<ReportDesign> reportDesigns);

    /**
     * 更新报表
     *
     * @param reportDesign 报表实体
     * @return 更新后的报表实体
     */
    ReportDesign update(ReportDesign reportDesign);

    /**
     * 删除报表
     *
     * @param reportId 报表ID
     * @return 是否删除成功
     */
    boolean deleteById(Long reportId);

    /**
     * 批量删除报表
     *
     * @param reportIds 报表ID列表
     * @return 删除数量
     */
    int deleteByIds(List<Long> reportIds);

    /**
     * 检查报表名称是否存在
     *
     * @param reportName 报表名称
     * @param excludeId 排除的报表ID
     * @return 是否存在
     */
    boolean existsByName(String reportName, Long excludeId);

    /**
     * 检查报表编码是否存在
     *
     * @param reportCode 报表编码
     * @param excludeId 排除的报表ID
     * @return 是否存在
     */
    boolean existsByCode(String reportCode, Long excludeId);

    /**
     * 增加访问次数
     *
     * @param reportId 报表ID
     */
    void incrementViewCount(Long reportId);

    /**
     * 查询公开报表列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @return 公开报表列表
     */
    List<ReportDesign> findPublicReports(int page, int pageSize);
}