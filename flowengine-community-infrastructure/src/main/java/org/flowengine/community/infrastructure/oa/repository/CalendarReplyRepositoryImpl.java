package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.oa.calendar.CalendarReply;
import org.flowengine.community.domain.repository.oa.CalendarReplyRepository;
import org.flowengine.community.infrastructure.oa.mapper.CalendarReplyMapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarReplyPO;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * 20261107-chenweihua-日程工作情况回复仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CalendarReplyRepositoryImpl implements CalendarReplyRepository {

    private final CalendarReplyMapper replyMapper;

    @Override
    public List<CalendarReply> findByEventId(Long eventId) {
        if (eventId == null) {
            return Collections.emptyList();
        }
        var wrapper = new LambdaQueryWrapper<CalendarReplyPO>()
            .eq(CalendarReplyPO::getEventId, eventId)
            .orderByAsc(CalendarReplyPO::getCreateTime)
            .orderByAsc(CalendarReplyPO::getId);
        return replyMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public CalendarReply save(CalendarReply reply) {
        CalendarReplyPO po = toPO(reply);
        replyMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public void deleteByEventId(Long eventId) {
        if (eventId == null) {
            return;
        }
        replyMapper.delete(new LambdaQueryWrapper<CalendarReplyPO>()
            .eq(CalendarReplyPO::getEventId, eventId));
    }

    private CalendarReplyPO toPO(CalendarReply reply) {
        CalendarReplyPO po = new CalendarReplyPO();
        po.setEventId(reply.getEventId());
        po.setContent(reply.getContent());
        po.setWorkStatus(reply.getWorkStatus());
        po.setAttachJson(reply.getAttachJson());
        po.setMentionJson(reply.getMentionJson());
        // 回复的作者身份直接沿用应用层算好的操作人（登录用户 id 字符串）与昵称快照；
        // OaBasePO 的 create_by/create_time 自动填充在本模块不生效，显式赋值。
        po.setCreateBy(reply.getCreateBy());
        po.setCreateByName(reply.getCreateByName());
        po.setUpdateBy(reply.getCreateBy());
        po.setUpdateTime(reply.getCreateTime());
        return po;
    }

    private CalendarReply toDomain(CalendarReplyPO po) {
        CalendarReply reply = new CalendarReply();
        reply.setId(po.getId());
        reply.setEventId(po.getEventId());
        reply.setContent(po.getContent());
        reply.setWorkStatus(po.getWorkStatus());
        reply.setAttachJson(po.getAttachJson());
        reply.setMentionJson(po.getMentionJson());
        reply.setCreateBy(po.getCreateBy());
        reply.setCreateByName(po.getCreateByName());
        reply.setCreateTime(po.getCreateTime());
        return reply;
    }
}
