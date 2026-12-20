package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.dto.MaterialSaveDTO;
import org.flowengine.meeting.application.dto.MinutesFileSaveDTO;
import org.flowengine.meeting.application.dto.MinutesSaveDTO;
import org.flowengine.meeting.application.service.MinutesMaterialAppService;
import org.flowengine.meeting.application.vo.MaterialVO;
import org.flowengine.meeting.application.vo.MinutesFileVO;
import org.flowengine.meeting.application.vo.MinutesVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 纪要与材料接口：纪要正文/附件、会议材料的增删改查。
 */
@SaCheckLogin
@RestController("meetingMinutesController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class MinutesController {

    private final MinutesMaterialAppService minutesMaterialAppService;

    @PostMapping("/minutes/save")
    public R<MinutesVO> saveMinutes(@RequestBody MinutesSaveDTO dto) {
        return R.ok(minutesMaterialAppService.saveMinutes(dto));
    }

    @PostMapping("/{id}/minutes-file")
    public R<MinutesFileVO> addMinutesFile(@PathVariable Long id, @RequestBody MinutesFileSaveDTO dto) {
        return R.ok(minutesMaterialAppService.addMinutesFile(id, dto));
    }

    @DeleteMapping("/{id}/minutes-file/{fid}")
    public R<Void> removeMinutesFile(@PathVariable Long id, @PathVariable String fid) {
        minutesMaterialAppService.removeMinutesFile(id, fid);
        return R.ok();
    }

    @PostMapping("/material")
    public R<MaterialVO> addMaterial(@RequestBody MaterialSaveDTO dto) {
        return R.ok(minutesMaterialAppService.addMaterial(dto));
    }

    @DeleteMapping("/material/{id}")
    public R<Void> removeMaterial(@PathVariable Long id) {
        minutesMaterialAppService.removeMaterial(id);
        return R.ok();
    }

    @GetMapping("/{id}/materials")
    public R<List<MaterialVO>> listMaterial(@PathVariable Long id) {
        return R.ok(minutesMaterialAppService.listMaterial(id));
    }
}
