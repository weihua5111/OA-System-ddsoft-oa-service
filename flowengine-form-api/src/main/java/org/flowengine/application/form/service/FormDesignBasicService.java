package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.*;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 表单设计基础服务 - FormDesign基础CRUD操作
 * 按业务域拆分，单一职责
 *
 * @author 陈伟华 Refactor
 */
@Service
@RequiredArgsConstructor
public class FormDesignBasicService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignBasicService.class);

    private final FormDesignRepository repository;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Transactional
    public FormDesignVO saveForm(FormDesignSaveDTO dto, String userId, String userName) {
        FormDesign formDesign;
        if (dto.getFormId() != null) {
            Optional<FormDesign> existing = repository.findById(dto.getFormId());
            if (existing.isPresent()) {
                formDesign = existing.get();
                updateFormFields(formDesign, dto, userId);
            } else {
                throw new ServiceException("表单不存在");
            }
        } else {
            formDesign = createNewForm(dto, userId, userName);
        }
        FormDesign saved = repository.save(formDesign);
        return convertToVO(saved);
    }

    private void updateFormFields(FormDesign form, FormDesignSaveDTO dto, String userId) {
        form.updateBasicInfo(dto.getFormName(), dto.getFormGroup(), dto.getDescription());
        form.setIndustry(dto.getIndustry());
        form.setType(dto.getType());
        form.setShelvesMarket(dto.getShelvesMarket());
        form.setMarketGroup(dto.getMarketGroup());
        form.setPricing(dto.getPricing());
        form.setCanTry(dto.getCanTry());
        form.setCover(dto.getCover());
        form.setPreview(dto.getPreview());
        form.setIntroduce(dto.getIntroduce());
        form.setMenuTypeId(dto.getMenuTypeId());
        form.setMenuId(dto.getMenuId());
        form.setDataPeriod(dto.getDataPeriod());
        form.setValueType(dto.getValueType());
        form.setOneField(dto.getOneField());
        form.setOneUnit(dto.getOneUnit());
        form.setWarningField(dto.getWarningField());
        form.setTrend(dto.getTrend());
        form.setStatPeriod(dto.getStatPeriod());
        form.setCompose(dto.getCompose());
        form.setStartSwitch(dto.getStartSwitch());
        form.setComposeType(dto.getComposeType());
        form.setRelevance(dto.getRelevance());
        form.setPersonalAnalysis(dto.getPersonalAnalysis());
        form.setDeptAnalysis(dto.getDeptAnalysis());
        form.setUpdateBy(userId);
        form.setUpdateTime(LocalDateTime.now());
    }

    private FormDesign createNewForm(FormDesignSaveDTO dto, String userId, String userName) {
        FormDesign form = FormDesign.create(dto.getFormName(), dto.getFormGroup(), dto.getDescription());
        form.setIndustry(dto.getIndustry());
        form.setType(dto.getType());
        form.setShelvesMarket(dto.getShelvesMarket());
        form.setMarketGroup(dto.getMarketGroup());
        form.setPricing(dto.getPricing());
        form.setCanTry(dto.getCanTry());
        form.setCover(dto.getCover());
        form.setPreview(dto.getPreview());
        form.setIntroduce(dto.getIntroduce());
        form.setMenuTypeId(dto.getMenuTypeId());
        form.setMenuId(dto.getMenuId());
        form.setCreateBy(userId);
        form.setCreateUserName(userName);
        return form;
    }

    public FormDesignVO getById(Integer formId) {
        Optional<FormDesign> form = repository.findById(formId);
        return form.map(this::convertToVO).orElse(null);
    }

    public List<FormDesignVO> findAll(String formName, String formGroup, String order) {
        FormDesign query = new FormDesign();
        query.setFormName(formName);
        query.setFormGroup(formGroup);
        return repository.findAll(query).stream().map(this::convertToVO).toList();
    }

    @Transactional
    public boolean deleteById(Integer formId) {
        Optional<FormDesign> existing = repository.findById(formId);
        if (existing.isPresent()) {
            FormDesign form = existing.get();
            form.markDeleted();
            repository.save(form);
            repository.deleteContentByFormId(formId);
            return true;
        }
        return false;
    }

    @Transactional
    public boolean deleteByIds(Integer[] formIds) {
        return repository.deleteByIds(formIds);
    }

    public List<String> getFormVersionList(Integer formId) {
        return repository.selectFormVersionList(formId);
    }

    public Map<String, Object> findFormPage(FormDesignQueryDTO query) {
        List<FormDesignVO> list = repository.findFormPage(query).stream()
                .map(this::convertToVO)
                .toList();
        long totalCount = repository.countFormPage(query);
        return Map.of(
                "data", list,
                "totalCount", totalCount,
                "pageNo", query.getPageNo(),
                "pageSize", query.getPageSize()
        );
    }

    public List<Map<String, Object>> getFormTree(String order) {
        return List.of();
    }

    private FormDesignVO convertToVO(FormDesign form) {
        if (form == null) return null;
        return FormDesignVO.builder()
                .formId(form.getFormId())
                .formName(form.getFormName())
                .formGroup(form.getFormGroup())
                .formGroupName(form.getFormGroupName())
                .formVersion(form.getFormVersion())
                .description(form.getDescription())
                .industry(form.getIndustry())
                .type(form.getType())
                .shelvesMarket(form.getShelvesMarket())
                .marketGroup(form.getMarketGroup())
                .pricing(form.getPricing())
                .canTry(form.getCanTry())
                .cover(form.getCover())
                .preview(form.getPreview())
                .introduce(form.getIntroduce())
                .recommend(form.getRecommend())
                .boutique(form.getBoutique())
                .installnum(form.getInstallnum())
                .createUserName(form.getCreateUserName())
                .photo(form.getPhoto())
                .createTime(form.getCreateTime() != null ? form.getCreateTime().format(DATE_FORMATTER) : null)
                .updateTime(form.getUpdateTime() != null ? form.getUpdateTime().format(DATE_FORMATTER) : null)
                .menuTypeId(form.getMenuTypeId())
                .menuId(form.getMenuId())
                .dataPeriod(form.getDataPeriod())
                .valueType(form.getValueType())
                .startSwitch(form.getStartSwitch())
                .warningField(form.getWarningField())
                .trend(form.getTrend())
                .statPeriod(form.getStatPeriod())
                .compose(form.getCompose())
                .relevance(form.getRelevance())
                .personalAnalysis(form.getPersonalAnalysis())
                .deptAnalysis(form.getDeptAnalysis())
                .personResponsible(form.getPersonResponsible())
                .responsibleDepartment(form.getResponsibleDepartment())
                .complianceValue(form.getComplianceValue())
                .build();
    }
}
