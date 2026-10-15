package org.flowengine.workflow.infrastructure.workflow.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.form.*;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormDesignMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormVersionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormDesignPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormVersionPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 表单设计仓储实现
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Repository("workflowFormDesignRepositoryImpl")
@RequiredArgsConstructor
public class FormDesignRepositoryImpl implements FormDesignRepository {

    private final FormDesignMapper formDesignMapper;
    private final FormVersionMapper formVersionMapper;

    @Override
    public WorkflowPageResult<FormDesignVO> list(String name, Integer status, Integer page, Integer size) {
        Page<FormDesignPO> pageParam = new Page<>(page, size);
        IPage<FormDesignPO> poPage = formDesignMapper.selectPageByCondition(pageParam, name, status);
        // P1-6：领域契约不再暴露 IPage，在适配器边界完成 ORM 分页对象 → 领域分页值对象的转换。
        // 逐字段对齐：records→rows、current→pageNum、size→pageSize，total 原样透传。
        List<FormDesignVO> rows = poPage.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return WorkflowPageResult.of(rows, poPage.getTotal(), (int) poPage.getCurrent(), (int) poPage.getSize());
    }

    @Override
    public Optional<FormDesignVO> getById(Long id) {
        FormDesignPO po = formDesignMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toVO);
    }

    @Override
    public Optional<String> getFormJson(Long id) {
        FormDesignPO po = formDesignMapper.selectById(id);
        return Optional.ofNullable(po).map(FormDesignPO::getJson);
    }

    @Override
    public Long save(FormDesignSaveCommand request, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        String operator = userId != null ? userId.toString() : "system";

        if (request.id() != null) {
            FormDesignPO existing = formDesignMapper.selectById(request.id());
            if (existing != null) {
                existing.setName(request.name());
                existing.setCode(request.code());
                existing.setJson(request.json());
                existing.setDescription(request.description());
                existing.setRemark(request.remark());
                existing.setUpdateBy(operator);
                existing.setUpdateTime(now);
                formDesignMapper.updateById(existing);
                log.info("更新表单成功: id={}, name={}", existing.getId(), request.name());
                return existing.getId();
            }
        }

        FormDesignPO po = new FormDesignPO();
        po.setName(request.name());
        po.setCode(request.code());
        po.setVersion(1);
        po.setJson(request.json());
        po.setStatus(0);
        po.setDescription(request.description());
        po.setRemark(request.remark());
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag(0);
        formDesignMapper.insert(po);
        log.info("新增表单成功: id={}, name={}", po.getId(), request.name());
        return po.getId();
    }

    @Override
    public Long saveVersion(FormDesignSaveCommand request, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        String operator = userId != null ? userId.toString() : "system";

        FormDesignPO existing = formDesignMapper.selectById(request.id());
        if (existing == null) {
            return save(request, userId);
        }

        Integer maxVersion = formVersionMapper.selectMaxVersion(existing.getId());
        int newVersion = (maxVersion != null ? maxVersion : existing.getVersion()) + 1;

        FormVersionPO versionPO = new FormVersionPO();
        versionPO.setFormId(existing.getId());
        versionPO.setVersion(existing.getVersion());
        versionPO.setJson(existing.getJson());
        versionPO.setVersionNote(request.versionNote());
        versionPO.setCreateBy(operator);
        versionPO.setCreateTime(now);
        versionPO.setDelFlag(0);
        formVersionMapper.insert(versionPO);

        existing.setVersion(newVersion);
        existing.setJson(request.json());
        existing.setDescription(request.description());
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);
        formDesignMapper.updateById(existing);

        log.info("保存表单新版本成功: id={}, newVersion={}", existing.getId(), newVersion);
        return existing.getId();
    }

    @Override
    public void delete(Long id) {
        formDesignMapper.deleteVersionHistoryByFormId(id);
        formDesignMapper.deleteById(id);
        log.info("删除表单成功: id={}", id);
    }

    @Override
    public void deploy(Long id) {
        formDesignMapper.updateStatus(id, 1);
        log.info("部署表单成功: id={}", id);
    }

    @Override
    public List<FormVersionVO> getVersions(Long id) {
        List<FormVersionPO> versionPOList = formVersionMapper.selectVersionHistory(id);
        FormDesignPO currentForm = formDesignMapper.selectById(id);
        return versionPOList.stream()
                .map(po -> toVersionVO(po, currentForm != null ? currentForm.getVersion() : null))
                .collect(Collectors.toList());
    }

    @Override
    public Long importForm(FormImportCommand request, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        String operator = userId != null ? userId.toString() : "system";

        FormDesignPO po = new FormDesignPO();
        po.setName(request.name());
        po.setCode(request.code());
        po.setVersion(1);
        po.setJson(request.json());
        po.setStatus(0);
        po.setDescription(request.description());
        po.setRemark(request.remark());
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        po.setDelFlag(0);
        formDesignMapper.insert(po);

        log.info("导入表单成功: id={}, name={}", po.getId(), request.name());
        return po.getId();
    }

    @Override
    public List<FormDesignVO> getDeployedList() {
        return formDesignMapper.selectDeployedList().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<FormCodeVO> getAllCodes() {
        return formDesignMapper.selectAllCodes().stream()
                .map(po -> FormCodeVO.builder()
                        .id(po.getId())
                        .code(po.getCode())
                        .name(po.getName())
                        .version(po.getVersion())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public boolean existsByCode(String code) {
        return formDesignMapper.countByCode(code) > 0;
    }

    @Override
    public String exportForm(Long id) {
        FormDesignPO po = formDesignMapper.selectById(id);
        if (po == null) {
            return null;
        }
        return po.getJson();
    }

    @Override
    public boolean checkCodeUnique(String code, Long excludeId) {
        if (excludeId == null) {
            return !existsByCode(code);
        }
        return formDesignMapper.countByCodeWithExclude(code, excludeId) == 0;
    }

    @Override
    public String preview(Long id, String mode) {
        FormDesignPO po = formDesignMapper.selectById(id);
        if (po == null) {
            return null;
        }
        String json = po.getJson();
        if (json != null && json.contains("\"mode\":")) {
            json = json.replaceAll("\"mode\"\\s*:\\s*\"[^\"]*\"", "\"mode\":\"" + mode + "\"");
        }
        return json;
    }

    private FormDesignVO toVO(FormDesignPO po) {
        return FormDesignVO.builder()
                .id(po.getId())
                .name(po.getName())
                .code(po.getCode())
                .version(po.getVersion())
                .json(po.getJson())
                .status(po.getStatus())
                .description(po.getDescription())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .remark(po.getRemark())
                .build();
    }

    private FormVersionVO toVersionVO(FormVersionPO po, Integer currentVersion) {
        return FormVersionVO.builder()
                .id(po.getId())
                .formId(po.getFormId())
                .version(po.getVersion())
                .json(po.getJson())
                .versionNote(po.getVersionNote())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .isCurrent(po.getVersion().equals(currentVersion))
                .build();
    }
}
