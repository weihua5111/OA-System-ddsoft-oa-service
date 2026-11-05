package org.flowengine.community.application.info.service;

import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.community.application.info.dto.InfoArticleVO;
import org.flowengine.community.application.info.dto.InfoAuditDTO;

import java.util.List;
import java.util.Map;

/**
 * 信息文章服务（发布/列表/详情/编辑/删除/审核/运营/查询）
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoArticleService {

    /**
     * 文章分页查询
     *
     * @param query         查询条件（portal 门户 / manage 管理端 / all 不限）
     * @param currentUserId 当前登录用户ID（门户查询时用于可见范围过滤）
     * @return {list, total, pageNo, pageSize}
     */
    Map<String, Object> page(InfoArticleQueryDTO query, String currentUserId);

    /**
     * 文章详情（含当前用户点赞/收藏状态；不在此处递增阅读数，阅读计数走 read）
     *
     * @param id            文章ID
     * @param currentUserId 当前登录用户ID
     */
    InfoArticleVO detail(Long id, String currentUserId);

    /**
     * 发布文章（返回新文章ID；needAudit=1 时初始审核状态为待审）
     */
    Long publish(InfoArticleSaveDTO dto, String userId, String userName, String userPhoto);

    /**
     * 编辑文章（仅作者本人或管理员可操作，需审核场景重新置为待审）
     */
    void update(InfoArticleSaveDTO dto, String userId);

    /**
     * 删除文章（软删除，级联软删点赞/收藏/阅读/回复，并同步扣减回复计数字段）
     */
    void delete(Long id, String userId);

    /**
     * 审核文章（管理端；通过后同步公告通知）
     */
    void audit(InfoAuditDTO dto, String auditUserId);

    /**
     * 运营置顶/取消置顶（管理端）
     */
    void setTop(Long id, String flag);

    /**
     * 运营加精/取消加精（管理端）
     */
    void setElite(Long id, String flag);

    /**
     * 运营轮播开关（管理端，bannerFlag=1 且审核通过的文章上首页轮播）
     */
    void setBanner(Long id, String flag);

    /**
     * 首页轮播图（取 bannerFlag=1 的文章，按创建时间倒序，默认4条）
     */
    List<InfoArticleVO> banner(int limit);

    /**
     * 热门文章（按阅读数倒序取前N条）
     */
    List<InfoArticleVO> hot(int limit);

    /**
     * 分享计数+1
     */
    void share(Long id);

    /**
     * 统计数据（部门/栏目分布、近7天趋势、热门排行）
     */
    Map<String, Object> stat();
}