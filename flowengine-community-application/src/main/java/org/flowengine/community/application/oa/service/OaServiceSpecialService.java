package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.dto.ServiceSpecialCreateDTO;
import org.flowengine.community.application.oa.dto.ServiceSpecialQueryDTO;
import org.flowengine.community.application.oa.service.dto.ServiceSpecialVO;
import org.flowengine.community.domain.service.oa.OaServiceSpecialDomainService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务专题管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaServiceSpecialService {

    private final OaServiceSpecialDomainService domainService;

    public IPage<Object> findServiceSpecialPage(ServiceSpecialQueryDTO query) {
        Map<String, Object> q = new HashMap<>();
        q.put("pageNo", query.pageNo());
        q.put("pageSize", query.pageSize());
        q.put("keyword", query.keyword());
        q.put("comprehensiveColumnId", query.comprehensiveColumnId());
        q.put("comprehensiveType", query.comprehensiveType());

        return domainService.findServiceSpecialPage(q);
    }

    public IPage<Object> findAllServiceSpecialPage(int pageNo, int pageSize) {
        return domainService.findAllServiceSpecialPage(pageNo, pageSize);
    }

    public ServiceSpecialVO findServiceSpecialById(String id) {
        return (ServiceSpecialVO) domainService.findServiceSpecialById(id);
    }

    public List<ServiceSpecialVO> findAllServiceSpecial() {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findAllServiceSpecial();
        return (List<ServiceSpecialVO>) (List<?>) list;
    }

    public Long createServiceSpecial(ServiceSpecialCreateDTO dto, String userId) {
        Map<String, Object> data = dtoToMap(dto);
        return domainService.createServiceSpecial(data, userId);
    }

    public void updateServiceSpecial(ServiceSpecialCreateDTO dto, String userId) {
        domainService.updateServiceSpecial(dtoToMap(dto), userId);
    }

    public void deleteServiceSpecial(String id, String userId) {
        domainService.deleteServiceSpecial(id, userId);
    }

    public long getServiceSpecialCount() {
        return domainService.getServiceSpecialCount();
    }

    public boolean save(ServiceSpecialVO vo) {
        Map<String, Object> data = new HashMap<>();
        data.put("comprehensiveName", vo.getComprehensiveName());
        data.put("comprehensiveColumnId", vo.getComprehensiveColumnId());
        data.put("comprehensiveType", vo.getComprehensiveType());
        data.put("comprehensiveImage", vo.getComprehensiveImage());
        return domainService.createServiceSpecial(data, vo.getCreateBy()) != null;
    }

    public ServiceSpecialVO getById(String id) {
        return findServiceSpecialById(id);
    }

    public boolean updateById(ServiceSpecialVO vo) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", vo.getId());
        data.put("comprehensiveName", vo.getComprehensiveName());
        data.put("comprehensiveType", vo.getComprehensiveType());
        domainService.updateServiceSpecial(data, vo.getUpdateBy());
        return true;
    }

    public boolean removeById(String id) {
        deleteServiceSpecial(id, "");
        return true;
    }

    private Map<String, Object> dtoToMap(ServiceSpecialCreateDTO dto) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", dto.id());
        m.put("comprehensiveName", dto.comprehensiveName());
        m.put("comprehensiveColumnId", dto.comprehensiveColumnId());
        m.put("comprehensiveColumnName", dto.comprehensiveColumnName());
        m.put("comprehensiveType", dto.comprehensiveType());
        m.put("comprehensiveTypeName", dto.comprehensiveTypeName());
        m.put("comprehensiveImage", dto.comprehensiveImage());
        m.put("showRight", dto.showRight());
        m.put("headTitle", dto.headTitle());
        m.put("headColor", dto.headColor());
        m.put("headWidth", dto.headWidth());
        m.put("headHeight", dto.headHeight());
        m.put("headImage", dto.headImage());
        m.put("headContent", dto.headContent());
        m.put("headType", dto.headType());
        m.put("headBackgroundType", dto.headBackgroundType());
        m.put("headGradient", dto.headGradient());
        m.put("tabType", dto.tabType());
        m.put("rightType", dto.rightType());
        m.put("backgroundType", dto.backgroundType());
        m.put("gradient", dto.gradient());
        m.put("userList", dto.userList());
        m.put("deptList", dto.deptList());
        m.put("roleList", dto.roleList());
        return m;
    }
}