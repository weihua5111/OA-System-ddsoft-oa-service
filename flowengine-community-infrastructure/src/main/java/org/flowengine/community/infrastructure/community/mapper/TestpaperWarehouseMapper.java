package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperWarehousePO;

import java.util.List;
import java.util.Map;

/**
 * 题库Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperWarehouseMapper extends BaseMapper<TestpaperWarehousePO> {

    /**
     * 分页查询题库列表
     *
     * @param keyword 关键词
     * @param offset  偏移量
     * @param limit   每页数量
     * @return 题库列表
     */
    List<Map<String, Object>> selectWarehouseList(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计题库数量
     *
     * @param keyword 关键词
     * @return 数量
     */
    int selectWarehouseCount(@Param("keyword") String keyword);

    /**
     * 查询题库详情
     *
     * @param id 题库ID
     * @return 题库详情
     */
    Map<String, Object> selectWarehouseDetail(@Param("id") Long id);

    /**
     * 逻辑删除题库
     *
     * @param id        题库ID
     * @param updateBy  更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int deleteWarehouse(
            @Param("id") Long id,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 检查用户是否有权限管理题库
     *
     * @param warehouseId 题库ID
     * @param userId      用户ID
     * @return 是否有权限
     */
    int checkUserAccess(
            @Param("warehouseId") String warehouseId,
            @Param("userId") String userId);

    /**
     * 更新题库题目数量
     *
     * @param warehouseId   题库ID
     * @param questionCount 总题目数
     * @param singleChoice  单选题数
     * @param multipleChoice 多选题数
     * @param updateBy      更新人
     * @param updateTime    更新时间
     * @return 影响行数
     */
    int updateQuestionCount(
            @Param("warehouseId") String warehouseId,
            @Param("questionCount") Integer questionCount,
            @Param("singleChoice") Integer singleChoice,
            @Param("multipleChoice") Integer multipleChoice,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);
}
