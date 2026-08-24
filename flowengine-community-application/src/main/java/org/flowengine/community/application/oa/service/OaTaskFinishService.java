package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.dto.OaTaskFinishDTO;
import org.flowengine.community.domain.service.oa.OaTaskFinishDomainService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA任务完成历史服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaTaskFinishService {

    private final OaTaskFinishDomainService domainService;

    @SuppressWarnings("unchecked")
    public IPage<OaTaskFinishDTO> findFinishPage(String taskId, int pageNo, int pageSize) {
        return (IPage<OaTaskFinishDTO>) domainService.findFinishPage(taskId, pageNo, pageSize);
    }

    @SuppressWarnings("unchecked")
    public List<OaTaskFinishDTO> findFinishList(String taskId) {
        return (List<OaTaskFinishDTO>) (List<?>) domainService.findFinishList(taskId);
    }

    public OaTaskFinishDTO findFinishDetail(String id) {
        return (OaTaskFinishDTO) domainService.findFinishDetail(id);
    }

    @SuppressWarnings("unchecked")
    public IPage<OaTaskFinishDTO> findUserFinishPage(String userId, int pageNo, int pageSize) {
        return (IPage<OaTaskFinishDTO>) domainService.findUserFinishPage(userId, pageNo, pageSize);
    }

    @SuppressWarnings("unchecked")
    public IPage<OaTaskFinishDTO> findPendingAuditPage(int pageNo, int pageSize) {
        return (IPage<OaTaskFinishDTO>) domainService.findPendingAuditPage(pageNo, pageSize);
    }

    public String submitFinish(OaTaskFinishDTO dto, String userId, String userName, String userPhoto,
            String deptId, String deptName, String positionId, String positionName) {
        Map<String, Object> data = new HashMap<>();
        data.put("taskId", dto.getTaskId());
        data.put("userName", userName);
        data.put("userPhoto", userPhoto);
        data.put("deptId", deptId);
        data.put("deptName", deptName);
        data.put("positionId", positionId);
        data.put("positionName", positionName);
        data.put("finishContent", dto.getFinishContent());
        data.put("finishAttachment", dto.getAttachments());
        return domainService.submitFinish(data, userId);
    }

    public void auditFinish(String id, String status, String auditContent,
            String effPoint, String qltyPoint, String totalPoint,
            String auditUserId, String auditUserName) {
        Map<String, Object> data = new HashMap<>();
        data.put("status", status);
        data.put("auditContent", auditContent);
        data.put("effPoint", effPoint);
        data.put("qltyPoint", qltyPoint);
        data.put("totalPoint", totalPoint);
        data.put("auditUserId", auditUserId);
        data.put("auditUserName", auditUserName);
        domainService.auditFinish(id, data);
    }

    public void deleteFinish(String id, String userId) {
        domainService.deleteFinish(id, userId);
    }

    public int countFinishTimes(String taskId) {
        return domainService.countFinishTimes(taskId);
    }

    public OaTaskFinishDTO findLatestFinish(String taskId) {
        return (OaTaskFinishDTO) domainService.findLatestFinish(taskId);
    }
}
