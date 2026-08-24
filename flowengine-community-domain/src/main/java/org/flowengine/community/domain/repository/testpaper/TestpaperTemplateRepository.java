package org.flowengine.community.domain.repository.testpaper;

import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperTemplate;

import java.util.List;
import java.util.Optional;

/**
 * 试卷模板仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperTemplateRepository {

    /**
     * 根据ID查询模板
     *
     * @param id 模板ID
     * @return 模板
     */
    Optional<TestpaperTemplate> findById(Long id);

    /**
     * 根据模板代码查询模板
     *
     * @param code 模板代码
     * @return 模板
     */
    Optional<TestpaperTemplate> findByCode(String code);

    /**
     * 根据模板类型查询模板
     *
     * @param type 模板类型
     * @return 模板列表
     */
    List<TestpaperTemplate> findByType(Integer type);

    /**
     * 分页查询模板列表
     *
     * @param keyword 关键词
     * @param type    模板类型
     * @param status  状态
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 模板列表
     */
    List<TestpaperTemplate> findList(String keyword, Integer type, Integer status, int pageNo, int pageSize);

    /**
     * 统计模板数量
     *
     * @param keyword 关键词
     * @param type    模板类型
     * @param status  状态
     * @return 数量
     */
    int count(String keyword, Integer type, Integer status);

    /**
     * 查询模板详情
     *
     * @param id 模板ID
     * @return 模板详情
     */
    Object findDetail(Long id);

    /**
     * 保存模板
     *
     * @param template 模板
     * @return 保存后的模板
     */
    TestpaperTemplate save(TestpaperTemplate template);

    /**
     * 更新模板
     *
     * @param template 模板
     * @return 更新后的模板
     */
    TestpaperTemplate update(TestpaperTemplate template);

    /**
     * 根据ID删除模板（逻辑删除）
     *
     * @param id       模板ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 批量删除模板（逻辑删除）
     *
     * @param ids      模板ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 发布模板
     *
     * @param id       模板ID
     * @param updateBy 更新人
     */
    void publish(Long id, String updateBy);

    /**
     * 取消发布模板
     *
     * @param id       模板ID
     * @param updateBy 更新人
     */
    void unpublish(Long id, String updateBy);

    /**
     * 复制模板
     *
     * @param sourceId 源模板ID
     * @param name     新模板名称
     * @param operatorId 操作人ID
     * @return 新模板
     */
    TestpaperTemplate copy(Long sourceId, String name, String operatorId);

    /**
     * 获取模板的题目结构配置
     *
     * @param templateId 模板ID
     * @return 题目结构配置
     */
    Object getQuestionStructure(Long templateId);

    /**
     * 更新模板的题目结构配置
     *
     * @param templateId 模板ID
     * @param structure  题目结构配置
     * @param updateBy   更新人
     */
    void updateQuestionStructure(Long templateId, String structure, String updateBy);

    /**
     * 检查模板代码是否已存在
     *
     * @param code 模板代码
     * @param excludeId 排除的模板ID（用于更新时校验）
     * @return 是否存在
     */
    boolean existsByCode(String code, Long excludeId);
}