package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperPO;

import java.util.List;
import java.util.Map;

/**
 * 试卷Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperMapper extends BaseMapper<TestpaperPO> {

    /**
     * 分页查询试卷列表
     *
     * @param keyword 关键词
     * @param state   状态
     * @param offset  偏移量
     * @param limit   每页数量
     * @return 试卷列表
     */
    List<Map<String, Object>> selectTestpaperList(
            @Param("keyword") String keyword,
            @Param("state") Integer state,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计试卷数量
     *
     * @param keyword 关键词
     * @param state   状态
     * @return 数量
     */
    int selectTestpaperCount(
            @Param("keyword") String keyword,
            @Param("state") Integer state);

    /**
     * 查询试卷详情
     *
     * @param id 试卷ID
     * @return 试卷详情
     */
    Map<String, Object> selectTestpaperDetail(@Param("id") Long id);

    /**
     * 更新试卷状态
     *
     * @param id        试卷ID
     * @param state     新状态
     * @param updateBy  更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int updateTestpaperState(
            @Param("id") Long id,
            @Param("state") Integer state,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 逻辑删除试卷
     *
     * @param id        试卷ID
     * @param updateBy  更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int deleteTestpaper(
            @Param("id") Long id,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 查询我参与的试卷（待参与）
     *
     * @param userId   用户ID
     * @param state    状态（可参与状态）
     * @param offset   偏移量
     * @param limit    每页数量
     * @return 试卷列表
     */
    List<Map<String, Object>> selectMyInvolvedList(
            @Param("userId") String userId,
            @Param("state") Integer state,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计我参与的试卷数量
     *
     * @param userId 用户ID
     * @param state  状态
     * @return 数量
     */
    int selectMyInvolvedCount(
            @Param("userId") String userId,
            @Param("state") Integer state);

    /**
     * 查询我发起的试卷
     *
     * @param userId   用户ID
     * @param offset   偏移量
     * @param limit    每页数量
     * @return 试卷列表
     */
    List<Map<String, Object>> selectMyInitiatedList(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计我发起的试卷数量
     *
     * @param userId 用户ID
     * @return 数量
     */
    int selectMyInitiatedCount(@Param("userId") String userId);

    /**
     * 检查用户是否有权限访问试卷
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 是否有权限
     */
    int checkUserAccess(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 检查用户是否已提交过答案
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 是否已提交
     */
    int checkUserSubmitted(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 增加试卷提交人数
     *
     * @param testpaperId 试卷ID
     * @param updateTime  更新时间
     * @return 影响行数
     */
    int incrementSubmitCount(
            @Param("testpaperId") String testpaperId,
            @Param("updateTime") java.time.LocalDateTime updateTime);
}
