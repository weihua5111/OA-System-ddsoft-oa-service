package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrKeyResultPO;

/**
 * OKR 关键结果 KR Mapper。
 * 20261010-chenweihua：纯 CRUD，无非平凡 SQL，故不写注解 SQL（规范 §5.7：零 XML、零裸 SQL）。
 * 按规范要求 Mapper 必须落在 infrastructure 包下。
 */
@Mapper
public interface FeOkrKeyResultMapper extends BaseMapper<FeOkrKeyResultPO> {
}
