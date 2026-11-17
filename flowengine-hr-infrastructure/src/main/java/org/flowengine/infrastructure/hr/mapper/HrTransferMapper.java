package org.flowengine.infrastructure.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.hr.domain.core.entity.HrTransfer;

/**
 * 20261117-chenweihua
 * 异动单（调部门/调岗/调级/调薪/兼岗） Mapper。纯 CRUD，无非平凡 SQL（零 XML、零裸 SQL，条件在仓储实现用 Wrapper 构建）。
 */
@Mapper
public interface HrTransferMapper extends BaseMapper<HrTransfer> {
}
