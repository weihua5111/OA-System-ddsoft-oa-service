package org.flowengine.workflow.application.form.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.form.dto.*;
import org.flowengine.workflow.application.form.dto.FormDesignSaveRequest;
import org.flowengine.workflow.application.form.dto.FormImportRequest;
import org.flowengine.workflow.domain.model.form.*;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 表单设计应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service("workflowFormDesignApplicationService")
@RequiredArgsConstructor
public class FormDesignApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignApplicationService.class);

    private final FormDesignRepository formDesignRepository;

    public WorkflowPageResult<FormDesignDTO> list(String name, Integer status, Integer page, Integer size) {
        WorkflowPageResult<FormDesignVO> result = formDesignRepository.list(name, status, page, size);
        // P1-6：仓储返回领域分页值对象，这里只做元素类型转换，分页元数据（total/pageNum/pageSize/pages）原样带过。
        List<FormDesignDTO> rows = result.getRows().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
        return WorkflowPageResult.of(rows, result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    public FormDesignDTO getById(Long id) {
        return formDesignRepository.getById(id)
                .map(this::toDTO)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
    }

    public String getFormJson(Long id) {
        return formDesignRepository.getFormJson(id)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(FormDesignSaveRequest request) {
        validateSaveRequest(request);
        return formDesignRepository.save(toSaveCommand(request), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveVersion(FormDesignSaveRequest request) {
        validateSaveRequest(request);
        if (request.getId() == null) {
            throw new IllegalArgumentException("保存新版本时表单ID不能为空");
        }
        return formDesignRepository.saveVersion(toSaveCommand(request), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        formDesignRepository.getById(id)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
        formDesignRepository.delete(id);
        log.info("删除表单成功: id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deploy(Long id) {
        formDesignRepository.getById(id)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
        formDesignRepository.deploy(id);
        log.info("部署表单成功: id={}", id);
    }

    public List<FormVersionDTO> getVersions(Long id) {
        formDesignRepository.getById(id)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
        return formDesignRepository.getVersions(id).stream()
                .map(this::toVersionDTO)
                .collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long importForm(FormImportRequest request) {
        if (formDesignRepository.existsByCode(request.getCode())) {
            throw new IllegalArgumentException("表单编码已存在 " + request.getCode());
        }
        return formDesignRepository.importForm(toImportCommand(request), null);
    }

    public List<FormDesignDTO> getDeployedList() {
        return formDesignRepository.getDeployedList().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public List<FormCodeDTO> getAllCodes() {
        return formDesignRepository.getAllCodes().stream()
                .map(this::toCodeDTO)
                .collect(Collectors.toList());
    }

    public String exportForm(Long id) {
        return formDesignRepository.exportForm(id);
    }

    public boolean checkCodeUnique(String code, Long excludeId) {
        return formDesignRepository.checkCodeUnique(code, excludeId);
    }

    public String preview(Long id, String mode) {
        formDesignRepository.getById(id)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在 " + id));
        return formDesignRepository.preview(id, mode);
    }

    private void validateSaveRequest(FormDesignSaveRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("表单名称不能为空");
        }
        if (request.getCode() == null || request.getCode().isBlank()) {
            throw new IllegalArgumentException("表单编码不能为空");
        }
        if (request.getJson() == null || request.getJson().isBlank()) {
            throw new IllegalArgumentException("表单配置不能为空");
        }
        if (request.getId() == null && formDesignRepository.existsByCode(request.getCode())) {
            throw new IllegalArgumentException("表单编码已存在 " + request.getCode());
        }
    }

    private FormDesignDTO toDTO(FormDesignVO vo) {
        FormDesignDTO dto = new FormDesignDTO();
        dto.setId(vo.getId());
        dto.setName(vo.getName());
        dto.setCode(vo.getCode());
        dto.setVersion(vo.getVersion());
        dto.setJson(vo.getJson());
        dto.setStatus(vo.getStatus());
        dto.setDescription(vo.getDescription());
        dto.setCreateBy(vo.getCreateBy());
        dto.setCreateTime(vo.getCreateTime());
        dto.setUpdateTime(vo.getUpdateTime());
        dto.setRemark(vo.getRemark());
        return dto;
    }

    private FormVersionDTO toVersionDTO(FormVersionVO vo) {
        FormVersionDTO dto = new FormVersionDTO();
        dto.setId(vo.getId());
        dto.setVersion(vo.getVersion());
        dto.setJson(vo.getJson());
        dto.setRemark(vo.getVersionNote());
        dto.setCreateTime(vo.getCreateTime());
        dto.setIsCurrent(vo.getIsCurrent());
        return dto;
    }

    private FormCodeDTO toCodeDTO(FormCodeVO vo) {
        FormCodeDTO dto = new FormCodeDTO();
        dto.setCode(vo.getCode());
        dto.setName(vo.getName());
        return dto;
    }

    private FormDesignSaveCommand toSaveCommand(FormDesignSaveRequest request) {
        return new FormDesignSaveCommand(
                request.getId(),
                request.getName(),
                request.getCode(),
                request.getJson(),
                request.getDescription(),
                request.getVersionNote(),
                request.getRemark()
        );
    }

    private FormImportCommand toImportCommand(FormImportRequest request) {
        return new FormImportCommand(
                request.getName(),
                request.getCode(),
                request.getJson(),
                request.getDescription(),
                request.getRemark()
        );
    }
}
