package org.flowengine.community.domain.repository.testpaper;

import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouseItem;

import java.util.List;
import java.util.Optional;

/**
 * 试卷仓库条目仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperWarehouseItemRepository {

    /**
     * 根据ID查询条目
     *
     * @param id 条目ID
     * @return 条目
     */
    Optional<TestpaperWarehouseItem> findById(Long id);

    /**
     * 根据仓库ID查询所有条目
     *
     * @param warehouseId 仓库ID
     * @return 条目列表
     */
    List<TestpaperWarehouseItem> findByWarehouseId(String warehouseId);

    /**
     * 根据仓库ID查询条目（按排序号升序）
     *
     * @param warehouseId 仓库ID
     * @return 条目列表
     */
    List<TestpaperWarehouseItem> findByWarehouseIdOrderBySort(String warehouseId);

    /**
     * 根据仓库ID和题目类型查询条目
     *
     * @param warehouseId   仓库ID
     * @param questionType   题目类型
     * @return 条目列表
     */
    List<TestpaperWarehouseItem> findByWarehouseIdAndType(String warehouseId, Integer questionType);

    /**
     * 分页查询条目列表
     *
     * @param warehouseId   仓库ID
     * @param keyword        关键词
     * @param questionType   题目类型
     * @param pageNo         页码
     * @param pageSize       每页数量
     * @return 条目列表
     */
    List<TestpaperWarehouseItem> findList(String warehouseId, String keyword, Integer questionType, int pageNo, int pageSize);

    /**
     * 统计条目数量
     *
     * @param warehouseId   仓库ID
     * @param keyword        关键词
     * @param questionType   题目类型
     * @return 数量
     */
    int count(String warehouseId, String keyword, Integer questionType);

    /**
     * 保存条目
     *
     * @param item 条目
     * @return 保存后的条目
     */
    TestpaperWarehouseItem save(TestpaperWarehouseItem item);

    /**
     * 批量保存条目
     *
     * @param items 条目列表
     * @return 保存数量
     */
    int batchSave(List<TestpaperWarehouseItem> items);

    /**
     * 更新条目
     *
     * @param item 条目
     * @return 更新后的条目
     */
    TestpaperWarehouseItem update(TestpaperWarehouseItem item);

    /**
     * 根据ID删除条目（逻辑删除）
     *
     * @param id       条目ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 根据仓库ID删除所有条目（逻辑删除）
     *
     * @param warehouseId 仓库ID
     * @param updateBy    更新人
     * @return 删除数量
     */
    int deleteByWarehouseId(String warehouseId, String updateBy);

    /**
     * 批量删除条目（逻辑删除）
     *
     * @param ids      条目ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 统计仓库各类型题目数量
     *
     * @param warehouseId   仓库ID
     * @param questionType   题目类型
     * @return 数量
     */
    int countByType(String warehouseId, Integer questionType);

    /**
     * 批量更新条目排序
     *
     * @param itemSorts 条目ID和排序的映射
     */
    void updateSorts(List<Object> itemSorts);

    /**
     * 检查条目是否属于指定仓库
     *
     * @param itemId      条目ID
     * @param warehouseId 仓库ID
     * @return 是否属于
     */
    boolean belongsTo(String itemId, String warehouseId);

    /**
     * 从题库题目创建仓库条目
     *
     * @param warehouseId     仓库ID
     * @param sourceQuestionId 源题目ID
     * @param operatorId      操作人
     * @return 创建的条目
     */
    TestpaperWarehouseItem createFromQuestion(String warehouseId, String sourceQuestionId, String operatorId);

    /**
     * 批量从题库导入题目到仓库
     *
     * @param warehouseId  仓库ID
     * @param questionIds  题目ID列表
     * @param operatorId   操作人
     * @return 导入数量
     */
    int batchImportFromQuestions(String warehouseId, List<String> questionIds, String operatorId);
}