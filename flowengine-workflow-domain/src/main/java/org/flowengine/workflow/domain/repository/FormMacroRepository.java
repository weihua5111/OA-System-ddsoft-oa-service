package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FormMacro;

import java.util.List;
import java.util.Optional;

/**
 * 表单宏仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_form_macro 表的读写操作，应用层通过此接口访问表单宏，不直接依赖 Mapper/PO。
 * <p>
 * 逻辑删除过滤（{@code del_flag = 0}）、排序（{@code ORDER BY create_time DESC}）、
 * 软删的 {@code CURRENT_TIMESTAMP} 取值完全由 infrastructure 侧决定，端口不再重复表达。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface FormMacroRepository {

    /**
     * 新增表单宏（对应 Mapper 的 insert）
     *
     * @param formMacro 表单宏领域对象
     * @return 新增后的表单宏（主键由数据库自增回填）
     */
    FormMacro save(FormMacro formMacro);

    /**
     * 按主键整条更新（对应 Mapper 的 updateById）
     *
     * @param formMacro 表单宏领域对象（需带主键 id）
     * @return 影响行数
     */
    int updateById(FormMacro formMacro);

    /**
     * 根据宏业务ID查询单条
     *
     * @param macroId 宏业务ID
     * @return 表单宏，不存在时返回空
     */
    Optional<FormMacro> findByMacroId(String macroId);

    /**
     * 查询全部未删除的表单宏（create_time 倒序）
     *
     * @return 表单宏列表
     */
    List<FormMacro> findActiveList();

    /**
     * 根据宏业务ID逻辑删除
     *
     * @param macroId 宏业务ID
     * @param userId  操作人
     * @return 影响行数
     */
    int softDeleteByMacroId(String macroId, String userId);
}
