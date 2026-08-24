package org.flowengine.ebook.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookReadPO;

/**
 * 阅读记录 Mapper
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Mapper
public interface EbookReadMapper extends BaseMapper<EbookReadPO> {
}