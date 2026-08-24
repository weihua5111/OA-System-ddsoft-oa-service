package org.flowengine.community.application.oa.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.dto.SpecialColumnDTO;
import org.flowengine.community.application.oa.dto.SpecialColumnVO;
import org.flowengine.community.domain.service.oa.OaSpecialColumnDomainService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 专题栏目管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaSpecialColumnService {

    private final OaSpecialColumnDomainService domainService;

    public List<SpecialColumnVO> findEnabledColumns() {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findEnabledColumns();
        return (List<SpecialColumnVO>) (List<?>) list;
    }

    public SpecialColumnVO findColumnById(String id) {
        return (SpecialColumnVO) domainService.findColumnById(id);
    }

    public List<SpecialColumnVO> findAllColumns() {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findAllColumns();
        return (List<SpecialColumnVO>) (List<?>) list;
    }

    public Long createColumn(SpecialColumnDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("columnName", dto.columnName());
        data.put("columnCode", dto.columnCode());
        data.put("sort", dto.sort());
        data.put("status", dto.status());
        String id = domainService.createColumn(data, dto.createBy());
        return Long.parseLong(id);
    }

    public void updateColumn(SpecialColumnDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("id", String.valueOf(dto.id()));
        data.put("columnName", dto.columnName());
        data.put("columnCode", dto.columnCode());
        data.put("sort", dto.sort());
        data.put("status", dto.status());
        domainService.updateColumn(String.valueOf(dto.id()), data, dto.updateBy());
    }

    public void deleteColumn(Long id) {
        domainService.deleteColumn(id);
    }

    public boolean save(SpecialColumnDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("columnName", dto.columnName());
        data.put("columnCode", dto.columnCode());
        data.put("sort", dto.sort());
        data.put("status", dto.status());
        try {
            domainService.createColumn(data, dto.createBy());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public SpecialColumnVO getById(String id) {
        return findColumnById(id);
    }

    public boolean updateById(SpecialColumnDTO dto) {
        updateColumn(dto);
        return true;
    }

    public boolean removeById(String id) {
        try {
            deleteColumn(Long.parseLong(id));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}