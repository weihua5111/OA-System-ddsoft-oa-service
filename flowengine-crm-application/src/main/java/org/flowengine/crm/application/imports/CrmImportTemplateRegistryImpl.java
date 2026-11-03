package org.flowengine.crm.application.imports;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.imports.CrmImportTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 导入模板注册表实现（BP-06）。
 *
 * <p>20261102-chenweihua：把所有 {@link CrmImportTemplate} 收进来，
 * 按模板键索引 —— 新增一个模块只要加一个 {@code @Component} 实现，
 * 这里不用改。
 *
 * <p><b>索引在构造时建一次</b>：模板是编译期定死的集合，
 * 每次请求都遍历一遍 list 找匹配是白费力气。
 */
@Component("crmImportTemplateRegistry")
@RequiredArgsConstructor
public class CrmImportTemplateRegistryImpl implements CrmImportTemplateRegistry {

    private final List<CrmImportTemplate> templates;

    private volatile java.util.Map<String, CrmImportTemplate> index;

    @Override
    public CrmImportTemplate find(String moduleKey) {
        if (moduleKey == null) {
            return null;
        }
        return index().get(moduleKey);
    }

    @Override
    public List<CrmImportTemplate> all() {
        return new ArrayList<>(templates);
    }

    /** 模板键 → 模板 */
    private java.util.Map<String, CrmImportTemplate> index() {
        java.util.Map<String, CrmImportTemplate> local = index;
        if (local != null) {
            return local;
        }
        java.util.Map<String, CrmImportTemplate> built = new java.util.LinkedHashMap<>();
        for (CrmImportTemplate template : templates) {
            built.put(template.templateKey(), template);
        }
        index = built;
        return built;
    }
}
