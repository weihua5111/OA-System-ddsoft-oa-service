package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.form.*;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;

import java.util.List;
import java.util.Optional;

/**
 * 表单设计仓储接口
 *
 * <p><b>P1-6 整改</b>：{@code list} 原返回 MyBatis-Plus 的 {@code IPage}，把 ORM 类型
 * 泄漏进领域契约，领域模块被迫依赖 {@code com.baomidou}。改为域内自有的
 * {@link WorkflowPageResult}（位于 {@code domain.model.value}），字段语义与原
 * {@code IPage} 的 records/total/current/size 一一对应。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface FormDesignRepository {

    WorkflowPageResult<FormDesignVO> list(String name, Integer status, Integer page, Integer size);

    Optional<FormDesignVO> getById(Long id);

    Optional<String> getFormJson(Long id);

    Long save(FormDesignSaveCommand request, Long userId);

    Long saveVersion(FormDesignSaveCommand request, Long userId);

    void delete(Long id);

    void deploy(Long id);

    List<FormVersionVO> getVersions(Long id);

    Long importForm(FormImportCommand request, Long userId);

    List<FormDesignVO> getDeployedList();

    List<FormCodeVO> getAllCodes();

    boolean existsByCode(String code);

    String exportForm(Long id);

    boolean checkCodeUnique(String code, Long excludeId);

    String preview(Long id, String mode);
}