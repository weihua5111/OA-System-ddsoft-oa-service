package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTaskComment;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CRM 任务评论仓储端口。
 * 20261123-chenweihua：领域层只声明端口，不出现任何 Mapper / PO 类型。
 * 点赞与评论同属一个聚合，端口合一，实现侧注入两个 Mapper。
 */
public interface FeCrmTaskCommentRepository {

    /** 一级评论分页（reply_id 为空），置顶 > 加精 > 时间正序 */
    PageResult<FeCrmTaskComment> selectRootPage(Long taskId, int pageNum, int pageSize);

    /** 批量查二级子回复（reply_id in parentIds），时间正序；整页一次查完防 N+1 */
    List<FeCrmTaskComment> selectChildren(Long taskId, List<Long> parentIds);

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmTaskComment selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FeCrmTaskComment entity);

    /** 整行更新（置顶/加精/采纳标志），返回影响行数 */
    int update(FeCrmTaskComment entity);

    /** 批量逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteByIds(List<Long> ids);

    /** 点赞幂等切换：已赞则取消返回 0，未赞则新增返回 1 */
    int toggleLike(Long commentId, Long userId);

    /** 批量统计点赞数：commentId -> 点赞数（无点赞的评论不在 Map 里） */
    Map<Long, Long> countLikes(List<Long> commentIds);

    /** 批量查当前用户已点赞的评论 ID 集合 */
    Set<Long> selectLikedIds(List<Long> commentIds, Long userId);
}