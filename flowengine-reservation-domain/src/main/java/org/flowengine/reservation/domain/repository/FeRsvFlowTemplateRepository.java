package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;

/**
 * 流程模板仓储。
 * 20261007-chenweihua：模板与步骤是父子关系，但各自独立仓储——
 * 步骤的读写走 FeRsvFlowStepRepository，模板的 CRUD 在这里。
 */
public interface FeRsvFlowTemplateRepository {

    /**
     * 按主键查模板（只查未删除）。
     *
     * @param id 模板主键
     * @return 模板实体，不存在返回 null
     */
    FeRsvFlowTemplate selectById(Long id);

    /**
     * 按编码查模板（只查未删除）。
     *
     * @param code 模板编码
     * @return 模板实体，不存在返回 null
     */
    FeRsvFlowTemplate selectByCode(String code);

    /**
     * 分页查模板（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param status  状态过滤，为空则不限
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvFlowTemplate> selectPage(int pageNum, int pageSize, String status, String keyword);

    /**
     * 新增模板。
     *
     * @param template 模板实体
     * @return 模板主键
     */
    Long insert(FeRsvFlowTemplate template);

    /**
     * 整行更新模板。
     *
     * @param template 模板实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvFlowTemplate template);

    /**
     * 逻辑删除模板，带 del_flag='0' 谓词（步骤级联由应用层负责）。
     *
     * @param id 模板主键
     * @return 影响行数
     */
    int deleteById(Long id);
}