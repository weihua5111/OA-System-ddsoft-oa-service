package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.springframework.stereotype.Repository;

/**
 * 20260723-物理表元数据 Mapper
 *
 * 20260724-新增：自定义 insert/update 方法（PG JSONB 兼容版）
 * - insertWithJsonb: schema_json / proc_keys 用 ::jsonb cast 兜底 PG 类型转换
 * - updateByPrimaryKeyWithJsonb: 同上
 * - selectByFormKeyVersion: 显式查询，避免走 MP 自动 resultMap 时 Jackson 反序列化器找不到
 *
 * @author 陈伟华
 */
@Mapper
@Repository
public interface FrmPhysicalTableMapper extends BaseMapper<FrmPhysicalTablePO> {

    /**
     * 插入物理表元数据（带 PG JSONB cast + ON CONFLICT DO NOTHING 幂等）
     * @return 影响行数：1=插入成功，0=已存在（被 ON CONFLICT 吞掉）
     */
    int insertWithJsonb(FrmPhysicalTablePO po);

    /**
     * 按主键更新物理表元数据（带 PG JSONB cast）
     */
    int updateByPrimaryKeyWithJsonb(FrmPhysicalTablePO po);

    /**
     * 按 form_key + form_version 查询
     */
    FrmPhysicalTablePO selectByFormKeyVersion(@org.apache.ibatis.annotations.Param("formKey") String formKey,
                                              @org.apache.ibatis.annotations.Param("formVersion") Integer formVersion);
}
