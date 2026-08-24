package org.flowengine.community.application.testpaper.service;

import org.flowengine.community.application.testpaper.dto.*;

import java.util.Map;

/**
 * 试卷服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperService {

    /**
     * 分页查询试卷列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    Map<String, Object> findTestpaperPage(TestpaperQueryDTO query);

    /**
     * 获取试卷详情（含题目）
     *
     * @param id 试卷ID
     * @return 试卷详情
     */
    TestpaperDetailVO getTestpaperDetail(Long id);

    /**
     * 预览试卷（不含答案）
     *
     * @param id 试卷ID
     * @param userId 用户ID
     * @return 试卷详情
     */
    TestpaperDetailVO previewTestpaper(Long id, String userId);

    /**
     * 编辑试卷（包含答案）
     *
     * @param id 试卷ID
     * @param userId 用户ID
     * @return 试卷详情
     */
    TestpaperDetailVO editTestpaper(Long id, String userId);

    /**
     * 保存试卷
     *
     * @param dto 保存数据
     * @param userId 用户ID
     * @param userName 用户名
     * @return 试卷ID
     */
    Long saveTestpaper(TestpaperSaveDTO dto, String userId, String userName);

    /**
     * 删除试卷
     *
     * @param id 试卷ID
     * @param userId 用户ID
     */
    void deleteTestpaper(Long id, String userId);

    /**
     * 发布试卷
     *
     * @param id 试卷ID
     * @param userId 用户ID
     */
    void publishTestpaper(Long id, String userId);

    /**
     * 关闭试卷
     *
     * @param id 试卷ID
     * @param userId 用户ID
     */
    void closeTestpaper(Long id, String userId);

    /**
     * 提交答案
     *
     * @param dto 答案数据
     * @param userId 用户ID
     * @param userName 用户名
     */
    void submitAnswer(AnswerSubmitDTO dto, String userId, String userName);

    /**
     * 获取用户答案
     *
     * @param testpaperId 试卷ID
     * @param userId 用户ID
     * @param showAnswer 是否显示正确答案
     * @return 用户答案列表
     */
    java.util.List<UserAnswerVO> getUserAnswer(Long testpaperId, String userId, boolean showAnswer);

    /**
     * 获取用户排名
     *
     * @param testpaperId 试卷ID
     * @param userId 用户ID
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 排名数据
     */
    UserRankingVO getUserRanking(Long testpaperId, String userId, int pageNo, int pageSize);

    /**
     * 获取试卷统计
     *
     * @param testpaperId 试卷ID
     * @return 统计结果
     */
    TestpaperStatisticsVO getTestpaperStatistics(Long testpaperId);

    /**
     * 获取我参与的试卷列表（待参与）
     *
     * @param query 查询条件
     * @param userId 用户ID
     * @return 分页结果
     */
    Map<String, Object> getMyInvolvedPage(TestpaperQueryDTO query, String userId);

    /**
     * 获取我已参与的试卷列表
     *
     * @param query 查询条件
     * @param userId 用户ID
     * @return 分页结果
     */
    Map<String, Object> getMyAlreadyInvolvedPage(TestpaperQueryDTO query, String userId);

    /**
     * 获取我发起的试卷列表
     *
     * @param query 查询条件
     * @param userId 用户ID
     * @return 分页结果
     */
    Map<String, Object> getMyInitiatedPage(TestpaperQueryDTO query, String userId);

    /**
     * 获取首页统计数据
     *
     * @param userId 用户ID
     * @return 统计数据
     */
    HomeStatisticsVO getHomeStatistics(String userId);

    /**
     * 检查用户是否有权限访问试卷
     *
     * @param testpaperId 试卷ID
     * @param userId 用户ID
     * @return 是否有权限
     */
    boolean hasAccess(Long testpaperId, String userId);
}
