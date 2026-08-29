package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.dto.OaTaskFinishDTO;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaTaskFinishDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskFinishMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskFinishPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OA任务完成历史服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaTaskFinishDomainServiceImpl implements OaTaskFinishDomainService {

    private final OaTaskFinishMapper finishMapper;
    private final OaCacheService cacheService;

    @Override
    public IPage<OaTaskFinishDTO> findFinishPage(String taskId, int pageNo, int pageSize) {
        var page = finishMapper.selectTaskFinishPage(new Page<>(pageNo, pageSize), taskId);
        return (IPage<OaTaskFinishDTO>) (IPage<?>) page;
    }

    @Override
    public List<OaTaskFinishDTO> findFinishList(String taskId) {
        return finishMapper.selectTaskFinishList(taskId).stream()
                .map(this::poToDto).toList();
    }

    @Override
    public OaTaskFinishDTO findFinishDetail(String id) {
        return poToDto(finishMapper.selectFinishDetail(id));
    }

    @Override
    public IPage<OaTaskFinishDTO> findUserFinishPage(String userId, int pageNo, int pageSize) {
        var page = finishMapper.selectUserFinishPage(new Page<>(pageNo, pageSize), userId);
        return (IPage<OaTaskFinishDTO>) (IPage<?>) page;
    }

    @Override
    public IPage<OaTaskFinishDTO> findPendingAuditPage(int pageNo, int pageSize) {
        var page = finishMapper.selectPendingAuditPage(new Page<>(pageNo, pageSize));
        return (IPage<OaTaskFinishDTO>) (IPage<?>) page;
    }

    @Override
    @Transactional
    public String submitFinish(Map<String, Object> data, String userId) {
        OaTaskFinishPO finish = new OaTaskFinishPO();
        finish.setTaskId((String) data.get("taskId"));
        finish.setUserId(userId);
        finish.setUserName((String) data.get("userName"));
        finish.setUserPhoto((String) data.get("userPhoto"));
        finish.setDeptId((String) data.get("deptId"));
        finish.setDeptName((String) data.get("deptName"));
        finish.setPositionId((String) data.get("positionId"));
        finish.setPositionName((String) data.get("positionName"));
        finish.setFinishContent((String) data.get("finishContent"));
        finish.setAttachments((String) data.get("finishAttachment"));
        finish.setStatus("0");
        finish.setCreateBy(userId);
        finish.setCreateTime(LocalDateTime.now());
        finish.setDelFlag("0");

        finishMapper.insert(finish);
        cacheService.evictTaskDetailCache(finish.getTaskId());
        log.info("Finish submitted, id={}, taskId={}", finish.getId(), finish.getTaskId());
        return String.valueOf(finish.getId());
    }

    @Override
    @Transactional
    public void auditFinish(String id, Map<String, Object> data) {
        OaTaskFinishPO finish = finishMapper.selectById(Long.parseLong(id));
        if (finish == null) throw new ServiceException("记录不存在");

        if (data.containsKey("status")) finish.setStatus((String) data.get("status"));
        if (data.containsKey("auditContent")) finish.setAuditContent((String) data.get("auditContent"));
        if (data.containsKey("effPoint")) finish.setEffPoint((String) data.get("effPoint"));
        if (data.containsKey("qltyPoint")) finish.setQltyPoint((String) data.get("qltyPoint"));
        if (data.containsKey("totalPoint")) finish.setTotalPoint((String) data.get("totalPoint"));
        if (data.containsKey("auditUserId")) finish.setAuditUserId((String) data.get("auditUserId"));
        if (data.containsKey("auditUserName")) finish.setAuditUserName((String) data.get("auditUserName"));
        if (data.containsKey("auditDate")) finish.setAuditDate(LocalDateTime.now());

        finish.setUpdateBy((String) data.get("auditUserId"));
        finish.setUpdateTime(LocalDateTime.now());
        finishMapper.updateById(finish);

        if (finish.getTaskId() != null) {
            cacheService.evictTaskDetailCache(finish.getTaskId());
        }
        log.info("Finish audited, id={}, status={}", id, finish.getStatus());
    }

    @Override
    @Transactional
    public void deleteFinish(String id, String userId) {
        OaTaskFinishPO finish = finishMapper.selectById(Long.parseLong(id));
        if (finish != null) {
            OaTaskFinishPO item = new OaTaskFinishPO();
            item.setId(Long.parseLong(id));
            item.setDelFlag("1");
            item.setUpdateBy(userId);
            item.setUpdateTime(LocalDateTime.now());
            finishMapper.updateById(item);
            if (finish.getTaskId() != null) {
                cacheService.evictTaskDetailCache(finish.getTaskId());
            }
        }
        log.info("Finish deleted, id={}", id);
    }

    @Override
    public int countFinishTimes(String taskId) {
        return finishMapper.countFinishTimes(taskId);
    }

    @Override
    public OaTaskFinishDTO findLatestFinish(String taskId) {
        return poToDto(finishMapper.selectLatestFinish(taskId));
    }

    private OaTaskFinishDTO poToDto(OaTaskFinishPO po) {
        if (po == null) return null;
        OaTaskFinishDTO dto = new OaTaskFinishDTO();
        dto.setId(po.getId() != null ? String.valueOf(po.getId()) : null);
        dto.setTaskId(po.getTaskId());
        dto.setUserId(po.getUserId());
        dto.setUserName(po.getUserName());
        dto.setUserPhoto(po.getUserPhoto());
        dto.setDeptId(po.getDeptId());
        dto.setDeptName(po.getDeptName());
        dto.setPositionId(po.getPositionId());
        dto.setPositionName(po.getPositionName());
        dto.setFinishTime(po.getFinishTime());
        dto.setFinishContent(po.getFinishContent());
        dto.setAttachments(po.getAttachments());
        dto.setStatus(po.getStatus());
        dto.setCreateBy(po.getCreateBy());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateBy(po.getUpdateBy());
        dto.setUpdateTime(po.getUpdateTime());
        dto.setDelFlag(po.getDelFlag());
        dto.setRemark(po.getRemark());
        dto.setAuditContent(po.getAuditContent());
        dto.setEffPoint(po.getEffPoint());
        dto.setQltyPoint(po.getQltyPoint());
        dto.setTotalPoint(po.getTotalPoint());
        dto.setAuditUserId(po.getAuditUserId());
        dto.setAuditUserName(po.getAuditUserName());
        dto.setAuditDate(po.getAuditDate());
        return dto;
    }
}
