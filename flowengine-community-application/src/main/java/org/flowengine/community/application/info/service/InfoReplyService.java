package org.flowengine.community.application.info.service;

import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.dto.InfoReplySaveDTO;
import org.flowengine.community.application.info.dto.InfoReplyVO;

import java.util.List;
import java.util.Map;

/**
 * 信息回复服务（两级回复树、发布/删除/审核/采纳/置顶/加精）
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoReplyService {

    /**
     * 文章回复列表（一级回复分页 + 每个一级回复携带其全部二级子回复）
     *
     * @param articleId 文章ID
     * @param pageNo    页码
     * @param pageSize  每页条数
     * @param currentUserId 当前登录用户ID（用于回复点赞状态，可空）
     * @return {list 一级回复VO列表(含replyChildren), total 一级回复总数, pageNo, pageSize}
     */
    Map<String, Object> page(Long articleId, int pageNo, int pageSize, String currentUserId);

    /**
     * 发布回复（一级/二级共用；返回回复ID，同时同步文章评论计数+1）
     */
    Long add(InfoReplySaveDTO dto, String userId, String userName, String userPhoto);

    /**
     * 删除回复（作者本人或管理员；级联软删其二级子回复并同步评论计数）
     */
    void delete(Long id, String userId);

    /**
     * 审核回复（管理端）
     */
    void audit(InfoAuditDTO dto, String auditUserId);

    /**
     * 采纳/取消采纳为最佳回复（作者本人或管理员）
     */
    void setAccept(Long id, String flag, String operatorId);

    /**
     * 运营置顶回复
     */
    void setTop(Long id, String flag);

    /**
     * 运营加精回复
     */
    void setElite(Long id, String flag);

    /**
     * 单条回复详情（编辑回显用）
     *
     * @param id            回复ID
     * @param currentUserId 当前登录用户ID（用于判断是否已点赞，可空）
     */
    InfoReplyVO detail(Long id, String currentUserId);

    /**
     * 回复点赞（幂等：已赞则取消，否则新增，返回当前是否已赞）
     *
     * @param replyId 回复ID
     * @param userId  用户ID
     * @param userName 用户名
     * @return 1=已点赞 0=已取消
     */
    int toggleReplyLike(Long replyId, String userId, String userName);
}