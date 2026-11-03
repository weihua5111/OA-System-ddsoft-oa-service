package org.flowengine.crm.infrastructure.report;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 通用报表的登记表。
 *
 * <p>20261030-chenweihua：39 张报表的 key 与前端定义表
 * （{@code src/views/crms/stat/report/registry.ts} 的 {@code CRM_REPORT_KEYS}）逐字一致 ——
 * 前端是按 key 跳路由、按 key 取数的，对不上就是「路由能进、页面空白」。
 */
public final class CrmReportCatalog {

    /** 报表定义表（key → 定义） */
    private static final Map<String, CrmReportDefinition> DEFINITIONS = new LinkedHashMap<>();

    static {
        CrmReportRecordCatalog.register();
        CrmReportGroupCatalog.register();
        CrmReportDimensionCatalog.register();
        CrmReportDomainCatalog.register();
    }

    private CrmReportCatalog() {
    }

    /** 登记一张报表 */
    static void put(CrmReportDefinition definition) {
        DEFINITIONS.put(definition.getKey(), definition);
    }

    /** 取报表定义；取不到返回 null（由调用方决定报错还是回落） */
    public static CrmReportDefinition find(String key) {
        if (key == null) {
            return null;
        }
        return DEFINITIONS.get(key.trim());
    }

    /** 全部报表定义 */
    public static Collection<CrmReportDefinition> all() {
        return Collections.unmodifiableCollection(DEFINITIONS.values());
    }
}
