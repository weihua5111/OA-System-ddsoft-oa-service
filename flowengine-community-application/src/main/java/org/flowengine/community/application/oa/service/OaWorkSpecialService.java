package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.dto.WorkSpecialCreateDTO;
import org.flowengine.community.application.oa.dto.WorkSpecialQueryDTO;
import org.flowengine.community.domain.service.oa.OaWorkSpecialDomainService;
import org.flowengine.community.domain.vo.WorkSpecialVO;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 办事专题管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaWorkSpecialService {

    private final OaWorkSpecialDomainService domainService;

    @SuppressWarnings("unchecked")
    public IPage<WorkSpecialVO> findWorkSpecialPage(WorkSpecialQueryDTO query) {
        Map<String, Object> q = new HashMap<>();
        q.put("pageNo", query.pageNo());
        q.put("pageSize", query.pageSize());
        q.put("keyword", query.keyword());
        q.put("columnId", query.columnId());
        q.put("type", query.type());
        return (IPage<WorkSpecialVO>) domainService.findWorkSpecialPage(q);
    }

    @SuppressWarnings("unchecked")
    public IPage<WorkSpecialVO> findAllWorkSpecialPage(int pageNo, int pageSize) {
        return (IPage<WorkSpecialVO>) domainService.findAllWorkSpecialPage(pageNo, pageSize);
    }

    public WorkSpecialVO findWorkSpecialById(String id) {
        return (WorkSpecialVO) domainService.findWorkSpecialById(id);
    }

    @SuppressWarnings("unchecked")
    public List<WorkSpecialVO> findAllWorkSpecial() {
        return (List<WorkSpecialVO>) (List<?>) domainService.findAllWorkSpecial();
    }

    public String createWorkSpecial(WorkSpecialCreateDTO dto, String userId) {
        return domainService.createWorkSpecial(dtoToMap(dto), userId);
    }

    public void updateWorkSpecial(WorkSpecialCreateDTO dto, String userId) {
        domainService.updateWorkSpecial(dtoToMap(dto), userId);
    }

    public void deleteWorkSpecial(String id, String userId) {
        domainService.deleteWorkSpecial(id, userId);
    }

    public long getWorkSpecialCount() {
        return domainService.getWorkSpecialCount();
    }

    public boolean save(WorkSpecialVO vo) {
        return domainService.createWorkSpecial(entityToMap(vo), vo.getCreateBy()) != null;
    }

    public WorkSpecialVO getById(String id) {
        return findWorkSpecialById(id);
    }

    public boolean updateById(WorkSpecialVO vo) {
        domainService.updateWorkSpecial(entityToMap(vo), vo.getUpdateBy());
        return true;
    }

    public boolean removeById(String id) {
        deleteWorkSpecial(id, "");
        return true;
    }

    private Map<String, Object> dtoToMap(WorkSpecialCreateDTO dto) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", dto.id());
        m.put("name", dto.name());
        m.put("columnId", dto.columnId());
        m.put("columnName", dto.columnName());
        m.put("type", dto.type());
        m.put("typeName", dto.typeName());
        m.put("logo", dto.logo());
        m.put("image", dto.image());
        m.put("defaultApp", dto.defaultApp());
        m.put("applicationId", dto.applicationId());
        m.put("classification", dto.classification());
        m.put("backgroundType", dto.backgroundType());
        m.put("gradient", dto.gradient());
        m.put("showRight", dto.showRight());
        m.put("menuId", dto.menuId());
        m.put("style", dto.style());
        m.put("roleButton", dto.roleButton());
        m.put("userList", dto.userList());
        m.put("deptList", dto.deptList());
        m.put("roleList", dto.roleList());
        return m;
    }

    private Map<String, Object> entityToMap(WorkSpecialVO vo) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", vo.getId());
        m.put("name", vo.getName());
        m.put("columnId", vo.getColumnId());
        m.put("columnName", vo.getColumnName());
        m.put("type", vo.getType());
        m.put("typeName", vo.getTypeName());
        m.put("logo", vo.getLogo());
        m.put("image", vo.getImage());
        m.put("applicationId", vo.getApplicationId());
        m.put("classification", vo.getClassification());
        m.put("backgroundType", vo.getBackgroundType());
        m.put("gradient", vo.getGradient());
        return m;
    }
}
