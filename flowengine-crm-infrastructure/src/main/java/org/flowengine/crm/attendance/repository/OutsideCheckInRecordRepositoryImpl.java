package org.flowengine.crm.attendance.infrastructure.repository;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.OutsideCheckInRecord;
import org.flowengine.crm.attendance.domain.repository.OutsideCheckInRecordRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.OutsideCheckInRecordMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.OutsideCheckInRecordPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 外勤打卡记录仓储实现
 */
@Repository
@RequiredArgsConstructor
public class OutsideCheckInRecordRepositoryImpl implements OutsideCheckInRecordRepository {

    private final OutsideCheckInRecordMapper outsideMapper;

    @Override
    public OutsideCheckInRecord findById(Long id) {
        OutsideCheckInRecordPO po = outsideMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public List<OutsideCheckInRecord> findByUserId(Long userId) {
        List<OutsideCheckInRecordPO> list = outsideMapper.findByUserId(userId);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<OutsideCheckInRecord> findByUserIdAndDateRange(Long userId, String startDate, String endDate) {
        List<OutsideCheckInRecordPO> list = outsideMapper.findByUserIdAndDateRange(userId, startDate, endDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<OutsideCheckInRecord> findAll() {
        List<OutsideCheckInRecordPO> list = outsideMapper.selectList(null);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(OutsideCheckInRecord record) {
        OutsideCheckInRecordPO po = convertToPO(record);
        outsideMapper.insert(po);
        record.setId(po.getId());
    }

    @Override
    public void update(OutsideCheckInRecord record) {
        OutsideCheckInRecordPO po = convertToPO(record);
        outsideMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        outsideMapper.deleteById(id);
    }

    private OutsideCheckInRecord convertToEntity(OutsideCheckInRecordPO po) {
        if (po == null) {
            return null;
        }
        OutsideCheckInRecord entity = new OutsideCheckInRecord();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setCheckType(po.getCheckType());
        entity.setCheckTypeName(po.getCheckTypeName());
        entity.setCheckDate(po.getCheckDate());
        entity.setCheckTime(po.getCheckTime());
        entity.setLocationName(po.getLocationName());
        entity.setAddress(po.getAddress());
        entity.setLongitude(po.getLongitude());
        entity.setLatitude(po.getLatitude());
        entity.setRemark(po.getRemark());
        // 解析附件JSON。读写对称口径（#30）：null↔null、空列表↔"[]"；
        // 历史空串列按 null 处理（写侧从不产出空串）；非法 JSON 抛 JSONException 原样上抛
        if (po.getAttachments() != null && !po.getAttachments().isEmpty()) {
            entity.setAttachments(JSON.parseArray(po.getAttachments(), String.class));
        }
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private OutsideCheckInRecordPO convertToPO(OutsideCheckInRecord entity) {
        OutsideCheckInRecordPO po = new OutsideCheckInRecordPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setCheckType(entity.getCheckType());
        po.setCheckTypeName(entity.getCheckTypeName());
        po.setCheckDate(entity.getCheckDate());
        po.setCheckTime(entity.getCheckTime());
        po.setLocationName(entity.getLocationName());
        po.setAddress(entity.getAddress());
        po.setLongitude(entity.getLongitude());
        po.setLatitude(entity.getLatitude());
        po.setRemark(entity.getRemark());
        // 序列化附件列表为JSON。读写对称口径（#30）：null 落 null 列，
        // 空列表落 "[]"（读回即空列表），不再把空列表吞成 null
        if (entity.getAttachments() != null) {
            po.setAttachments(JSON.toJSONString(entity.getAttachments()));
        }
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}