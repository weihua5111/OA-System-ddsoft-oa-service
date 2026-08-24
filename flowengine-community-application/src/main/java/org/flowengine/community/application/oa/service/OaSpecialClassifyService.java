package org.flowengine.community.application.oa.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.dto.SpecialClassifyDTO;
import org.flowengine.community.application.oa.dto.SpecialClassifyVO;
import org.flowengine.community.domain.service.oa.OaSpecialClassifyDomainService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 专题分类管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaSpecialClassifyService {

    private final OaSpecialClassifyDomainService domainService;

    public List<SpecialClassifyVO> findByColumnId(String columnId) {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findByColumnId(columnId);
        return (List<SpecialClassifyVO>) (List<?>) list;
    }

    public List<SpecialClassifyVO> findEnabledClassifies() {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findEnabledClassifies();
        return (List<SpecialClassifyVO>) (List<?>) list;
    }

    public SpecialClassifyVO findClassifyById(String id) {
        return (SpecialClassifyVO) domainService.findClassifyById(id);
    }

    public List<SpecialClassifyVO> findAllClassifies() {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findAllClassifies();
        return (List<SpecialClassifyVO>) (List<?>) list;
    }

    public Long createClassify(SpecialClassifyDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("classifyName", dto.classifyName());
        data.put("columnId", dto.classifyId());
        String id = domainService.createClassify(data, dto.createBy());
        return Long.parseLong(id);
    }

    public void updateClassify(SpecialClassifyDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("classifyName", dto.classifyName());
        data.put("columnId", dto.classifyId());
        data.put("sort", dto.sort());
        data.put("status", dto.status());
        domainService.updateClassify(String.valueOf(dto.id()), data, dto.updateBy());
    }

    public void deleteClassify(Long id) {
        domainService.deleteClassify(id);
    }

    public boolean save(SpecialClassifyDTO dto) {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("classifyName", dto.classifyName());
        data.put("columnId", dto.classifyId());
        try {
            domainService.createClassify(data, dto.createBy());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public SpecialClassifyVO getById(String id) {
        return findClassifyById(id);
    }

    public boolean updateById(SpecialClassifyDTO dto) {
        updateClassify(dto);
        return true;
    }

    public boolean removeById(String id) {
        try {
            deleteClassify(Long.parseLong(id));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}