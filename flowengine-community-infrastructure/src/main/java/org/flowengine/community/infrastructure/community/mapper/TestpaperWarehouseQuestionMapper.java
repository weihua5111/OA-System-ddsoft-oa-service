package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperWarehouseQuestionPO;

import java.util.List;
import java.util.Map;

/**
 * 题库题目Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperWarehouseQuestionMapper extends BaseMapper<TestpaperWarehouseQuestionPO> {

    /**
     * 根据题库ID查询题目列表
     *
     * @param warehouseId 题库ID
     * @return 题目列表
     */
    List<Map<String, Object>> selectQuestionsByWarehouseId(@Param("warehouseId") String warehouseId);

    /**
     * 批量插入题目
     *
     * @param questions 题目列表
     * @return 影响行数
     */
    int batchInsertQuestions(@Param("questions") List<TestpaperWarehouseQuestionPO> questions);

    /**
     * 根据题库ID删除所有题目（逻辑删除）
     *
     * @param warehouseId 题库ID
     * @param updateBy    更新人
     * @param updateTime  更新时间
     * @return 影响行数
     */
    int deleteQuestionsByWarehouseId(
            @Param("warehouseId") String warehouseId,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 批量删除题目（逻辑删除）
     *
     * @param ids       题目ID列表
     * @param updateBy  更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchDeleteQuestions(
            @Param("ids") List<String> ids,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 更新题目
     *
     * @param question 题目
     * @return 影响行数
     */
    int updateQuestion(@Param("question") TestpaperWarehouseQuestionPO question);

    /**
     * 统计题库各类型题目数量
     *
     * @param warehouseId  题库ID
     * @param questionType 题目类型
     * @return 数量
     */
    int countQuestionsByType(
            @Param("warehouseId") String warehouseId,
            @Param("questionType") Integer questionType);
}
