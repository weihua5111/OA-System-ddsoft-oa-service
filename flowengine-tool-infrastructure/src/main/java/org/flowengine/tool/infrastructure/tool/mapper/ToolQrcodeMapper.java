package org.flowengine.tool.infrastructure.tool.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.tool.domain.model.tool.entity.ToolQrcode;

/**
 * 20260329-陈伟华-二维码 Mapper
 */
@Mapper
public interface ToolQrcodeMapper extends BaseMapper<ToolQrcode> {
}
