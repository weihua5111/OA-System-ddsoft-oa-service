package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.vo.FormDesignWarningVO;

import java.util.List;

/**
 * 20260328-陈伟华-表单预警仓储接口
 * 按领域对象拆分，单一职责
 */
public interface FormWarningRepository {

    /**
     * 根据表单ID查询预警设置
     */
    List<FormDesignWarningVO> findByFormId(Integer formId);

    /**
     * 保存预警设置
     */
    boolean saveWarnings(Integer formId, List<FormDesignWarningVO> warnings);

    /**
     * 根据表单ID删除预警设置
     */
    boolean deleteByFormId(Integer formId);
}
