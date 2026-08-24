package org.flowengine.workflow.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.workflow.domain.model.form.*;

import java.util.List;
import java.util.Optional;

/**
 * 表单设计仓储接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface FormDesignRepository {

    IPage<FormDesignVO> list(String name, Integer status, Integer page, Integer size);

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