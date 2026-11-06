package org.flowengine.community.application.info.service;

import org.flowengine.community.application.info.dto.InfoArticleVO;
import org.flowengine.community.application.info.dto.InfoNoticeVO;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;

import java.util.List;
import java.util.Map;

/**
 * 信息互动服务（点赞/收藏/阅读去重/公告通知）
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoInteractionService {

    /**
     * 点赞（幂等：已赞则取消并同步扣减，否则新增并同步累加，返回当前是否已赞）
     *
     * @return 1=已点赞 0=未点赞
     */
    int toggleLike(Long articleId, String userId, String userName);

    /**
     * 收藏（幂等：已收藏则取消，否则新增，返回当前是否已收藏）
     */
    int toggleCollect(Long articleId, String userId, String userName);

    /**
     * 阅读去重+计数：同用户阅读同文章仅记一次，返回 true 表示首次阅读（已累加计数）
     */
    boolean recordRead(Long articleId, String userId);

    /**
     * 我的收藏分页（按收藏时间倒序）
     *
     * @return {list, total, pageNo, pageSize}
     */
    Map<String, Object> myCollections(String userId, int pageNo, int pageSize);

    /**
     * 我的消息/公告列表（个人消息 + 全员公告，按创建时间倒序）
     * <p>
     * isRead/readTime 是当前用户视角：个人消息取本行状态，全员公告按人已读。
     *
     * @param currentUserId 当前登录用户ID（为空则全员公告一律未读）
     */
    List<InfoNoticeVO> listNotice(String currentUserId);

    /**
     * 标记消息已读（管理端公告发布走此接口）
     * <p>
     * 全员公告按人插一条明细（重复标记幂等），个人消息直接置本行已读。
     */
    void markNoticeRead(Long noticeId, String targetUserId);

    /**
     * 发布公告消息（管理端；targetUserId 为空表示全员）
     */
    Long publishNotice(InfoNoticePO notice);

    /**
     * 管理端公告分页（全员公告带已读人数，个人消息带接收人姓名）
     *
     * @param keyword 标题关键字（可空）
     * @param type    消息类型（可空）
     * @param scope   broadcast=仅全员公告，personal=仅个人消息，空=不限
     * @return {list, total, pageNo, pageSize}
     */
    Map<String, Object> noticePage(String keyword, String type, String scope, int pageNo, int pageSize);

    /**
     * 撤回公告（管理端逻辑删除，接收人随即不再看到该条）
     */
    void removeNotice(Long noticeId);

    /**
     * 未读消息数（首页角标）
     */
    long unreadNoticeCount(String targetUserId);

    /**
     * 按栏目统计文章总数和未读数（角标）
     *
     * @param columnIds     栏目ID列表
     * @param currentUserId 当前登录用户ID（为空则未读=总数）
     * @param videoFlag     视频标志（1仅视频 0仅图文 null不限）
     * @return [{columnId, counts, unRead}]
     */
    List<Map<String, Object>> getColumnCounts(List<String> columnIds, String currentUserId, String videoFlag);

    /**
     * 按分类统计文章总数和未读数（角标）
     *
     * @param classIds      分类ID列表
     * @param currentUserId 当前登录用户ID
     * @param videoFlag     视频标志
     * @return [{classId, counts, unRead}]
     */
    List<Map<String, Object>> getClassCounts(List<String> classIds, String currentUserId, String videoFlag);
}