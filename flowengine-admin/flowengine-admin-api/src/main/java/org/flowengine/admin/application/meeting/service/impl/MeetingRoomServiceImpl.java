package org.flowengine.admin.application.meeting.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.dto.MeetingRoomSaveDTO;
import org.flowengine.admin.application.meeting.service.IMeetingRoomService;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingEntity;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingRoomEntity;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMapper;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingRoomMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 会议室管理服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingRoomServiceImpl implements IMeetingRoomService {

    private final OaMeetingRoomMapper roomMapper;
    private final OaMeetingMapper meetingMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public IPage<MeetingRoomVO> listPage(MeetingRoomQueryDTO dto) {
        Page<MeetingRoomVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        IPage<MeetingRoomVO> result = roomMapper.selectMeetingRoomPage(page, dto);

        for (MeetingRoomVO vo : result.getRecords()) {
            if (vo.getCompanyId() != null) {
                // TODO: 获取公司名称
            }
        }

        return result;
    }

    @Override
    public List<MeetingRoomVO> getSelectList() {
        LambdaQueryWrapper<OaMeetingRoomEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingRoomEntity::getStatus, OaMeetingRoomEntity.STATUS_ENABLED)
                .eq(OaMeetingRoomEntity::getDelFlag, "0")
                .orderByAsc(OaMeetingRoomEntity::getSortNum)
                .orderByAsc(OaMeetingRoomEntity::getCreateTime);
        List<OaMeetingRoomEntity> rooms = roomMapper.selectList(wrapper);

        return rooms.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public MeetingRoomVO getDetail(String id) {
        OaMeetingRoomEntity room = roomMapper.selectById(id);
        if (room == null) {
            throw new ServiceException("会议室不存在");
        }
        return convertToVO(room);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveMeetingRoom(MeetingRoomSaveDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        OaMeetingRoomEntity room = new OaMeetingRoomEntity();
        boolean isUpdate = dto.getId() != null && !dto.getId().isEmpty();

        if (isUpdate) {
            room = roomMapper.selectById(dto.getId());
            if (room == null) {
                throw new ServiceException("会议室不存在");
            }
        }

        room.setName(dto.getName());
        room.setAddress(dto.getAddress());
        room.setType(dto.getType());
        room.setCapacity(dto.getCapacity());
        room.setDevice(dto.getDevice());
        room.setCompanyId(dto.getCompanyId());
        room.setMemo(dto.getMemo());
        room.setOpenDays(dto.getOpenDays());
        room.setBeginOpenTime(dto.getBeginOpenTime());
        room.setEndOpenTime(dto.getEndOpenTime());
        room.setSortNum(dto.getSortNum());
        room.setStatus(dto.getStatus() != null ? dto.getStatus() : OaMeetingRoomEntity.STATUS_ENABLED);

        room.setUpdateBy(user.getUserName());
        room.setUpdateTime(java.time.LocalDateTime.now());

        if (isUpdate) {
            roomMapper.updateById(room);
        } else {
            room.setCreateBy(user.getUserName());
            room.setCreateTime(java.time.LocalDateTime.now());
            room.setDelFlag("0");
            roomMapper.insert(room);
        }

        return room.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMeetingRoom(String id) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);

        OaMeetingRoomEntity room = roomMapper.selectById(id);
        if (room == null) {
            throw new ServiceException("会议室不存在");
        }

        // 检查是否有会议使用该会议室
        LambdaQueryWrapper<OaMeetingEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingEntity::getRoomId, id)
                .eq(OaMeetingEntity::getDelFlag, "0");
        long count = meetingMapper.selectCount(wrapper);
        if (count > 0) {
            throw new ServiceException("该会议室有会议正在使用，无法删除");
        }

        return roomMapper.deleteById(id) > 0;
    }

    @Override
    public List<MeetingRoomVO> getRoomUsageList(String roomId) {
        LambdaQueryWrapper<OaMeetingEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingEntity::getRoomId, roomId)
                .eq(OaMeetingEntity::getDelFlag, "0")
                .orderByDesc(OaMeetingEntity::getBeginDate);
        List<OaMeetingEntity> meetings = meetingMapper.selectList(wrapper);

        List<MeetingRoomVO> result = new ArrayList<>();
        for (OaMeetingEntity m : meetings) {
            MeetingRoomVO vo = new MeetingRoomVO();
            vo.setId(m.getId());
            vo.setName(m.getTitle());
            vo.setAddress(m.getBeginDate() + " ~ " + m.getEndDate());
            result.add(vo);
        }
        return result;
    }

    private MeetingRoomVO convertToVO(OaMeetingRoomEntity room) {
        MeetingRoomVO vo = new MeetingRoomVO();
        vo.setId(room.getId());
        vo.setName(room.getName());
        vo.setAddress(room.getAddress());
        vo.setType(room.getType());
        vo.setCapacity(room.getCapacity());
        vo.setDevice(room.getDevice());
        vo.setCompanyId(room.getCompanyId());
        vo.setMemo(room.getMemo());
        vo.setOpenDays(room.getOpenDays());
        vo.setBeginOpenTime(room.getBeginOpenTime());
        vo.setEndOpenTime(room.getEndOpenTime());
        vo.setStatus(room.getStatus());
        return vo;
    }
}
