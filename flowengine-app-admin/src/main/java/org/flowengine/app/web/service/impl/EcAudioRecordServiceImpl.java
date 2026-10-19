package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcAudioRecordBo;
import org.flowengine.app.web.domain.entity.EcAudioRecord;
import org.flowengine.app.web.domain.vo.EcAudioRecordVo;
import org.flowengine.app.web.mapper.EcAudioRecordMapper;
import org.flowengine.app.web.service.IEcAudioRecordService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 录音记录服务实现
 * <p>只存元数据，二进制仍在本机或对象存储；storageType=local 时前端标注「仅本机可用」。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcAudioRecordServiceImpl extends ServiceImpl<EcAudioRecordMapper, EcAudioRecord>
        implements IEcAudioRecordService {

    @Override
    public List<EcAudioRecordVo> listByCurrentUser() {
        Long userId = LoginHelper.getUserId();
        List<EcAudioRecord> list = baseMapper.selectList(new LambdaQueryWrapper<EcAudioRecord>()
                .eq(EcAudioRecord::getUserId, userId)
                .orderByDesc(EcAudioRecord::getCreateTime)
                .orderByDesc(EcAudioRecord::getId));
        return convertToVoList(list);
    }

    @Override
    public EcAudioRecordVo getById(Long id) {
        if (id == null) {
            return null;
        }
        Long userId = LoginHelper.getUserId();
        EcAudioRecord entity = baseMapper.selectOne(new LambdaQueryWrapper<EcAudioRecord>()
                .eq(EcAudioRecord::getId, id)
                .eq(EcAudioRecord::getUserId, userId));
        return entity == null ? null : convertToVo(entity);
    }

    @Override
    public boolean add(EcAudioRecordBo bo) {
        Long userId = LoginHelper.getUserId();
        EcAudioRecord entity = new EcAudioRecord();
        entity.setUserId(userId);
        entity.setName(bo.getName());
        entity.setPath(bo.getPath());
        entity.setDuration(bo.getDuration() == null ? 0 : bo.getDuration());
        entity.setSize(bo.getSize() == null ? 0L : bo.getSize());
        // 04 手册 §3.2：storageType 默认 local
        entity.setStorageType(StringUtils.isBlank(bo.getStorageType()) ? "local" : bo.getStorageType());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        return baseMapper.insert(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        if (id == null) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcAudioRecord>()
                .eq(EcAudioRecord::getId, id)
                .eq(EcAudioRecord::getUserId, userId)) > 0;
    }

    private List<EcAudioRecordVo> convertToVoList(List<EcAudioRecord> list) {
        List<EcAudioRecordVo> vos = new ArrayList<>();
        for (EcAudioRecord e : list) {
            vos.add(convertToVo(e));
        }
        return vos;
    }

    private EcAudioRecordVo convertToVo(EcAudioRecord e) {
        EcAudioRecordVo vo = new EcAudioRecordVo();
        vo.setId(e.getId());
        vo.setUserId(e.getUserId());
        vo.setName(e.getName());
        vo.setPath(e.getPath());
        vo.setDuration(e.getDuration());
        vo.setSize(e.getSize());
        vo.setStorageType(e.getStorageType());
        if (e.getCreateTime() != null) {
            vo.setCreateTime(e.getCreateTime().toString());
        }
        return vo;
    }
}
