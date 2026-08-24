package org.flowengine.community.application.testpaper.service;

import org.flowengine.community.application.testpaper.dto.*;

import java.util.Map;

/**
 * 题库服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperWarehouseService {

    /**
     * 分页查询题库列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    Map<String, Object> findWarehousePage(WarehouseQueryDTO query);

    /**
     * 获取题库详情（含题目）
     *
     * @param id 题库ID
     * @return 题库详情
     */
    Map<String, Object> getWarehouseDetail(Long id);

    /**
     * 保存题库
     *
     * @param dto 保存数据
     * @param userId 用户ID
     * @param userName 用户名
     * @return 题库ID
     */
    Long saveWarehouse(WarehouseSaveDTO dto, String userId, String userName);

    /**
     * 删除题库
     *
     * @param id 题库ID
     * @param userId 用户ID
     */
    void deleteWarehouse(Long id, String userId);

    /**
     * 检查用户是否有权限管理题库
     *
     * @param warehouseId 题库ID
     * @param userId 用户ID
     * @return 是否有权限
     */
    boolean hasAccess(Long warehouseId, String userId);
}
