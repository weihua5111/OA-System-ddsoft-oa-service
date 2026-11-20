package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskRecycleVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskRecycleService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务回收站服务实现（B-P1-03）
 *
 * <p>软删除复用 {@code collab_task.del_flag=1}；回收站读取/恢复/彻底删除
 * 走 {@link CollabTaskMapper} 中原生 SQL 绕过 @TableLogic 过滤。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskRecycleServiceImpl implements OaTaskRecycleService {

    private final CollabTaskMapper taskMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskRecycleServiceImpl(CollabTaskMapper taskMapper,
                                    OaTaskLogService taskLogService) {
        this.taskMapper = taskMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public IPage<OaTaskRecycleVO> listRecycle(String keyword, Long deptId, long pageNo, long pageSize) {
        long current = Math.max(1, pageNo);
        long size = Math.max(1, Math.min(200, pageSize));
        int offset = (int) ((current - 1) * size);
        List<CollabTaskPO> rows = taskMapper.selectRecyclePage(keyword, deptId, offset, (int) size);
        long total = taskMapper.countRecycle(keyword, deptId);
        Page<OaTaskRecycleVO> page = new Page<>(current, size, total);
        page.setRecords(rows.stream().map(OaTaskRecycleServiceImpl::toVO).collect(Collectors.toList()));
        return page;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restore(Long id) {
        if (taskMapper.restoreById(id) <= 0) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("回收站不存在该任务或任务已在回收站之外: id=" + id);
        }
        // 连带恢复整棵软删子树（20261115-chenweihua：原只恢复一层，孙任务成孤儿）
        taskMapper.restoreSubtree(id);
        // 20261120-chenweihua 补操作日志：恢复任务（操作人取登录态）
        taskLogService.record(id, "restore", "恢复任务", null, null,
                LoginHelper.getUserId(), LoginHelper.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteForever(Long id) {
        if (taskMapper.deleteForeverById(id) <= 0) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("回收站不存在该任务或任务已在回收站之外: id=" + id);
        }
        // 连带清理整棵软删子树
        taskMapper.deleteForeverSubtree(id);
        // 20261120-chenweihua 补操作日志：彻底删除（操作人取登录态）
        taskLogService.record(id, "delete", "彻底删除", null, null,
                LoginHelper.getUserId(), LoginHelper.getUsername());
    }

    private static OaTaskRecycleVO toVO(CollabTaskPO po) {
        return new OaTaskRecycleVO(
                po.getId(),
                po.getTaskNo(),
                po.getTitle(),
                po.getOwnerId(),
                po.getProgress(),
                po.getStatus(),
                OaTaskStatus.nameOf(po.getStatus()),
                po.getProjectId(),
                po.getDeleteBy(),
                po.getDeleteTime()
        );
    }
}