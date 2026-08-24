package org.flowengine.community.domain.repository.testpaper;

import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouse;

import java.util.List;
import java.util.Optional;

/**
 * 试卷仓库仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperWarehouseRepository {

    /**
     * 根据ID查询仓库
     *
     * @param id 仓库ID
     * @return 仓库
     */
    Optional<TestpaperWarehouse> findById(Long id);

    /**
     * 分页查询仓库列表
     *
     * @param keyword 关键词
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 仓库列表
     */
    List<TestpaperWarehouse> findList(String keyword, int pageNo, int pageSize);

    /**
     * 统计仓库数量
     *
     * @param keyword 关键词
     * @return 数量
     */
    int count(String keyword);

    /**
     * 查询仓库详情
     *
     * @param id 仓库ID
     * @return 仓库详情
     */
    Object findDetail(Long id);

    /**
     * 保存仓库
     *
     * @param warehouse 仓库
     * @return 保存后的仓库
     */
    TestpaperWarehouse save(TestpaperWarehouse warehouse);

    /**
     * 更新仓库
     *
     * @param warehouse 仓库
     * @return 更新后的仓库
     */
    TestpaperWarehouse update(TestpaperWarehouse warehouse);

    /**
     * 根据ID删除仓库（逻辑删除）
     *
     * @param id       仓库ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 批量删除仓库（逻辑删除）
     *
     * @param ids      仓库ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 检查用户是否有仓库管理权限
     *
     * @param warehouseId 仓库ID
     * @param userId      用户ID
     * @return 是否有权限
     */
    boolean hasManagePermission(String warehouseId, String userId);

    /**
     * 更新仓库题目统计
     *
     * @param warehouseId    仓库ID
     * @param questionCount   总题目数
     * @param singleChoice    单选题数
     * @param multipleChoice  多选题数
     * @param updateBy        更新人
     */
    void updateQuestionCount(String warehouseId, Integer questionCount,
                              Integer singleChoice, Integer multipleChoice, String updateBy);

    /**
     * 查询用户可访问的仓库列表
     *
     * @param userId   用户ID
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 仓库列表
     */
    List<TestpaperWarehouse> findAccessibleList(String userId, int pageNo, int pageSize);

    /**
     * 统计用户可访问的仓库数量
     *
     * @param userId 用户ID
     * @return 数量
     */
    int countAccessible(String userId);

    /**
     * 查询用户管理的仓库列表
     *
     * @param userId   用户ID
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 仓库列表
     */
    List<TestpaperWarehouse> findManagedList(String userId, int pageNo, int pageSize);

    /**
     * 统计用户管理的仓库数量
     *
     * @param userId 用户ID
     * @return 数量
     */
    int countManaged(String userId);
}