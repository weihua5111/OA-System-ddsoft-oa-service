package org.flowengine.notice.domain.repository.sys.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.notice.mapper.FlowEngineSysNoticeMapper;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.notice.domain.repository.sys.SysNoticeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统通知仓储实现（DDD Infrastructure 层）
 * <p>
 * 实现 SysNoticeRepository 接口，委托 FlowEngineSysNoticeMapper 操作数据库。
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
@Repository
@RequiredArgsConstructor
public class SysNoticeRepositoryImpl implements SysNoticeRepository {

    private static final Logger log = LoggerFactory.getLogger(SysNoticeRepositoryImpl.class);

    private final FlowEngineSysNoticeMapper noticeMapper;

    @Override
    public FlowEngineSysNotice findById(Long id) {
        return noticeMapper.selectById(id);
    }

    @Override
    public int countUnread(String toUserId) {
        return noticeMapper.countUnread(toUserId);
    }

    @Override
    public List<Map<String, Object>> findUnreadCountList(String userId, String optionType) {
        return noticeMapper.findUnreadCountList(userId, optionType);
    }

    @Override
    public List<Map<String, Object>> findSystemNoticeList(String userId, String optionType) {
        return noticeMapper.findSystemNoticeList(userId, optionType);
    }

    @Override
    public List<Map<String, Object>> findNoticeList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag,
            String content, String optionType) {
        return noticeMapper.findNoticeList(userId, toUserId, moduleCode, functionCode,
                readFlag, content, optionType);
    }

    @Override
    public List<Map<String, Object>> findTotalNoticeList(String userId, String optionType) {
        return noticeMapper.findTotalNoticeList(userId, optionType);
    }

    @Override
    public Map<String, Object> findPcTotalNoticeList(String userId, String optionType, String readFlag,
            String moduleCode, String functionCode, String content, Integer pageNo, Integer pageSize) {
        // 20261121-chenweihua：改用 MyBatis-Plus 物理分页（PaginationInnerInterceptor 已注册），
        // Page 作为 mapper 首参触发 COUNT + LIMIT，总数回填 page.getTotal()，避免整表拉回内存；
        // 返回 {data, totalCount} 供前端分页组件与各 tab 未读角标使用。
        Page<Map<String, Object>> page = new Page<>(
                (pageNo == null || pageNo < 1) ? 1 : pageNo,
                (pageSize == null || pageSize < 1) ? 10 : pageSize);
        List<Map<String, Object>> records = noticeMapper.findPcTotalNoticeList(
                page, userId, optionType, readFlag, moduleCode, functionCode, content);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("data", records);
        result.put("totalCount", page.getTotal());
        return result;
    }

    @Override
    public List<Map<String, Object>> findNoticeAssemblyList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag, String content) {
        return noticeMapper.findNoticeAssemblyList(userId, toUserId, moduleCode,
                functionCode, readFlag, content);
    }

    @Override
    public List<Map<String, Object>> selectByInstId(String contentUrl, String userId) {
        return noticeMapper.selectByInstId(contentUrl, userId);
    }

    @Override
    public void markAllAsRead(String userId) {
        noticeMapper.markAllAsRead(userId);
        log.debug("用户消息全部标记已读: userId={}", userId);
    }

    @Override
    public int markFlowNoticesReadBySender(String toUserId, String fromUserId) {
        // 20261121-chenweihua：IM 助手会话已读 → 镜像读掉对应的 OA 流程通知（待办 201 / 抄送 204）。
        // 单条 UPDATE 直达数据库（不逐行 selectById/updateById），只命中该发送人发给该接收人的未读未删行；
        // read_date 一并写入，与 markAllAsRead（XML 的 NOW()）口径一致。
        int rows = noticeMapper.update(null, new LambdaUpdateWrapper<FlowEngineSysNotice>()
                .set(FlowEngineSysNotice::getReadFlag, "1")
                .set(FlowEngineSysNotice::getReadDate, java.time.LocalDateTime.now())
                .eq(FlowEngineSysNotice::getToUserId, toUserId)
                .eq(FlowEngineSysNotice::getUserId, fromUserId)
                .in(FlowEngineSysNotice::getFunctionCode, "201", "204")
                .eq(FlowEngineSysNotice::getReadFlag, "0")
                .eq(FlowEngineSysNotice::getDelFlag, "0"));
        if (rows > 0) {
            log.debug("助手会话已读联动 OA 流程通知已读: toUserId={}, fromUserId={}, rows={}", toUserId, fromUserId, rows);
        }
        return rows;
    }

    @Override
    public List<Long> findUnReadIdList(String userId) {
        return noticeMapper.findUnReadIdList(userId);
    }

    @Override
    public void insert(FlowEngineSysNotice notice) {
        noticeMapper.insert(notice);
        log.debug("系统通知已保存: id={}", notice.getId());
    }

    @Override
    public void updateById(FlowEngineSysNotice notice) {
        noticeMapper.updateById(notice);
        log.debug("系统通知已更新: id={}", notice.getId());
    }

    @Override
    public void deleteById(Long id) {
        noticeMapper.deleteById(id);
        log.debug("系统通知已删除: id={}", id);
    }
}
