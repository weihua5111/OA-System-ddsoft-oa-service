package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.form.SysDictData;

import java.util.List;

/**
 * 系统字典数据仓储接口（DDD 端口）
 * <p>
 * 封装 sys_dict_data 表的读取，供步骤表单数据源按 dictType 取候选项。
 * <p>
 * 与工作流域内其他端口不同，本端口落的是 RuoYi 自带的系统字典表（跨域共享表），
 * 因此只暴露只读方法，不在此处承担字典维护职责。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface SysDictDataRepository {

    /**
     * 按字典类型查询字典项（按 dict_sort 升序，仅启用项）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code SysDictDataMapper.selectByDictType} 自定义 SQL，
     * 条件 {@code dict_type = ? AND status = '0' ORDER BY dict_sort} 逐字保留。
     *
     * @param dictType 字典类型
     * @return 字典项列表；未命中返回空列表
     */
    List<SysDictData> selectByDictType(String dictType);
}
