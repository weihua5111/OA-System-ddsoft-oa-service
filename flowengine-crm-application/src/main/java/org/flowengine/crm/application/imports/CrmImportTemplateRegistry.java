package org.flowengine.crm.application.imports;

import org.flowengine.crm.domain.imports.CrmImportTemplate;

import java.util.List;

/**
 * 导入模板注册表（BP-06）。
 *
 * <p>20261102-chenweihua：每个支持的模块提供一个 {@link CrmImportTemplate} 实现，
 * 这里把它们收集起来 —— 应用层只认「按模块键取模板」这一件事，
 * 不关心具体有几种模块；前端问「客户模板的表头是什么」也走同一条路。
 *
 * <p><b>取不到模板要给出「该模块尚未接入」而不是空模板</b>：
 * 用户点了导入却拿到一份空表头，会以为自己下的模板不对。
 */
public interface CrmImportTemplateRegistry {

    /**
     * 按模块键取模板。
     *
     * @param moduleKey 模块标识（customer / contact …）
     * @return 模板；未接入的模块返回 null
     */
    CrmImportTemplate find(String moduleKey);

    /** 全部已接入的模板 */
    List<CrmImportTemplate> all();
}
