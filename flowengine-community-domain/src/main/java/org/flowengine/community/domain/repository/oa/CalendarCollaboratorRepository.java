package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.calendar.CalendarCollaborator;

import java.util.Collection;
import java.util.List;

/**
 * 20261107-chenweihua-日程协同人仓储接口
 *
 * <p>协同人（日程参与人）语义：可查看该日程并在详情页回复工作情况；
 * 评论 @ 某人时后端会把被 @ 者自动加为协同人（等同时分享）。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CalendarCollaboratorRepository {

    /** 某日程的全部协同人 */
    List<CalendarCollaborator> findByEventId(Long eventId);

    /** 批量取多个日程的协同人（日历列表一次查齐，避免逐条 N+1） */
    List<CalendarCollaborator> findByEventIds(Collection<Long> eventIds);

    /** 某用户作为协同人的日程 id 集合（列表可见性过滤：我参与的） */
    List<Long> findEventIdsByUserId(Long userId);

    /**
     * 全量覆盖某日程的协同人。
     *
     * <p>口径与「编辑表单保存协同人」一致：先逻辑删除不在新名单里的旧记录，
     * 再插入新名单（已在名单里的保持原记录不动，避免每次保存都重建）。</p>
     *
     * @param operatorId 操作人用户 id，用于填 create_by / update_by（MP 自动填充在本模块不生效）
     */
    void replaceAll(Long eventId, List<CalendarCollaborator> collaborators, Long operatorId);

    /** 幂等追加单个协同人（@ 分享用；已存在则不重复添加） */
    void addIfAbsent(CalendarCollaborator collaborator, Long operatorId);

    /** 删除日程时级联清理其协同人 */
    void deleteByEventId(Long eventId);
}
